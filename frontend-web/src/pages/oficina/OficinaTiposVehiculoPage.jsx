import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  actualizarTipoVehiculoApi,
  crearTipoVehiculoApi,
  eliminarTipoVehiculoApi,
  obtenerTiposVehiculoOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

export default function OficinaTiposVehiculoPage() {
  const [lista, setLista] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [busqueda, setBusqueda] = useState('');
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoNumero, setEditandoNumero] = useState(null);
  const [nombre, setNombre] = useState('');
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargar = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerTiposVehiculoOficinaApi();
      setLista(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los tipos de vehículo.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return lista;
    return lista.filter((t) => (t.nombre || '').toLowerCase().includes(q));
  }, [lista, busqueda]);

  const abrirAlta = () => {
    setEditandoNumero(null);
    setNombre('');
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (t) => {
    setEditandoNumero(t.numero);
    setNombre(t.nombre || '');
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');
    setGuardando(true);
    try {
      if (editandoNumero) {
        await actualizarTipoVehiculoApi(editandoNumero, nombre.trim());
        setExito('Tipo de vehículo actualizado correctamente.');
      } else {
        await crearTipoVehiculoApi(nombre.trim());
        setExito('Tipo de vehículo registrado correctamente.');
      }
      setModalAbierto(false);
      await cargar();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el tipo de vehículo.');
    } finally {
      setGuardando(false);
    }
  };

  const handleEliminar = async (t) => {
    if (!window.confirm(`¿Eliminar el tipo de vehículo "${t.nombre}"?`)) return;
    setError('');
    setExito('');
    try {
      await eliminarTipoVehiculoApi(t.numero);
      setExito('Tipo de vehículo eliminado correctamente.');
      await cargar();
    } catch (err) {
      setError(err.message || 'No se pudo eliminar el tipo de vehículo.');
    }
  };

  return (
    <OficinaLayout
      titulo="Tipos de Vehículo"
      subtitulo="Categorías vehiculares disponibles para registro y tarifas por hora."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nuevo Tipo de Vehículo
        </button>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <input
            type="text"
            className="form-control form-control-sm"
            placeholder="Buscar por nombre..."
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
          />
        </div>
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Número</th>
                <th>Nombre</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="3" className="text-center py-4 text-muted">
                    Cargando...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="3" className="text-center py-4 text-muted">
                    No hay tipos de vehículo registrados.
                  </td>
                </tr>
              ) : (
                filtrados.map((t) => (
                  <tr key={t.numero}>
                    <td className="ps-3 fw-bold text-secondary">#{t.numero}</td>
                    <td className="fw-semibold">{t.nombre}</td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        <button
                          type="button"
                          className="btn btn-outline-warning btn-sm text-dark"
                          onClick={() => abrirEdicion(t)}
                        >
                          <i className="bi bi-pencil-square" />
                        </button>
                        <button
                          type="button"
                          className="btn btn-outline-danger btn-sm"
                          onClick={() => handleEliminar(t)}
                        >
                          <i className="bi bi-trash" />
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
        titulo={editandoNumero ? `Editar Tipo de Vehículo #${editandoNumero}` : 'Nuevo Tipo de Vehículo'}
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Nombre *</label>
            <input
              type="text"
              className="form-control"
              placeholder="Ej. Automóvil, Moto, Camioneta"
              value={nombre}
              onChange={(e) => setNombre(e.target.value)}
              required
            />
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : 'Guardar'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
