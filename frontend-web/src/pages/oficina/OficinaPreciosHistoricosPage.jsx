import { useCallback, useEffect, useState } from 'react';
import {
  actualizarPrecioPlanApi,
  actualizarPrecioVehiculoApi,
  crearPrecioPlanApi,
  crearPrecioVehiculoApi,
  eliminarPrecioPlanApi,
  eliminarPrecioVehiculoApi,
  obtenerPreciosHistoricosApi,
  obtenerTiposPlanOficinaApi,
  obtenerTiposVehiculoOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

function formatearFechaHora(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString('es-AR');
}

function formatearMoneda(val) {
  const num = Number(val);
  if (Number.isNaN(num)) return `$${val}`;
  return `$${num.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export default function OficinaPreciosHistoricosPage() {
  const [tab, setTab] = useState('planes'); // 'planes' | 'vehiculos'
  const [preciosPlanes, setPreciosPlanes] = useState([]);
  const [preciosVehiculos, setPreciosVehiculos] = useState([]);
  const [planes, setPlanes] = useState([]);
  const [tiposVehiculo, setTiposVehiculo] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  // Modal alta/edición
  const [modalAbierto, setModalAbierto] = useState(false);
  const [modoModal, setModoModal] = useState('crear'); // 'crear' | 'editar'
  const [entidadId, setEntidadId] = useState('');
  const [fechaDesdeEdit, setFechaDesdeEdit] = useState('');
  const [precio, setPrecio] = useState('');
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargarTodo = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const [preciosData, planesData, tvData] = await Promise.all([
        obtenerPreciosHistoricosApi(),
        obtenerTiposPlanOficinaApi(),
        obtenerTiposVehiculoOficinaApi(),
      ]);
      setPreciosPlanes(preciosData?.planes || []);
      setPreciosVehiculos(preciosData?.vehiculos || []);
      setPlanes(Array.isArray(planesData) ? planesData : []);
      setTiposVehiculo(Array.isArray(tvData) ? tvData : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los precios históricos.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarTodo();
  }, [cargarTodo]);

  const abrirAlta = () => {
    setModoModal('crear');
    setEntidadId(
      tab === 'planes'
        ? planes[0]?.codigo
          ? String(planes[0].codigo)
          : ''
        : tiposVehiculo[0]?.numero
          ? String(tiposVehiculo[0].numero)
          : ''
    );
    setFechaDesdeEdit('');
    setPrecio('');
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (item) => {
    setModoModal('editar');
    setEntidadId(String(tab === 'planes' ? item.codigoPlan : item.numeroTipoVehiculo));
    setFechaDesdeEdit(item.fechaDesde);
    setPrecio(String(item.precio));
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');
    setGuardando(true);
    try {
      const precioNum = Number(String(precio).replace(',', '.'));
      if (tab === 'planes') {
        if (modoModal === 'editar') {
          await actualizarPrecioPlanApi(Number(entidadId), fechaDesdeEdit, precioNum);
          setExito('Precio histórico de plan actualizado.');
        } else {
          await crearPrecioPlanApi(Number(entidadId), precioNum);
          setExito('Nuevo precio de plan registrado.');
        }
      } else if (modoModal === 'editar') {
        await actualizarPrecioVehiculoApi(Number(entidadId), fechaDesdeEdit, precioNum);
        setExito('Precio histórico de vehículo actualizado.');
      } else {
        await crearPrecioVehiculoApi(Number(entidadId), precioNum);
        setExito('Nuevo precio por tipo de vehículo registrado.');
      }
      setModalAbierto(false);
      await cargarTodo();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el precio.');
    } finally {
      setGuardando(false);
    }
  };

  const handleEliminar = async (item) => {
    if (!window.confirm('¿Eliminar permanentemente este registro histórico de precio?')) return;
    setError('');
    setExito('');
    try {
      if (tab === 'planes') {
        await eliminarPrecioPlanApi(item.codigoPlan, item.fechaDesde);
      } else {
        await eliminarPrecioVehiculoApi(item.numeroTipoVehiculo, item.fechaDesde);
      }
      setExito('Registro de precio eliminado.');
      await cargarTodo();
    } catch (err) {
      setError(err.message || 'No se pudo eliminar el registro.');
    }
  };

  return (
    <OficinaLayout
      titulo="Precios Históricos"
      subtitulo="Consultá y actualizá el tarifario por plan de suscripción y por tipo de vehículo."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nuevo Precio ({tab === 'planes' ? 'Plan' : 'Vehículo'})
        </button>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      <ul className="nav nav-pills mb-3 gap-2">
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link btn-sm ${tab === 'planes' ? 'active' : 'bg-white border'}`}
            onClick={() => setTab('planes')}
          >
            <i className="bi bi-award-fill me-1" />
            Por Plan ({preciosPlanes.length})
          </button>
        </li>
        <li className="nav-item">
          <button
            type="button"
            className={`nav-link btn-sm ${tab === 'vehiculos' ? 'active' : 'bg-white border'}`}
            onClick={() => setTab('vehiculos')}
          >
            <i className="bi bi-car-front-fill me-1" />
            Por Tipo de Vehículo ({preciosVehiculos.length})
          </button>
        </li>
      </ul>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">{tab === 'planes' ? 'Plan' : 'Tipo de Vehículo'}</th>
                <th>Vigencia Desde</th>
                <th>Precio</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="4" className="text-center py-4 text-muted">
                    Cargando precios...
                  </td>
                </tr>
              ) : (tab === 'planes' ? preciosPlanes : preciosVehiculos).length === 0 ? (
                <tr>
                  <td colSpan="4" className="text-center py-4 text-muted">
                    No hay precios registrados en esta categoría.
                  </td>
                </tr>
              ) : (
                (tab === 'planes' ? preciosPlanes : preciosVehiculos).map((item) => {
                  const key =
                    tab === 'planes'
                      ? `p-${item.codigoPlan}-${item.fechaDesde}`
                      : `v-${item.numeroTipoVehiculo}-${item.fechaDesde}`;
                  const etiqueta =
                    tab === 'planes'
                      ? item.nombrePlan || `Plan #${item.codigoPlan}`
                      : item.nombreTipoVehiculo || `Vehículo #${item.numeroTipoVehiculo}`;
                  return (
                    <tr key={key}>
                      <td className="ps-3 fw-semibold">{etiqueta}</td>
                      <td>{formatearFechaHora(item.fechaDesde)}</td>
                      <td className="fw-bold text-primary">{formatearMoneda(item.precio)}</td>
                      <td className="text-end pe-3">
                        <div className="d-inline-flex gap-1">
                          <button
                            type="button"
                            className="btn btn-outline-warning btn-sm text-dark"
                            onClick={() => abrirEdicion(item)}
                          >
                            <i className="bi bi-pencil-square" />
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-sm"
                            onClick={() => handleEliminar(item)}
                          >
                            <i className="bi bi-trash" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      <FormModal
        abierto={modalAbierto}
        titulo={
          modoModal === 'editar'
            ? `Corregir Precio (${tab === 'planes' ? 'Plan' : 'Tipo de Vehículo'})`
            : `Nuevo Precio Vigente (${tab === 'planes' ? 'Plan' : 'Tipo de Vehículo'})`
        }
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">
              {tab === 'planes' ? 'Plan *' : 'Tipo de Vehículo *'}
            </label>
            <select
              className="form-select"
              value={entidadId}
              onChange={(e) => setEntidadId(e.target.value)}
              disabled={modoModal === 'editar'}
              required
            >
              <option value="">Seleccioná una opción...</option>
              {tab === 'planes'
                ? planes.map((p) => (
                    <option key={p.codigo} value={p.codigo}>
                      {p.nombre}
                    </option>
                  ))
                : tiposVehiculo.map((t) => (
                    <option key={t.numero} value={t.numero}>
                      {t.nombre}
                    </option>
                  ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Importe ($) *</label>
            <input
              type="number"
              step="0.01"
              min="0"
              className="form-control"
              placeholder="Ej. 15000.00"
              value={precio}
              onChange={(e) => setPrecio(e.target.value)}
              required
            />
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : 'Guardar Precio'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
