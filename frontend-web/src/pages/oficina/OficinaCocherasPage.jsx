import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png';
import markerIcon from 'leaflet/dist/images/marker-icon.png';
import markerShadow from 'leaflet/dist/images/marker-shadow.png';
import {
  actualizarCocheraOficinaApi,
  crearCocheraOficinaApi,
  darDeBajaCocheraOficinaApi,
  obtenerCocherasOficinaApi,
  reactivarCocheraOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

delete L.Icon.Default.prototype._getIconUrl;
L.Icon.Default.mergeOptions({
  iconRetinaUrl: markerIcon2x,
  iconUrl: markerIcon,
  shadowUrl: markerShadow,
});

const ROSARIO_LAT = -32.9468;
const ROSARIO_LNG = -60.6393;
const ROSARIO_VIEWBOX = '-60.79,-32.86,-60.61,-33.04';

function normalizarDireccionRosario(texto) {
  let s = String(texto || '').trim();
  s = s.replace(/\bal\s+(\d{1,5})\b/gi, '$1');
  s = s.replace(/\bavda\.?\s+/gi, 'Avenida ');
  s = s.replace(/\bav\.?\s+/gi, 'Avenida ');
  s = s.replace(/\bblvd\.?\s+/gi, 'Boulevard ');
  s = s.replace(/\bbv\.?\s+/gi, 'Boulevard ');
  s = s.replace(/\bgral\.?\s+/gi, 'General ');
  s = s.replace(/\bpte\.?\s+/gi, 'Presidente ');
  return s.replace(/\s+/g, ' ').trim();
}

function esCoordValida(lat, lng) {
  return (
    Number.isFinite(lat) &&
    Number.isFinite(lng) &&
    lat >= -90 &&
    lat <= 90 &&
    lng >= -180 &&
    lng <= 180
  );
}

function CocheraLeafletPicker({ latitud, longitud, onSelectCoords }) {
  const containerRef = useRef(null);
  const mapRef = useRef(null);
  const markerRef = useRef(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return undefined;

    const map = L.map(containerRef.current).setView([ROSARIO_LAT, ROSARIO_LNG], 13);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap',
    }).addTo(map);

    map.on('click', (e) => {
      onSelectCoords(e.latlng.lat.toFixed(7), e.latlng.lng.toFixed(7));
    });

    mapRef.current = map;
    setTimeout(() => map.invalidateSize(), 150);

    return () => {
      map.remove();
      mapRef.current = null;
      markerRef.current = null;
    };
  }, [onSelectCoords]);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    const lat = parseFloat(String(latitud).replace(',', '.'));
    const lng = parseFloat(String(longitud).replace(',', '.'));

    if (esCoordValida(lat, lng)) {
      if (!markerRef.current) {
        const marker = L.marker([lat, lng], { draggable: true }).addTo(map);
        marker.on('dragend', (ev) => {
          const pos = ev.target.getLatLng();
          onSelectCoords(pos.lat.toFixed(7), pos.lng.toFixed(7));
        });
        markerRef.current = marker;
      } else {
        markerRef.current.setLatLng([lat, lng]);
      }
      map.setView([lat, lng], Math.max(map.getZoom(), 16));
    } else if (markerRef.current) {
      map.removeLayer(markerRef.current);
      markerRef.current = null;
      map.setView([ROSARIO_LAT, ROSARIO_LNG], 13);
    }
  }, [latitud, longitud, onSelectCoords]);

  return (
    <div
      ref={containerRef}
      style={{ height: 260, width: '100%', borderRadius: 8, border: '1px solid #dee2e6' }}
    />
  );
}

const FORM_INICIAL = {
  nombre: '',
  descripcion: '',
  direccion: '',
  latitud: '',
  longitud: '',
};

