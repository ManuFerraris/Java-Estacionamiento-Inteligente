export const ROSARIO_REGION = {
  latitude: -32.94682,
  longitude: -60.63932,
  latitudeDelta: 0.055,
  longitudeDelta: 0.055,
};

// Bounding box estricto de Rosario, Santa Fe, Argentina
const ROSARIO_BOUNDS = {
  west: -60.79,
  east: -60.61,
  south: -33.04,
  north: -32.86,
};

// Nominatim viewbox: left,top,right,bottom (west,north,east,south)
const ROSARIO_VIEWBOX = `${ROSARIO_BOUNDS.west},${ROSARIO_BOUNDS.north},${ROSARIO_BOUNDS.east},${ROSARIO_BOUNDS.south}`;
// Overpass bbox: south,west,north,east
const ROSARIO_OVERPASS_BBOX = `${ROSARIO_BOUNDS.south},${ROSARIO_BOUNDS.west},${ROSARIO_BOUNDS.north},${ROSARIO_BOUNDS.east}`;

const NOMINATIM_HEADERS = {
  Accept: 'application/json',
  'Accept-Language': 'es-AR,es;q=0.9',
  'User-Agent': 'MREstacionamientoApp/1.1 (Rosario, Santa Fe, Argentina)',
};

const OVERPASS_ENDPOINTS = [
  'https://overpass-api.de/api/interpreter',
  'https://overpass.kumi.systems/api/interpreter',
];

// Caché en memoria durante la sesión
const geocodeCache = new Map();

function logDev(payload) {
  if (typeof __DEV__ !== 'undefined' && __DEV__) {
    console.log('[Geocoding Rosario]', payload);
  }
}

export function estaDentroDeRosario(latitude, longitude) {
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) return false;
  return (
    latitude >= ROSARIO_BOUNDS.south &&
    latitude <= ROSARIO_BOUNDS.north &&
    longitude >= ROSARIO_BOUNDS.west &&
    longitude <= ROSARIO_BOUNDS.east
  );
}

/**
 * Normaliza direcciones argentinas comunes de Rosario:
 * - Quita "al" antes de la altura ("Sarmiento al 1553" -> "Sarmiento 1553")
 * - Expande abreviaturas (Av., Bv., Gral., Pte., Dr., Ing., Sta., etc.)
 * - Limpia prefijos/sufijos redundantes (", Rosario, Santa Fe, Argentina", "N°", etc.)
 */
export function normalizarDireccionRosario(texto) {
  if (!texto) return '';
  let s = String(texto).trim();

  // Quitar aclaraciones entre paréntesis al final y sufijos de ciudad/provincia/país
  s = s.replace(/\s*\([^)]*\)\s*/g, ' ');
  s = s.replace(/,\s*(rosario|santa\s+fe|argentina)(\s*,\s*(rosario|santa\s+fe|argentina))*\s*$/gi, '');
  s = s.replace(/\b(n°|nº|nro\.?|num\.?)\s*/gi, '');

  // Quitar " al " antes de una altura numérica ("Sarmiento al 1553" -> "Sarmiento 1553")
  s = s.replace(/\bal\s+(\d{1,5})\b/gi, '$1');

  // Expandir abreviaturas de calles/avenidas
  const reemplazos = [
    [/\bavda\.?\s+/gi, 'Avenida '],
    [/\bav\.?\s+/gi, 'Avenida '],
    [/\bblvd\.?\s+/gi, 'Boulevard '],
    [/\bbv\.?\s+/gi, 'Boulevard '],
    [/\bgral\.?\s+/gi, 'General '],
    [/\bpte\.?\s+/gi, 'Presidente '],
    [/\bpres\.?\s+/gi, 'Presidente '],
    [/\bdr\.?\s+/gi, 'Doctor '],
    [/\bing\.?\s+/gi, 'Ingeniero '],
    [/\bcnel\.?\s+/gi, 'Coronel '],
    [/\bsta\.?\s+/gi, 'Santa '],
    [/\bpje\.?\s+/gi, 'Pasaje '],
  ];
  for (const [patron, reemplazo] of reemplazos) {
    s = s.replace(patron, reemplazo);
  }

  // Normalizar espacios
  s = s.replace(/\s+/g, ' ').trim();
  return s;
}

