import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Keyboard,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import MapView, { Marker } from 'react-native-maps';
import * as Location from 'expo-location';
import { Ionicons } from '@expo/vector-icons';
import { obtenerCocherasApi } from '../api/cocherasApi';
import NuevaReservaModal from '../components/NuevaReservaModal';
import { COLORS } from '../theme/colors';
import {
  calcularDistanciaMetros,
  formatearDistancia,
  geocodificarCocherasFallback,
  geocodificarEnRosario,
  obtenerCoordenadasCocheraApi,
  ROSARIO_REGION,
} from '../utils/geocoding';

export default function CocherasScreen({ navigation }) {
  const mapRef = useRef(null);

  const [vista, setVista] = useState('mapa'); // 'mapa' | 'lista'
  const [cocheras, setCocheras] = useState([]);
  const [coordsPorCochera, setCoordsPorCochera] = useState({});
  const [geocodificandoRed, setGeocodificandoRed] = useState(false);

  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);
  const [error, setError] = useState('');

  // Buscador de lista vs. buscador de destino en Rosario
  const [busquedaLista, setBusquedaLista] = useState('');
  const [busquedaDestino, setBusquedaDestino] = useState('');
  const [buscandoDestino, setBuscandoDestino] = useState(false);
  const [destino, setDestino] = useState(null); // { etiqueta, displayName, fuente, latitude, longitude, tipo: 'destino' | 'ubicacion' }
  const [avisoDestino, setAvisoDestino] = useState('');

  // Ubicación actual del usuario
  const [ubicandoGps, setUbicandoGps] = useState(false);
  const [miUbicacion, setMiUbicacion] = useState(null);

  // Selección en mapa + modal directo de nueva reserva
  const [cocheraSeleccionadaId, setCocheraSeleccionadaId] = useState(null);
  const [modalReservaAbierto, setModalReservaAbierto] = useState(false);
  const [cocheraParaReservaId, setCocheraParaReservaId] = useState(null);

  const cargarCocheras = useCallback(async (esRefresh = false) => {
    if (esRefresh) setRefrescando(true);
    else setCargando(true);
    setError('');
    try {
      const data = await obtenerCocherasApi();
      setCocheras(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las cocheras activas.');
    } finally {
      setCargando(false);
      setRefrescando(false);
    }
  }, []);

  useEffect(() => {
    cargarCocheras(false);
  }, [cargarCocheras]);

  // Usa coordenadas reales de la API; solo geocodifica como fallback las cocheras con lat/lng null
  useEffect(() => {
    if (cocheras.length === 0) return undefined;

    const iniciales = {};
    const pendientesFallback = [];
    for (const c of cocheras) {
      const apiCoords = obtenerCoordenadasCocheraApi(c);
      if (apiCoords) {
        iniciales[c.codigo] = apiCoords;
      } else {
        pendientesFallback.push(c);
      }
    }

    setCoordsPorCochera((prev) => ({
      ...prev,
      ...iniciales,
    }));

    if (pendientesFallback.length === 0) {
      setGeocodificandoRed(false);
      return undefined;
    }

    const cancelToken = { cancelled: false };
    setGeocodificandoRed(true);

    geocodificarCocherasFallback(
      pendientesFallback,
      (codigo, coords) => {
        setCoordsPorCochera((prev) => ({
          ...prev,
          [codigo]: coords,
        }));
      },
      cancelToken
    ).finally(() => {
      if (!cancelToken.cancelled) {
        setGeocodificandoRed(false);
      }
    });

    return () => {
      cancelToken.cancelled = true;
    };
  }, [cocheras]);

  const puntoReferencia = destino || miUbicacion;

  // Enriquecemos cocheras con coordenadas y distancia Haversine al destino/ubicación
  const cocherasConGeo = useMemo(() => {
    return cocheras.map((c) => {
      const coords = coordsPorCochera[c.codigo] || null;
      let distanciaMetros = null;
      if (coords && puntoReferencia) {
        distanciaMetros = calcularDistanciaMetros(
          puntoReferencia.latitude,
          puntoReferencia.longitude,
          coords.latitude,
          coords.longitude
        );
      }
      return {
        ...c,
        coords,
        distanciaMetros,
      };
    });
  }, [cocheras, coordsPorCochera, puntoReferencia]);

  // Cocheras ordenadas por cercanía (cuando hay destino o ubicación)
  const cocherasCercanas = useMemo(() => {
    if (!puntoReferencia) return [];
    return cocherasConGeo
      .filter((c) => c.coords && c.distanciaMetros != null)
      .sort((a, b) => a.distanciaMetros - b.distanciaMetros);
  }, [cocherasConGeo, puntoReferencia]);

  // Lista filtrada (y ordenada por distancia si hay punto de referencia)
  const filtradasLista = useMemo(() => {
    const q = busquedaLista.trim().toLowerCase();
    const base = !q
      ? cocherasConGeo
      : cocherasConGeo.filter(
          (c) =>
            (c.nombre && c.nombre.toLowerCase().includes(q)) ||
            (c.direccion && c.direccion.toLowerCase().includes(q)) ||
            (c.descripcion && c.descripcion.toLowerCase().includes(q))
        );

    if (!puntoReferencia) return base;
    return [...base].sort((a, b) => {
      if (a.distanciaMetros == null && b.distanciaMetros == null) return 0;
      if (a.distanciaMetros == null) return 1;
      if (b.distanciaMetros == null) return -1;
      return a.distanciaMetros - b.distanciaMetros;
    });
  }, [cocherasConGeo, busquedaLista, puntoReferencia]);

  const cocheraSeleccionada = useMemo(
    () => cocherasConGeo.find((c) => c.codigo === cocheraSeleccionadaId) || null,
    [cocherasConGeo, cocheraSeleccionadaId]
  );

  const enfocarCoordenadas = useCallback((latitude, longitude, delta = 0.018) => {
    mapRef.current?.animateToRegion(
      {
        latitude,
        longitude,
        latitudeDelta: delta,
        longitudeDelta: delta,
      },
      450
    );
  }, []);

  const handleBuscarDestino = async () => {
    const query = busquedaDestino.trim();
    if (!query) return;
    Keyboard.dismiss();
    setAvisoDestino('');
    setBuscandoDestino(true);
    try {
      const res = await geocodificarEnRosario(query);
      if (!res) {
        setDestino(null);
        setAvisoDestino(
          `No encontramos "${query}" en Rosario. Probá con calle y altura (ej. "Sarmiento 1553") o intersección (ej. "Mitre y 9 de julio").`
        );
        return;
      }
      const nuevoDestino = {
        etiqueta: res.displayName || query,
        queryOriginal: query,
        fuente: res.fuente,
        latitude: res.latitude,
        longitude: res.longitude,
        tipo: 'destino',
      };
      setDestino(nuevoDestino);
      setAvisoDestino('');
      setCocheraSeleccionadaId(null);
      enfocarCoordenadas(res.latitude, res.longitude, 0.022);
    } catch {
      setAvisoDestino('No se pudo consultar el servicio de mapas en este momento.');
    } finally {
      setBuscandoDestino(false);
    }
  };

  const limpiarDestino = () => {
    setBusquedaDestino('');
    setDestino(null);
    setAvisoDestino('');
    setCocheraSeleccionadaId(null);
    mapRef.current?.animateToRegion(ROSARIO_REGION, 450);
  };

  const handleCentrarEnMiUbicacion = async () => {
    setUbicandoGps(true);
    try {
      const { status } = await Location.requestForegroundPermissionsAsync();
      if (status !== 'granted') {
        Alert.alert(
          'Permiso de ubicación denegado',
          'Podés seguir buscando destinos manualmente en la barra superior o habilitar la ubicación desde los ajustes del teléfono.'
        );
        return;
      }
      const pos = await Location.getCurrentPositionAsync({
        accuracy: Location.Accuracy.Balanced,
      });
      const coords = {
        etiqueta: 'Tu ubicación actual',
        latitude: pos.coords.latitude,
        longitude: pos.coords.longitude,
        tipo: 'ubicacion',
      };
      setMiUbicacion(coords);
      enfocarCoordenadas(coords.latitude, coords.longitude, 0.02);
    } catch {
      Alert.alert(
        'Ubicación no disponible',
        'No pudimos obtener tu posición GPS en este momento. Verificá que el GPS esté activado.'
      );
    } finally {
      setUbicandoGps(false);
    }
  };

  const seleccionarCocheraEnMapa = (cochera) => {
    setCocheraSeleccionadaId(cochera.codigo);
    if (cochera.coords) {
      enfocarCoordenadas(cochera.coords.latitude, cochera.coords.longitude, 0.015);
    }
  };

  const abrirModalReserva = (codigoCochera) => {
    setCocheraParaReservaId(codigoCochera);
    setModalReservaAbierto(true);
  };

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando red de cocheras...</Text>
      </View>
    );
  }

  const cuposSeleccionada = Array.isArray(cocheraSeleccionada?.cuposPorModalidad)
    ? cocheraSeleccionada.cuposPorModalidad
    : [];

  return (
    <View style={styles.container}>
      {/* Barra superior: Toggle Mapa / Lista */}
      <View style={styles.topControls}>
        <View style={styles.toggleContainer}>
          <Pressable
            style={[styles.toggleBtn, vista === 'mapa' && styles.toggleBtnActive]}
            onPress={() => setVista('mapa')}
          >
            <Ionicons
              name="map-outline"
              size={16}
              color={vista === 'mapa' ? '#ffffff' : COLORS.textSecondary}
            />
            <Text style={[styles.toggleText, vista === 'mapa' && styles.toggleTextActive]}>
              Mapa
            </Text>
          </Pressable>
          <Pressable
            style={[styles.toggleBtn, vista === 'lista' && styles.toggleBtnActive]}
            onPress={() => setVista('lista')}
          >
            <Ionicons
              name="list-outline"
              size={16}
              color={vista === 'lista' ? '#ffffff' : COLORS.textSecondary}
            />
            <Text style={[styles.toggleText, vista === 'lista' && styles.toggleTextActive]}>
              Lista ({cocheras.length})
            </Text>
          </Pressable>
        </View>

        {vista === 'mapa' ? (
          <>
            <View style={styles.destSearchRow}>
              <View style={styles.destSearchBox}>
                <Ionicons name="navigate-outline" size={18} color={COLORS.primary} />
                <TextInput
                  style={styles.searchInput}
                  placeholder="¿A dónde querés ir? (ej. Mitre y 9 de julio)"
                  placeholderTextColor={COLORS.textMuted}
                  value={busquedaDestino}
                  onChangeText={(txt) => {
                    setBusquedaDestino(txt);
                    if (avisoDestino) setAvisoDestino('');
                  }}
                  returnKeyType="search"
                  onSubmitEditing={handleBuscarDestino}
                />
                {busquedaDestino.length > 0 || destino ? (
                  <Pressable onPress={limpiarDestino} hitSlop={8}>
                    <Ionicons name="close-circle" size={18} color={COLORS.textMuted} />
                  </Pressable>
                ) : null}
              </View>
              <Pressable
                style={[styles.searchGoBtn, buscandoDestino && styles.btnDisabled]}
                disabled={buscandoDestino}
                onPress={handleBuscarDestino}
                accessibilityLabel="Buscar destino"
              >
                {buscandoDestino ? (
                  <ActivityIndicator size="small" color="#ffffff" />
                ) : (
                  <Ionicons name="search" size={18} color="#ffffff" />
                )}
              </Pressable>
            </View>

            {destino ? (
              <View style={styles.destResolvedBar}>
                <Ionicons name="checkmark-circle" size={15} color={COLORS.success} />
                <Text style={styles.destResolvedText} numberOfLines={2}>
                  Destino ubicado: <Text style={styles.destResolvedBold}>{destino.etiqueta}</Text>
                </Text>
                <Pressable onPress={limpiarDestino} hitSlop={6}>
                  <Text style={styles.clearLink}>Limpiar</Text>
                </Pressable>
              </View>
            ) : avisoDestino ? (
              <View style={styles.destWarningBar}>
                <Ionicons name="alert-circle" size={15} color={COLORS.warning} />
                <Text style={styles.destWarningText}>{avisoDestino}</Text>
              </View>
            ) : null}
          </>
        ) : (
          <View style={styles.listSearchBox}>
            <Ionicons name="search" size={18} color={COLORS.textMuted} />
            <TextInput
              style={styles.searchInput}
              placeholder="Filtrar cocheras por nombre o dirección..."
              placeholderTextColor={COLORS.textMuted}
              value={busquedaLista}
              onChangeText={setBusquedaLista}
            />
            {busquedaLista.length > 0 ? (
              <Pressable onPress={() => setBusquedaLista('')} hitSlop={8}>
                <Ionicons name="close-circle" size={18} color={COLORS.textMuted} />
              </Pressable>
            ) : null}
          </View>
        )}
      </View>

      {error ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorText}>{error}</Text>
        </View>
      ) : null}

      {/* VISTA MAPA */}
      {vista === 'mapa' ? (
        <View style={styles.mapContainer}>
          <MapView
            ref={mapRef}
            style={styles.map}
            initialRegion={ROSARIO_REGION}
            showsUserLocation={Boolean(miUbicacion)}
            showsMyLocationButton={false}
            onPress={() => setCocheraSeleccionadaId(null)}
          >
            {/* Marcadores de cocheras */}
            {cocherasConGeo.map((c) => {
              if (!c.coords) return null;
              const esSeleccionada = c.codigo === cocheraSeleccionadaId;
              return (
                <Marker
                  key={`cochera-${c.codigo}`}
                  coordinate={{
                    latitude: c.coords.latitude,
                    longitude: c.coords.longitude,
                  }}
                  title={c.nombre}
                  description={
                    c.distanciaMetros != null
                      ? `${c.direccion} · a ${formatearDistancia(c.distanciaMetros)}`
                      : c.direccion
                  }
                  pinColor={esSeleccionada ? COLORS.gold : COLORS.primary}
                  onPress={(e) => {
                    e.stopPropagation();
                    seleccionarCocheraEnMapa(c);
                  }}
                />
              );
            })}

            {/* Pin de destino buscado */}
            {destino ? (
              <Marker
                coordinate={{
                  latitude: destino.latitude,
                  longitude: destino.longitude,
                }}
                title={`Destino: ${destino.etiqueta}`}
                description="Punto buscado en Rosario"
                pinColor={COLORS.danger}
              />
            ) : null}
          </MapView>

          {/* Indicador sutil mientras resuelve direcciones */}
          {geocodificandoRed ? (
            <View style={styles.geocodingPill}>
              <ActivityIndicator size="small" color={COLORS.primary} />
              <Text style={styles.geocodingText}>Ubicando cocheras en Rosario...</Text>
            </View>
          ) : null}

          {/* Botones flotantes en el mapa (Mi Ubicación + Reset Rosario) */}
          <View style={styles.mapFloatingBtns}>
            <Pressable
              style={styles.floatingBtn}
              onPress={handleCentrarEnMiUbicacion}
              disabled={ubicandoGps}
              accessibilityLabel="Centrar en mi ubicación"
            >
              {ubicandoGps ? (
                <ActivityIndicator size="small" color={COLORS.primary} />
              ) : (
                <Ionicons name="locate" size={22} color={COLORS.primary} />
              )}
            </Pressable>
            <Pressable
              style={styles.floatingBtn}
              onPress={() => {
                setCocheraSeleccionadaId(null);
                mapRef.current?.animateToRegion(ROSARIO_REGION, 450);
              }}
              accessibilityLabel="Ver todo Rosario"
            >
              <Ionicons name="earth-outline" size={21} color={COLORS.textSecondary} />
            </Pressable>
          </View>

          {/* Tira de cocheras más cercanas cuando hay destino o ubicación y no hay tarjeta abierta */}
          {!cocheraSeleccionada && puntoReferencia && cocherasCercanas.length > 0 ? (
            <View style={styles.nearbyTray}>
              <View style={styles.nearbyHeader}>
                <View style={styles.nearbyTitleRow}>
                  <Ionicons
                    name={destino ? 'flag' : 'locate'}
                    size={14}
                    color={destino ? COLORS.danger : COLORS.primary}
                  />
                  <Text style={styles.nearbyTitle} numberOfLines={1}>
                    Más cercanas a {puntoReferencia.etiqueta}
                  </Text>
                </View>
                {destino ? (
                  <Pressable onPress={limpiarDestino}>
                    <Text style={styles.clearLink}>Limpiar</Text>
                  </Pressable>
                ) : null}
              </View>

              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.nearbyScroll}
              >
                {cocherasCercanas.map((c, idx) => (
                  <Pressable
                    key={c.codigo}
                    style={styles.nearbyCard}
                    onPress={() => seleccionarCocheraEnMapa(c)}
                  >
                    <View style={styles.nearbyCardTop}>
                      <Text style={styles.nearbyRank}>#{idx + 1}</Text>
                      <View style={styles.distanceBadge}>
                        <Text style={styles.distanceBadgeText}>
                          {formatearDistancia(c.distanciaMetros)}
                        </Text>
                      </View>
                    </View>
                    <Text style={styles.nearbyName} numberOfLines={1}>
                      {c.nombre}
                    </Text>
                    <Text style={styles.nearbyAddr} numberOfLines={1}>
                      {c.direccion}
                    </Text>
                  </Pressable>
                ))}
              </ScrollView>
            </View>
          ) : null}

          {/* Tarjeta inferior (Callout) al tocar un marcador de cochera */}
          {cocheraSeleccionada ? (
            <View style={styles.bottomCard}>
              <View style={styles.bottomCardHeader}>
                <View style={{ flex: 1 }}>
                  <View style={styles.bottomTitleRow}>
                    <Text style={styles.bottomTitle} numberOfLines={1}>
                      {cocheraSeleccionada.nombre}
                    </Text>
                    {cocheraSeleccionada.distanciaMetros != null ? (
                      <View style={styles.distanceBadge}>
                        <Text style={styles.distanceBadgeText}>
                          a {formatearDistancia(cocheraSeleccionada.distanciaMetros)}
                        </Text>
                      </View>
                    ) : null}
                  </View>
                  <View style={styles.infoRow}>
                    <Ionicons name="location-outline" size={14} color={COLORS.accent} />
                    <Text style={styles.addressText} numberOfLines={1}>
                      {cocheraSeleccionada.direccion}
                    </Text>
                  </View>
                </View>
                <Pressable
                  style={styles.closeCardBtn}
                  onPress={() => setCocheraSeleccionadaId(null)}
                  hitSlop={8}
                >
                  <Ionicons name="close" size={20} color={COLORS.textMuted} />
                </Pressable>
              </View>

              {cuposSeleccionada.length > 0 ? (
                <ScrollView
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  contentContainerStyle={styles.calloutCuposRow}
                >
                  {cuposSeleccionada.map((cp) => (
                    <View
                      key={cp.numeroTipoEstadia}
                      style={[
                        styles.calloutCupoChip,
                        cp.cupo > 0 ? styles.calloutCupoOn : styles.calloutCupoOff,
                      ]}
                    >
                      <Text
                        style={[
                          styles.calloutCupoText,
                          cp.cupo > 0 ? styles.calloutCupoTextOn : styles.calloutCupoTextOff,
                        ]}
                      >
                        {cp.descripcionTipoEstadia}: {cp.cupo > 0 ? `${cp.cupo}` : 'No hab.'}
                      </Text>
                    </View>
                  ))}
                </ScrollView>
              ) : null}

              {cuposSeleccionada.some((cp) => cp.cupo > 0) ? (
                <Pressable
                  style={styles.reservarAquiBtn}
                  onPress={() => abrirModalReserva(cocheraSeleccionada.codigo)}
                >
                  <Ionicons name="calendar-outline" size={17} color="#ffffff" />
                  <Text style={styles.reservarAquiText}>Reservar aquí</Text>
                </Pressable>
              ) : (
                <View style={styles.sinCupoBox}>
                  <Text style={styles.sinCupoText}>Sin modalidades habilitadas para reserva eventual</Text>
                </View>
              )}
            </View>
          ) : null}
        </View>
      ) : (
        /* VISTA LISTA */
        <FlatList
          data={filtradasLista}
          keyExtractor={(item) => String(item.codigo)}
          contentContainerStyle={styles.listContent}
          refreshControl={
            <RefreshControl
              refreshing={refrescando}
              onRefresh={() => cargarCocheras(true)}
              colors={[COLORS.primary]}
            />
          }
          ListHeaderComponent={
            puntoReferencia ? (
              <View style={styles.refBanner}>
                <Ionicons name="navigate" size={15} color={COLORS.primary} />
                <Text style={styles.refBannerText} numberOfLines={1}>
                  Ordenadas por cercanía a: {puntoReferencia.etiqueta}
                </Text>
                {destino ? (
                  <Pressable onPress={limpiarDestino}>
                    <Text style={styles.clearLink}>Quitar</Text>
                  </Pressable>
                ) : null}
              </View>
            ) : null
          }
          ListEmptyComponent={
            <View style={styles.emptyBox}>
              <Ionicons name="business-outline" size={40} color={COLORS.textMuted} />
              <Text style={styles.mutedText}>No se encontraron cocheras activas.</Text>
            </View>
          }
          renderItem={({ item }) => {
            const cupos = Array.isArray(item.cuposPorModalidad) ? item.cuposPorModalidad : [];
            return (
              <View style={styles.card}>
                <View style={styles.cardHeader}>
                  <Text style={styles.cardTitle}>{item.nombre}</Text>
                  {item.distanciaMetros != null ? (
                    <View style={styles.distanceBadge}>
                      <Text style={styles.distanceBadgeText}>
                        {formatearDistancia(item.distanciaMetros)}
                      </Text>
                    </View>
                  ) : (
                    <View style={styles.badgeActive}>
                      <Text style={styles.badgeActiveText}>Activa</Text>
                    </View>
                  )}
                </View>

                <View style={styles.infoRow}>
                  <Ionicons name="location-outline" size={15} color={COLORS.accent} />
                  <Text style={styles.addressText}>{item.direccion}</Text>
                </View>

                {item.descripcion ? <Text style={styles.descText}>{item.descripcion}</Text> : null}

                <View style={styles.statsRow}>
                  <View style={styles.statChip}>
                    <Text style={styles.statChipText}>{item.lugaresActivos} boxes activos</Text>
                  </View>
                  {item.cupoMensualistas > 0 ? (
                    <View style={styles.statChipMuted}>
                      <Text style={styles.statChipMutedText}>
                        {item.cupoMensualistas} mensualistas
                      </Text>
                    </View>
                  ) : null}
                </View>

                {cupos.length > 0 ? (
                  <View style={styles.cuposBox}>
                    <Text style={styles.cuposLabel}>CUPOS POR MODALIDAD</Text>
                    {cupos.map((c) => (
                      <View key={c.numeroTipoEstadia} style={styles.cupoRow}>
                        <Text style={styles.cupoName}>{c.descripcionTipoEstadia}</Text>
                        <View
                          style={[
                            styles.cupoBadge,
                            c.cupo > 0 ? styles.cupoBadgeOn : styles.cupoBadgeOff,
                          ]}
                        >
                          <Text style={styles.cupoBadgeText}>
                            {c.cupo > 0 ? `${c.cupo} cupos` : 'No hab.'}
                          </Text>
                        </View>
                      </View>
                    ))}
                  </View>
                ) : null}

                <View style={styles.cardActionsRow}>
                  {item.coords ? (
                    <Pressable
                      style={styles.verEnMapaBtn}
                      onPress={() => {
                        setVista('mapa');
                        setTimeout(() => seleccionarCocheraEnMapa(item), 150);
                      }}
                    >
                      <Ionicons name="map-outline" size={16} color={COLORS.primary} />
                      <Text style={styles.verEnMapaText}>Ver en mapa</Text>
                    </Pressable>
                  ) : null}

                  {cupos.some((c) => c.cupo > 0) ? (
                    <Pressable
                      style={[styles.reservarAquiBtn, { flex: 1, marginTop: 0 }]}
                      onPress={() => abrirModalReserva(item.codigo)}
                    >
                      <Ionicons name="calendar-outline" size={16} color="#ffffff" />
                      <Text style={styles.reservarAquiText}>Reservar aquí</Text>
                    </Pressable>
                  ) : null}
                </View>
              </View>
            );
          }}
        />
      )}

      {/* Modal directo de Nueva Reserva */}
      <NuevaReservaModal
        visible={modalReservaAbierto}
        cocheraInicialId={cocheraParaReservaId}
        onClose={() => setModalReservaAbierto(false)}
        onReservaCreada={() => {
          setModalReservaAbierto(false);
          navigation.navigate('Reservas', { refrescar: true, ts: Date.now() });
        }}
        onIrAVehiculos={() => {
          setModalReservaAbierto(false);
          navigation.navigate('Vehiculos');
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: COLORS.background },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24 },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 10 },
  topControls: {
    backgroundColor: COLORS.surface,
    paddingHorizontal: 14,
    paddingTop: 10,
    paddingBottom: 10,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.border,
    gap: 8,
  },
  toggleContainer: {
    flexDirection: 'row',
    backgroundColor: COLORS.background,
    borderRadius: 12,
    padding: 3,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  toggleBtn: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingVertical: 7,
    borderRadius: 9,
  },
  toggleBtnActive: {
    backgroundColor: COLORS.primary,
  },
  toggleText: { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary },
  toggleTextActive: { color: '#ffffff' },
  destSearchRow: { flexDirection: 'row', gap: 8, alignItems: 'center' },
  destSearchBox: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.background,
    paddingHorizontal: 12,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  listSearchBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.background,
    paddingHorizontal: 12,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  searchInput: { flex: 1, paddingVertical: 9, fontSize: 14, color: COLORS.text },
  searchGoBtn: {
    backgroundColor: COLORS.primary,
    width: 42,
    height: 42,
    borderRadius: 12,
    alignItems: 'center',
    justifyContent: 'center',
  },
  destResolvedBar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: COLORS.successSoft,
    paddingHorizontal: 10,
    paddingVertical: 7,
    borderRadius: 10,
  },
  destResolvedText: { flex: 1, fontSize: 12, color: COLORS.text },
  destResolvedBold: { fontWeight: '800', color: COLORS.primary },
  destWarningBar: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 6,
    backgroundColor: COLORS.warningSoft,
    paddingHorizontal: 10,
    paddingVertical: 8,
    borderRadius: 10,
  },
  destWarningText: { flex: 1, fontSize: 12, fontWeight: '600', color: COLORS.warning },
  btnDisabled: { opacity: 0.55 },
  errorBox: {
    backgroundColor: COLORS.dangerSoft,
    margin: 12,
    padding: 12,
    borderRadius: 10,
  },
  errorText: { color: COLORS.danger, fontSize: 13, fontWeight: '600' },

  // Mapa
  mapContainer: { flex: 1, position: 'relative' },
  map: { flex: 1 },
  geocodingPill: {
    position: 'absolute',
    top: 12,
    alignSelf: 'center',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: 'rgba(255,255,255,0.95)',
    paddingHorizontal: 14,
    paddingVertical: 7,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: COLORS.border,
    elevation: 3,
    shadowColor: '#000',
    shadowOpacity: 0.12,
    shadowRadius: 6,
    shadowOffset: { width: 0, height: 2 },
  },
  geocodingText: { fontSize: 12, fontWeight: '700', color: COLORS.primary },
  mapFloatingBtns: {
    position: 'absolute',
    top: 12,
    right: 12,
    gap: 8,
  },
  floatingBtn: {
    width: 44,
    height: 44,
    borderRadius: 12,
    backgroundColor: 'rgba(255,255,255,0.96)',
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: COLORS.border,
    elevation: 4,
    shadowColor: '#000',
    shadowOpacity: 0.14,
    shadowRadius: 6,
    shadowOffset: { width: 0, height: 2 },
  },

  // Tira de más cercanas
  nearbyTray: {
    position: 'absolute',
    left: 12,
    right: 12,
    bottom: 12,
    backgroundColor: 'rgba(255,255,255,0.97)',
    borderRadius: 16,
    paddingVertical: 10,
    borderWidth: 1,
    borderColor: COLORS.border,
    elevation: 5,
    shadowColor: '#000',
    shadowOpacity: 0.16,
    shadowRadius: 8,
    shadowOffset: { width: 0, height: 3 },
  },
  nearbyHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingHorizontal: 12,
    marginBottom: 8,
    gap: 8,
  },
  nearbyTitleRow: { flexDirection: 'row', alignItems: 'center', gap: 6, flex: 1 },
  nearbyTitle: { fontSize: 13, fontWeight: '800', color: COLORS.text, flex: 1 },
  clearLink: { fontSize: 12, fontWeight: '800', color: COLORS.accent },
  nearbyScroll: { paddingHorizontal: 12, gap: 10 },
  nearbyCard: {
    width: 175,
    backgroundColor: COLORS.background,
    borderRadius: 12,
    padding: 10,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  nearbyCardTop: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 4,
  },
  nearbyRank: { fontSize: 11, fontWeight: '800', color: COLORS.textMuted },
  nearbyName: { fontSize: 13, fontWeight: '800', color: COLORS.text },
  nearbyAddr: { fontSize: 11, color: COLORS.textSecondary, marginTop: 2 },

  // Callout inferior de cochera seleccionada
  bottomCard: {
    position: 'absolute',
    left: 12,
    right: 12,
    bottom: 12,
    backgroundColor: COLORS.surface,
    borderRadius: 18,
    padding: 14,
    borderWidth: 1,
    borderColor: COLORS.border,
    elevation: 6,
    shadowColor: '#000',
    shadowOpacity: 0.18,
    shadowRadius: 10,
    shadowOffset: { width: 0, height: 3 },
  },
  bottomCardHeader: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: 8,
  },
  bottomTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginBottom: 4,
  },
  bottomTitle: { flex: 1, fontSize: 16, fontWeight: '800', color: COLORS.text },
  closeCardBtn: {
    padding: 4,
    borderRadius: 999,
    backgroundColor: COLORS.background,
  },
  calloutCuposRow: { gap: 6, paddingVertical: 6 },
  calloutCupoChip: {
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 8,
    borderWidth: 1,
  },
  calloutCupoOn: {
    backgroundColor: COLORS.infoSoft,
    borderColor: '#bae6fd',
  },
  calloutCupoOff: {
    backgroundColor: COLORS.background,
    borderColor: COLORS.border,
  },
  calloutCupoText: { fontSize: 12, fontWeight: '700' },
  calloutCupoTextOn: { color: COLORS.primary },
  calloutCupoTextOff: { color: COLORS.textMuted },
  sinCupoBox: {
    marginTop: 8,
    backgroundColor: COLORS.background,
    paddingVertical: 9,
    borderRadius: 10,
    alignItems: 'center',
  },
  sinCupoText: { fontSize: 12, fontWeight: '700', color: COLORS.textMuted },

  // Badges y Lista
  distanceBadge: {
    backgroundColor: COLORS.infoSoft,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 999,
  },
  distanceBadgeText: { color: COLORS.primary, fontSize: 11, fontWeight: '800' },
  refBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.infoSoft,
    paddingHorizontal: 12,
    paddingVertical: 9,
    borderRadius: 12,
    marginBottom: 2,
  },
  refBannerText: { flex: 1, fontSize: 12, fontWeight: '700', color: COLORS.primary },
  listContent: { padding: 14, gap: 12 },
  emptyBox: { alignItems: 'center', paddingVertical: 48 },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  cardHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: 8,
    marginBottom: 6,
  },
  cardTitle: { flex: 1, fontSize: 17, fontWeight: '800', color: COLORS.text },
  badgeActive: {
    backgroundColor: COLORS.successSoft,
    paddingHorizontal: 10,
    paddingVertical: 3,
    borderRadius: 999,
  },
  badgeActiveText: { color: COLORS.success, fontSize: 12, fontWeight: '700' },
  infoRow: { flexDirection: 'row', alignItems: 'center', gap: 5, marginBottom: 4 },
  addressText: { color: COLORS.textSecondary, fontSize: 13, flex: 1 },
  descText: { color: COLORS.textMuted, fontSize: 13, marginBottom: 10 },
  statsRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 12 },
  statChip: {
    backgroundColor: COLORS.infoSoft,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 8,
  },
  statChipText: { color: COLORS.info, fontSize: 12, fontWeight: '700' },
  statChipMuted: {
    backgroundColor: COLORS.background,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 8,
  },
  statChipMutedText: { color: COLORS.textSecondary, fontSize: 12, fontWeight: '600' },
  cuposBox: { borderTopWidth: 1, borderTopColor: COLORS.border, paddingTop: 10, gap: 6 },
  cuposLabel: { fontSize: 11, fontWeight: '800', color: COLORS.textMuted, letterSpacing: 0.5 },
  cupoRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: COLORS.background,
    paddingHorizontal: 10,
    paddingVertical: 7,
    borderRadius: 8,
  },
  cupoName: { fontSize: 13, fontWeight: '600', color: COLORS.text },
  cupoBadge: { paddingHorizontal: 8, paddingVertical: 3, borderRadius: 6 },
  cupoBadgeOn: { backgroundColor: COLORS.primary },
  cupoBadgeOff: { backgroundColor: COLORS.textMuted },
  cupoBadgeText: { color: '#ffffff', fontSize: 11, fontWeight: '700' },
  cardActionsRow: {
    flexDirection: 'row',
    gap: 8,
    marginTop: 12,
  },
  verEnMapaBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 5,
    paddingHorizontal: 12,
    paddingVertical: 11,
    borderRadius: 10,
    borderWidth: 1.5,
    borderColor: COLORS.primary,
    backgroundColor: '#ffffff',
  },
  verEnMapaText: { color: COLORS.primary, fontSize: 13, fontWeight: '700' },
  reservarAquiBtn: {
    marginTop: 8,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    backgroundColor: COLORS.primary,
    paddingVertical: 11,
    borderRadius: 10,
  },
  reservarAquiText: { color: '#ffffff', fontSize: 13, fontWeight: '700' },
});