export default function OficinaCocherasPage() {
  const [cocheras, setCocheras] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');
  const [busqueda, setBusqueda] = useState('');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoCodigo, setEditandoCodigo] = useState(null);
  const [form, setForm] = useState(FORM_INICIAL);
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');
  const [buscandoGeo, setBuscandoGeo] = useState(false);
  const [avisoGeo, setAvisoGeo] = useState({ texto: '', tipo: 'muted' });

  const cargarCocheras = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerCocherasOficinaApi();
      setCocheras(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las cocheras.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarCocheras();
  }, [cargarCocheras]);

  const filtradas = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return cocheras.filter((c) => {
      if (filtroEstado === 'ACTIVAS' && !c.activa) return false;
      if (filtroEstado === 'INACTIVAS' && c.activa) return false;
      if (!q) return true;
      return (
        (c.nombre || '').toLowerCase().includes(q) ||
        (c.direccion || '').toLowerCase().includes(q) ||
        (c.descripcion || '').toLowerCase().includes(q)
      );
    });
  }, [cocheras, busqueda, filtroEstado]);

  const actualizarCoordsDesdeMapa = useCallback((latStr, lngStr) => {
    setForm((prev) => ({ ...prev, latitud: latStr, longitud: lngStr }));
  }, []);

  const abrirAlta = () => {
    setEditandoCodigo(null);
    setForm(FORM_INICIAL);
    setErrorModal('');
    setAvisoGeo({ texto: '', tipo: 'muted' });
    setModalAbierto(true);
  };

  const abrirEdicion = (c) => {
    setEditandoCodigo(c.codigo);
    setForm({
      nombre: c.nombre || '',
      descripcion: c.descripcion || '',
      direccion: c.direccion || '',
      latitud: c.latitud != null ? String(c.latitud) : '',
      longitud: c.longitud != null ? String(c.longitud) : '',
    });
    setErrorModal('');
    setAvisoGeo({ texto: '', tipo: 'muted' });
    setModalAbierto(true);
  };

  const handleBuscarDireccionEnMapa = async () => {
    const raw = form.direccion.trim();
    if (!raw) {
      setAvisoGeo({ texto: 'Ingresá una dirección antes de buscar en el mapa.', tipo: 'warning' });
      return;
    }
    const norm = normalizarDireccionRosario(raw);
    setBuscandoGeo(true);
    setAvisoGeo({ texto: `Buscando "${norm}" en Rosario...`, tipo: 'primary' });

    try {
      let hallado = null;
      try {
        const urlGeoref = `https://apis.datos.gob.ar/georef/api/direcciones?direccion=${encodeURIComponent(
          norm
        )}&provincia=Santa%20Fe&departamento=Rosario&max=1`;
        const resG = await fetch(urlGeoref);
        if (resG.ok) {
          const dataG = await resG.json();
          const item = dataG?.direcciones?.[0];
          if (item?.ubicacion && esCoordValida(item.ubicacion.lat, item.ubicacion.lon)) {
            hallado = {
              lat: item.ubicacion.lat,
              lng: item.ubicacion.lon,
              label: item.nomenclatura || norm,
            };
          }
        }
      } catch {
        hallado = null;
      }

      if (!hallado) {
        const q = norm.toLowerCase().includes('rosario')
          ? norm
          : `${norm}, Rosario, Santa Fe, Argentina`;
        const urlNom = `https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=ar&viewbox=${encodeURIComponent(
          ROSARIO_VIEWBOX
        )}&bounded=1&q=${encodeURIComponent(q)}`;
        const resN = await fetch(urlNom, { headers: { Accept: 'application/json' } });
        if (resN.ok) {
          const dataN = await resN.json();
          if (Array.isArray(dataN) && dataN.length > 0) {
            const lat = parseFloat(dataN[0].lat);
            const lng = parseFloat(dataN[0].lon);
            if (esCoordValida(lat, lng)) {
              hallado = { lat, lng, label: dataN[0].display_name || norm };
            }
          }
        }
      }

      if (hallado) {
        setForm((prev) => ({
          ...prev,
          latitud: hallado.lat.toFixed(7),
          longitud: hallado.lng.toFixed(7),
        }));
        setAvisoGeo({
          texto: `Ubicado: ${hallado.label} (podés arrastrar el pin para ajustar).`,
          tipo: 'success',
        });
      } else {
        setAvisoGeo({
          texto: `No se encontró "${raw}" en Rosario. Hacé clic en el mapa para fijar el pin manualmente.`,
          tipo: 'warning',
        });
      }
    } finally {
      setBuscandoGeo(false);
    }
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');

    const latStr = String(form.latitud || '').trim().replace(',', '.');
    const lngStr = String(form.longitud || '').trim().replace(',', '.');
    const latNum = latStr ? Number(latStr) : null;
    const lngNum = lngStr ? Number(lngStr) : null;

    if ((latStr && !Number.isFinite(latNum)) || (lngStr && !Number.isFinite(lngNum))) {
      setErrorModal('Latitud y longitud deben ser números válidos.');
      return;
    }

    setGuardando(true);
    try {
      const payload = {
        nombre: form.nombre.trim(),
        descripcion: form.descripcion.trim(),
        direccion: form.direccion.trim(),
        latitud: latNum,
        longitud: lngNum,
      };
      if (editandoCodigo) {
        await actualizarCocheraOficinaApi(editandoCodigo, payload);
        setExito('Cochera actualizada correctamente.');
      } else {
        await crearCocheraOficinaApi(payload);
        setExito('Cochera registrada correctamente.');
      }
      setModalAbierto(false);
      await cargarCocheras();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar la cochera.');
    } finally {
      setGuardando(false);
    }
  };

  const handleToggleEstado = async (c) => {
    const accion = c.activa ? 'dar de baja' : 'reactivar';
    if (!window.confirm(`¿Seguro que deseás ${accion} la cochera "${c.nombre}"?`)) return;
    setError('');
    setExito('');
    try {
      if (c.activa) {
        await darDeBajaCocheraOficinaApi(c.codigo);
        setExito('Cochera dada de baja correctamente.');
      } else {
        await reactivarCocheraOficinaApi(c.codigo);
        setExito('Cochera reactivada correctamente.');
      }
      await cargarCocheras();
    } catch (err) {
      setError(err.message || 'No se pudo cambiar el estado de la cochera.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Cocheras"
      subtitulo="Alta, edición, baja lógica y geolocalización precisa en Rosario."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nueva Cochera
        </button>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <div className="row g-2">
            <div className="col-md-8">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar por nombre, dirección o descripción..."
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
            <div className="col-md-4">
              <select
                className="form-select form-select-sm"
                value={filtroEstado}
                onChange={(e) => setFiltroEstado(e.target.value)}
              >
                <option value="TODOS">Todas</option>
                <option value="ACTIVAS">Solo activas</option>
                <option value="INACTIVAS">Solo inactivas</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Código</th>
                <th>Nombre</th>
                <th>Dirección / GPS</th>
                <th>Descripción</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    Cargando cocheras...
                  </td>
                </tr>
              ) : filtradas.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    No se encontraron cocheras.
                  </td>
                </tr>
              ) : (
                filtradas.map((c) => (
                  <tr key={c.codigo}>
                    <td className="ps-3 fw-bold text-secondary">#{c.codigo}</td>
                    <td className="fw-semibold">{c.nombre}</td>
                    <td>
                      <div>{c.direccion}</div>
                      {c.latitud != null && c.longitud != null ? (
                        <small className="text-success fw-semibold">
                          <i className="bi bi-geo-alt-fill me-1" />
                          {Number(c.latitud).toFixed(5)}, {Number(c.longitud).toFixed(5)}
                        </small>
                      ) : (
                        <small className="text-muted">
                          <i className="bi bi-geo-alt me-1" />
                          Sin GPS
                        </small>
                      )}
                    </td>
                    <td>{c.descripcion}</td>
                    <td>
                      <span className={`badge ${c.activa ? 'text-bg-success' : 'text-bg-danger'}`}>
                        {c.activa ? 'Activa' : 'Inactiva'}
                      </span>
                    </td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        {c.activa && (
                          <button
                            type="button"
                            className="btn btn-outline-warning btn-sm text-dark"
                            title="Editar"
                            onClick={() => abrirEdicion(c)}
                          >
                            <i className="bi bi-pencil-square" />
                          </button>
                        )}
                        <button
                          type="button"
                          className={`btn btn-sm ${c.activa ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          title={c.activa ? 'Dar de baja' : 'Reactivar'}
                          onClick={() => handleToggleEstado(c)}
                        >
                          <i className={`bi ${c.activa ? 'bi-ban' : 'bi-arrow-counterclockwise'}`} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Modal Alta/Edición con Leaflet */}
      <FormModal
        abierto={modalAbierto}
        titulo={editandoCodigo ? `Editar Cochera #${editandoCodigo}` : 'Registrar Nueva Cochera'}
        tamano="modal-lg"
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="row g-3">
            <div className="col-md-6">
              <label className="form-label small fw-bold">Nombre *</label>
              <input
                type="text"
                className="form-control"
                maxLength={50}
                value={form.nombre}
                onChange={(e) => setForm({ ...form, nombre: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Descripción *</label>
              <input
                type="text"
                className="form-control"
                maxLength={255}
                value={form.descripcion}
                onChange={(e) => setForm({ ...form, descripcion: e.target.value })}
                required
              />
            </div>
            <div className="col-12">
              <label className="form-label small fw-bold">Dirección *</label>
              <div className="input-group">
                <input
                  type="text"
                  className="form-control"
                  maxLength={50}
                  placeholder="Ej. Sarmiento 1553"
                  value={form.direccion}
                  onChange={(e) => setForm({ ...form, direccion: e.target.value })}
                  required
                />
                <button
                  type="button"
                  className="btn btn-outline-primary"
                  disabled={buscandoGeo}
                  onClick={handleBuscarDireccionEnMapa}
                >
                  <i className="bi bi-geo-alt me-1" />
                  {buscandoGeo ? 'Buscando...' : 'Buscar en mapa'}
                </button>
              </div>
              {avisoGeo.texto && (
                <div className={`form-text text-${avisoGeo.tipo} fw-semibold`}>{avisoGeo.texto}</div>
              )}
            </div>

            <div className="col-12">
              <div className="d-flex justify-content-between align-items-center mb-1">
                <label className="form-label small fw-bold mb-0">
                  Ubicación en el mapa (clic o arrastrá el pin)
                </label>
                <button
                  type="button"
                  className="btn btn-link btn-sm p-0 text-decoration-none text-secondary"
                  onClick={() => {
                    setForm((prev) => ({ ...prev, latitud: '', longitud: '' }));
                    setAvisoGeo({ texto: '', tipo: 'muted' });
                  }}
                >
                  <i className="bi bi-x-circle me-1" />
                  Limpiar pin
                </button>
              </div>
              <CocheraLeafletPicker
                latitud={form.latitud}
                longitud={form.longitud}
                onSelectCoords={actualizarCoordsDesdeMapa}
              />
            </div>

            <div className="col-md-6">
              <label className="form-label small fw-bold">Latitud (opcional)</label>
              <input
                type="number"
                step="any"
                min="-90"
                max="90"
                className="form-control form-control-sm"
                placeholder="-32.94682"
                value={form.latitud}
                onChange={(e) => setForm({ ...form, latitud: e.target.value })}
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Longitud (opcional)</label>
              <input
                type="number"
                step="any"
                min="-180"
                max="180"
                className="form-control form-control-sm"
                placeholder="-60.63932"
                value={form.longitud}
                onChange={(e) => setForm({ ...form, longitud: e.target.value })}
              />
            </div>
          </div>

          <div className="d-flex justify-content-end gap-2 mt-4">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : editandoCodigo ? 'Actualizar Cochera' : 'Guardar Cochera'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