/**
 * Detecta intersecciones con patrones "Calle A y Calle B", "esquina", "esq.", "/", "&".
 * Protege nombres compuestos con "y" como "Batlle y Ordóñez".
 */
export function detectarInterseccion(direccionNormalizada) {
  if (!direccionNormalizada) return null;

  const protegido = direccionNormalizada
    .replace(/batlle\s+y\s+ord[oó][nñ]ez/gi, 'BATLLE__Y__ORDONEZ')
    .replace(/ram[oó]n\s+y\s+cajal/gi, 'RAMON__Y__CAJAL');

  const separador = /\s+(?:esquina|esq\.?|y|&)\s+|\s*\/\s*/i;
  if (!separador.test(protegido)) {
    return null;
  }

  const partes = protegido
    .split(separador)
    .map((p) =>
      p
        .replace(/BATLLE__Y__ORDONEZ/g, 'Batlle y Ordóñez')
        .replace(/RAMON__Y__CAJAL/g, 'Ramón y Cajal')
        .trim()
    )
    .filter(Boolean);

  if (partes.length < 2) {
    return null;
  }

  return {
    calleA: partes[0],
    calleB: partes[1],
  };
}

function tieneAlturaNumerica(direccionNormalizada) {
  // Detecta un número al final o luego de un nombre de calle (excluyendo fechas tipo "9 de julio" o "3 de febrero")
  return /\b[a-záéíóúñ]{2,}\s+\d{1,5}\b/i.test(direccionNormalizada);
}

async function fetchConTimeout(url, options = {}, timeoutMs = 8000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...options, signal: controller.signal });
  } finally {
    clearTimeout(timer);
  }
}

function construirRegexCalleOverpass(nombreCalle) {
  // Quitamos prefijos de tipo de vía opcionales para coincidir aunque OSM use "Avenida", "Bulevar", "Bartolomé Mitre", etc.
  const base = (nombreCalle || '')
    .replace(/^(avenida|boulevard|bulevar|calle|pasaje)\s+/i, '')
    .trim();

  if (!base) return '';

  const escapado = base.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const flexible = escapado
    .replace(/[aá]/gi, '[aá]')
    .replace(/[eé]/gi, '[eé]')
    .replace(/[ií]/gi, '[ií]')
    .replace(/[oó]/gi, '[oó]')
    .replace(/[uúü]/gi, '[uúü]')
    .replace(/[nñ]/gi, '[nñ]')
    .replace(/\s+/g, '\\s+');

  // Coincide al inicio o luego de espacio para soportar "Bartolomé Mitre" buscando "Mitre"
  return `(^|\\s)${flexible}($|\\s)`;
}

/**
 * Resuelve intersecciones reales ("Calle A y Calle B") buscando el nodo compartido
 * entre ambas vías en Rosario mediante Overpass API de OpenStreetMap.
 */
async function geocodificarInterseccionOverpass(calleA, calleB) {
  const regexA = construirRegexCalleOverpass(calleA);
  const regexB = construirRegexCalleOverpass(calleB);
  if (!regexA || !regexB) return null;

  const query = `[out:json][timeout:8];
way["highway"]["name"~"${regexA}",i](${ROSARIO_OVERPASS_BBOX})->.a;
way["highway"]["name"~"${regexB}",i](${ROSARIO_OVERPASS_BBOX})->.b;
node(w.a)(w.b);
out 5;`;

  for (const endpoint of OVERPASS_ENDPOINTS) {
    try {
      const res = await fetchConTimeout(
        endpoint,
        {
          method: 'POST',
          headers: {
            'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
            Accept: 'application/json',
            'User-Agent': NOMINATIM_HEADERS['User-Agent'],
          },
          body: `data=${encodeURIComponent(query)}`,
        },
        8000
      );
      if (!res.ok) continue;
      const data = await res.json();
      const nodos = (data?.elements || []).filter(
        (el) => el.type === 'node' && estaDentroDeRosario(Number(el.lat), Number(el.lon))
      );
      if (nodos.length === 0) {
        return null;
      }

      // Centroide de los nodos compartidos (útil en avenidas de doble mano)
      const lat = nodos.reduce((acc, n) => acc + Number(n.lat), 0) / nodos.length;
      const lon = nodos.reduce((acc, n) => acc + Number(n.lon), 0) / nodos.length;

      return {
        latitude: Number(lat.toFixed(7)),
        longitude: Number(lon.toFixed(7)),
        displayName: `${calleA} y ${calleB}, Rosario`,
        fuente: 'overpass',
      };
    } catch {
      // Probamos el siguiente mirror de Overpass si hubo timeout o error de red
    }
  }
  return null;
}

