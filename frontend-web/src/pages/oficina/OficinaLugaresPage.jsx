import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  actualizarLugarOficinaApi,
  crearLugarOficinaApi,
  darDeBajaLugarOficinaApi,
  obtenerCocherasOficinaApi,
  obtenerLugaresOficinaApi,
  reactivarLugarOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

export default function OficinaLugaresPage() {
  const [lugares, setLugares] = useState([]);
  const [cocheras, setCocheras] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  // Filtros
  const [filtroCochera, setFiltroCochera] = useState('');
  const [filtroPiso, setFiltroPiso] = useState('');
  const [busqueda, setBusqueda] = useState('');

  // Modal
  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoCodigo, setEditandoCodigo] = useState(null);
  const [form, setForm] = useState({ codigoCochera: '', numeroPiso: '1', descripcion: '' });
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargarCocheras = useCallback(async () => {
    try {
      const data = await obtenerCocherasOficinaApi();
      setCocheras(Array.isArray(data) ? data : []);
    } catch {
      // Silencioso; se mostrará error si falla lugares
    }
  }, []);

  const cargarLugares = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerLugaresOficinaApi({
        codigoCochera: filtroCochera || undefined,
        numeroPiso: filtroPiso !== '' ? filtroPiso : undefined,
      });
      setLugares(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los lugares.');
    } finally {
      setCargando(false);
    }
  }, [filtroCochera, filtroPiso]);

  useEffect(() => {
    cargarCocheras();
  }, [cargarCocheras]);

  useEffect(() => {
    cargarLugares();
  }, [cargarLugares]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return lugares;
    return lugares.filter(
      (l) =>
        (l.descripcion || '').toLowerCase().includes(q) ||
        (l.nombreCochera || '').toLowerCase().includes(q) ||
        String(l.codigo).includes(q)
    );
  }, [lugares, busqueda]);

  const abrirAlta = () => {
    setEditandoCodigo(null);
    setForm({
      codigoCochera: filtroCochera || (cocheras[0]?.codigo ? String(cocheras[0].codigo) : ''),
      numeroPiso: '1',
      descripcion: '',
    });
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (l) => {
    setEditandoCodigo(l.codigo);
    setForm({
      codigoCochera: l.codigoCochera != null ? String(l.codigoCochera) : '',
      numeroPiso: String(l.numeroPiso),
      descripcion: l.descripcion || '',
    });
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');
    setGuardando(true);
    try {
      const payload = {
        codigoCochera: Number(form.codigoCochera),
        numeroPiso: Number(form.numeroPiso),
        descripcion: form.descripcion.trim(),
      };
      if (editandoCodigo) {
        await actualizarLugarOficinaApi(editandoCodigo, payload);
        setExito('Lugar actualizado correctamente.');
      } else {
        await crearLugarOficinaApi(payload);
        setExito('Lugar registrado correctamente.');
      }
      setModalAbierto(false);
      await cargarLugares();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el lugar.');
    } finally {
      setGuardando(false);
    }
  };

  const handleToggleEstado = async (l) => {
    const accion = l.activo ? 'desactivar' : 'reactivar';
    if (!window.confirm(`¿Confirmás ${accion} el Box #${l.codigo} (${l.nombreCochera})?`)) return;
    setError('');
    setExito('');
    try {
      if (l.activo) {
        await darDeBajaLugarOficinaApi(l.codigo);
        setExito('Lugar desactivado correctamente.');
      } else {
        await reactivarLugarOficinaApi(l.codigo);
        setExito('Lugar reactivado correctamente.');
      }
      await cargarLugares();
    } catch (err) {
      setError(err.message || 'No se pudo cambiar el estado del lugar.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Lugares / Boxes"
      subtitulo="Filtrá por cochera o piso, administrá boxes físicos y su disponibilidad."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nuevo Lugar
        </button>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <div className="row g-2">
            <div className="col-md-4">
              <select
                className="form-select form-select-sm"
                value={filtroCochera}
                onChange={(e) => setFiltroCochera(e.target.value)}
              >
                <option value="">Todas las cocheras</option>
                {cocheras.map((c) => (
                  <option key={c.codigo} value={c.codigo}>
                    #{c.codigo} - {c.nombre}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-6 col-md-3">
              <input
                type="number"
                className="form-control form-control-sm"
                placeholder="Filtrar por piso..."
                value={filtroPiso}
                onChange={(e) => setFiltroPiso(e.target.value)}
              />
            </div>
            <div className="col-6 col-md-5">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar por código o descripción..."
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
          </div>
        </div>
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Box #</th>
                <th>Cochera</th>
                <th>Piso</th>
                <th>Descripción</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    Cargando lugares...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    No se encontraron lugares con esos filtros.
                  </td>
                </tr>
              ) : (
                filtrados.map((l) => (
                  <tr key={l.codigo}>
                    <td className="ps-3 fw-bold text-secondary">#{l.codigo}</td>
                    <td className="fw-semibold">{l.nombreCochera || `Cochera #${l.codigoCochera}`}</td>
                    <td>Piso {l.numeroPiso}</td>
                    <td>{l.descripcion}</td>
                    <td>
                      <span className={`badge ${l.activo ? 'text-bg-success' : 'text-bg-danger'}`}>
                        {l.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        <button
                          type="button"
                          className="btn btn-outline-warning btn-sm text-dark"
                          title="Editar"
                          onClick={() => abrirEdicion(l)}
                        >
                          <i className="bi bi-pencil-square" />
                        </button>
                        <button
                          type="button"
                          className={`btn btn-sm ${l.activo ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          title={l.activo ? 'Desactivar' : 'Activar'}
                          onClick={() => handleToggleEstado(l)}
                        >
                          <i className={`bi ${l.activo ? 'bi-ban' : 'bi-arrow-counterclockwise'}`} />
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

      <FormModal
        abierto={modalAbierto}
        titulo={editandoCodigo ? `Editar Lugar #${editandoCodigo}` : 'Registrar Nuevo Lugar'}
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Cochera *</label>
            <select
              className="form-select"
              value={form.codigoCochera}
              onChange={(e) => setForm({ ...form, codigoCochera: e.target.value })}
              required
            >
              <option value="">Seleccioná una cochera...</option>
              {cocheras.map((c) => (
                <option key={c.codigo} value={c.codigo}>
                  #{c.codigo} - {c.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Número de Piso *</label>
            <input
              type="number"
              className="form-control"
              value={form.numeroPiso}
              onChange={(e) => setForm({ ...form, numeroPiso: e.target.value })}
              required
            />
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Descripción *</label>
            <input
              type="text"
              className="form-control"
              placeholder="Ej. Techado cerca de ascensor"
              value={form.descripcion}
              onChange={(e) => setForm({ ...form, descripcion: e.target.value })}
              required
            />
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : editandoCodigo ? 'Actualizar' : 'Guardar'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