/**
 * Consulta la API oficial Georef de Datos Argentina acotada a Rosario, Santa Fe.
 */
async function geocodificarConGeoref(direccionNormalizada) {
  try {
    const params = new URLSearchParams({
      direccion: direccionNormalizada,
      provincia: 'Santa Fe',
      departamento: 'Rosario',
      max: '3',
    });
    const url = `https://apis.datos.gob.ar/georef/api/direcciones?${params.toString()}`;
    const res = await fetchConTimeout(url, { headers: { Accept: 'application/json' } }, 7000);
    if (!res.ok) return null;

    const data = await res.json();
    const lista = Array.isArray(data?.direcciones) ? data.direcciones : [];
    for (const item of lista) {
      const lat = Number(item?.ubicacion?.lat);
      const lon = Number(item?.ubicacion?.lon);
      if (estaDentroDeRosario(lat, lon)) {
        return {
          latitude: Number(lat.toFixed(7)),
          longitude: Number(lon.toFixed(7)),
          displayName: item.nomenclatura || `${direccionNormalizada}, Rosario`,
          fuente: 'georef',
        };
      }
    }
    return null;
  } catch {
    return null;
  }
}

function formatearDisplayNameNominatim(item, fallback) {
  const addr = item?.address;
  if (addr) {
    const partes = [];
    if (addr.tourism || addr.amenity || addr.building || addr.leisure || addr.shop) {
      partes.push(addr.tourism || addr.amenity || addr.building || addr.leisure || addr.shop);
    }
    if (addr.road) {
      partes.push(addr.house_number ? `${addr.road} ${addr.house_number}` : addr.road);
    }
    if (partes.length > 0) {
      return `${partes.join(' · ')}, Rosario`;
    }
  }
  if (item?.display_name) {
    return item.display_name.split(',').slice(0, 3).join(',').trim();
  }
  return fallback;
}

/**
 * Consulta OpenStreetMap Nominatim estrictamente acotado al bounding box de Rosario, AR.
 */
async function geocodificarConNominatim(queryTexto) {
  try {
    const q = queryTexto.toLowerCase().includes('rosario')
      ? queryTexto
      : `${queryTexto}, Rosario, Santa Fe, Argentina`;

    const params = new URLSearchParams({
      format: 'json',
      limit: '3',
      addressdetails: '1',
      countrycodes: 'ar',
      viewbox: ROSARIO_VIEWBOX,
      bounded: '1',
      q,
    });

    const url = `https://nominatim.openstreetmap.org/search?${params.toString()}`;
    const res = await fetchConTimeout(url, { headers: NOMINATIM_HEADERS }, 7000);
    if (!res.ok) return null;

    const data = await res.json();
    if (!Array.isArray(data) || data.length === 0) return null;

    for (const item of data) {
      const lat = parseFloat(item.lat);
      const lon = parseFloat(item.lon);
      if (estaDentroDeRosario(lat, lon)) {
        return {
          latitude: Number(lat.toFixed(7)),
          longitude: Number(lon.toFixed(7)),
          displayName: formatearDisplayNameNominatim(item, queryTexto),
          fuente: 'nominatim',
        };
      }
    }
    return null;
  } catch {
    return null;
  }
}

/**
 * Geocodifica un destino o dirección en Rosario usando:
 * - Overpass API para intersecciones reales ("Calle A y Calle B")
 * - Georef API (Datos Argentina) como fuente primaria para calles con altura
 * - Nominatim estrictamente acotado a Rosario para POIs y respaldo
 */
export async function geocodificarEnRosario(direccionOInteres) {
  const raw = (direccionOInteres || '').trim();
  if (!raw) return null;

  const normalizada = normalizarDireccionRosario(raw);
  if (!normalizada) return null;

  const cacheKey = normalizada.toLowerCase();
  if (geocodeCache.has(cacheKey)) {
    const cached = geocodeCache.get(cacheKey);
    logDev({
      original: raw,
      normalizada,
      fuente: cached ? `${cached.fuente} (cache)` : 'sin_resultado (cache)',
      coords: cached ? [cached.latitude, cached.longitude] : null,
      displayName: cached?.displayName || null,
    });
    return cached;
  }

  let resultado = null;
  const interseccion = detectarInterseccion(normalizada);

  if (interseccion) {
    // 1. Intersección real por nodos compartidos OSM (Overpass)
    resultado = await geocodificarInterseccionOverpass(interseccion.calleA, interseccion.calleB);
    // 2. Respaldo Georef intersección
    if (!resultado) {
      resultado = await geocodificarConGeoref(`${interseccion.calleA} y ${interseccion.calleB}`);
    }
    // 3. Respaldo Nominatim acotado
    if (!resultado) {
      resultado = await geocodificarConNominatim(`${interseccion.calleA} & ${interseccion.calleB}`);
    }
  } else if (tieneAlturaNumerica(normalizada)) {
    // 1. Calle + altura: Georef oficial de Datos Argentina primero
    resultado = await geocodificarConGeoref(normalizada);
    // 2. Respaldo Nominatim acotado a Rosario
    if (!resultado) {
      resultado = await geocodificarConNominatim(normalizada);
    }
  } else {
    // 1. Punto de interés o calle sin altura: Nominatim acotado primero
    resultado = await geocodificarConNominatim(normalizada);
    // 2. Respaldo Georef
    if (!resultado) {
      resultado = await geocodificarConGeoref(normalizada);
    }
  }

  if (resultado) {
    resultado = { ...resultado, normalizada };
    geocodeCache.set(cacheKey, resultado);
  }

  logDev({
    original: raw,
    normalizada,
    fuente: resultado ? resultado.fuente : 'sin_resultado',
    coords: resultado ? [resultado.latitude, resultado.longitude] : null,
    displayName: resultado?.displayName || null,
  });

  return resultado;
}

function esperar(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/**
 * Verifica si una cochera ya trae coordenadas válidas desde el backend.
 */
export function obtenerCoordenadasCocheraApi(cochera) {
  if (!cochera || cochera.latitud == null || cochera.longitud == null) {
    return null;
  }
  const lat = Number(cochera.latitud);
  const lon = Number(cochera.longitud);
  if (!Number.isFinite(lat) || !Number.isFinite(lon) || (lat === 0 && lon === 0)) {
    return null;
  }
  return { latitude: lat, longitude: lon, fuente: 'api' };
}

/**
 * Fallback de geocodificación únicamente para cocheras cuya latitud/longitud vino null desde el backend.
 * Si una dirección falla, la ignora sin romper el mapa.
 */
export async function geocodificarCocherasFallback(
  cocherasSinCoords,
  onCocheraUbicada,
  cancelToken = { cancelled: false }
) {
  if (!Array.isArray(cocherasSinCoords) || cocherasSinCoords.length === 0) return;

  for (const cochera of cocherasSinCoords) {
    if (cancelToken.cancelled) return;
    const dir = (cochera?.direccion || '').trim();
    if (!dir) continue;

    const normalizada = normalizarDireccionRosario(dir);
    const estabaEnCache = geocodeCache.has(normalizada.toLowerCase());

    const coords = await geocodificarEnRosario(dir);
    if (cancelToken.cancelled) return;

    if (coords && typeof onCocheraUbicada === 'function') {
      onCocheraUbicada(cochera.codigo, coords);
    }

    if (!estabaEnCache) {
      await esperar(350);
    }
  }
}

/**
 * Calcula la distancia en metros entre dos coordenadas geográficas usando la fórmula de Haversine.
 */
export function calcularDistanciaMetros(lat1, lon1, lat2, lon2) {
  const R = 6371000;
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);

  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);

  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Math.round(R * c);
}

/**
 * Formatea metros a una cadena legible ("320 m" o "1,4 km").
 */
export function formatearDistancia(metros) {
  if (metros == null || Number.isNaN(metros)) return '';
  if (metros < 1000) {
    return `${Math.round(metros)} m`;
  }
  return `${(metros / 1000).toFixed(1).replace('.', ',')} km`;
}
