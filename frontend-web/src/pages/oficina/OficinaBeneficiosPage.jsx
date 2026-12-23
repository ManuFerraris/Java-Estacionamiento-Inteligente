import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  actualizarBeneficioApi,
  crearBeneficioApi,
  darDeBajaBeneficioApi,
  obtenerBeneficiosOficinaApi,
  obtenerTiposPlanOficinaApi,
  reactivarBeneficioApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

export default function OficinaBeneficiosPage() {
  const [beneficios, setBeneficios] = useState([]);
  const [planes, setPlanes] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [filtroPlan, setFiltroPlan] = useState('');
  const [busqueda, setBusqueda] = useState('');
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  const [modalAbierto, setModalAbierto] = useState(false);
  const [editando, setEditando] = useState(null); // { codigoPlan, numero }
  const [codigoPlan, setCodigoPlan] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargar = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const [bData, pData] = await Promise.all([
        obtenerBeneficiosOficinaApi(),
        obtenerTiposPlanOficinaApi(),
      ]);
      setBeneficios(Array.isArray(bData) ? bData : []);
      setPlanes(Array.isArray(pData) ? pData : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los beneficios.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return beneficios.filter((b) => {
      if (filtroPlan && String(b.codigoPlan) !== filtroPlan) return false;
      if (!q) return true;
      return (
        (b.descripcion || '').toLowerCase().includes(q) ||
        (b.nombrePlan || '').toLowerCase().includes(q)
      );
    });
  }, [beneficios, filtroPlan, busqueda]);

  const abrirAlta = () => {
    setEditando(null);
    setCodigoPlan(filtroPlan || (planes[0]?.codigo ? String(planes[0].codigo) : ''));
    setDescripcion('');
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (b) => {
    setEditando({ codigoPlan: b.codigoPlan, numero: b.numero });
    setCodigoPlan(String(b.codigoPlan));
    setDescripcion(b.descripcion || '');
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');
    setGuardando(true);
    try {
      if (editando) {
        await actualizarBeneficioApi(editando.codigoPlan, editando.numero, descripcion.trim());
        setExito('Beneficio actualizado correctamente.');
      } else {
        await crearBeneficioApi(Number(codigoPlan), descripcion.trim());
        setExito('Beneficio registrado correctamente.');
      }
      setModalAbierto(false);
      await cargar();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el beneficio.');
    } finally {
      setGuardando(false);
    }
  };

  const handleToggleEstado = async (b) => {
    const accion = b.activo ? 'dar de baja' : 'reactivar';
    if (!window.confirm(`¿Confirmás ${accion} este beneficio de ${b.nombrePlan}?`)) return;
    setError('');
    setExito('');
    try {
      if (b.activo) {
        await darDeBajaBeneficioApi(b.codigoPlan, b.numero);
        setExito('Beneficio dado de baja correctamente.');
      } else {
        await reactivarBeneficioApi(b.codigoPlan, b.numero);
        setExito('Beneficio reactivado correctamente.');
      }
      await cargar();
    } catch (err) {
      setError(err.message || 'No se pudo cambiar el estado del beneficio.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Beneficios"
      subtitulo="Beneficios descriptivos asociados a cada plan de suscripción."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nuevo Beneficio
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
                value={filtroPlan}
                onChange={(e) => setFiltroPlan(e.target.value)}
              >
                <option value="">Todos los planes</option>
                {planes.map((p) => (
                  <option key={p.codigo} value={p.codigo}>
                    {p.nombre}
                  </option>
                ))}
              </select>
            </div>
            <div className="col-md-8">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar beneficio por descripción..."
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
                <th className="ps-3">Plan</th>
                <th>#</th>
                <th>Descripción</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="5" className="text-center py-4 text-muted">
                    Cargando beneficios...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="5" className="text-center py-4 text-muted">
                    No se encontraron beneficios.
                  </td>
                </tr>
              ) : (
                filtrados.map((b) => (
                  <tr key={`${b.codigoPlan}-${b.numero}`}>
                    <td className="ps-3 fw-semibold">{b.nombrePlan || `Plan #${b.codigoPlan}`}</td>
                    <td className="text-secondary">#{b.numero}</td>
                    <td>{b.descripcion}</td>
                    <td>
                      <span className={`badge ${b.activo ? 'text-bg-success' : 'text-bg-danger'}`}>
                        {b.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        <button
                          type="button"
                          className="btn btn-outline-warning btn-sm text-dark"
                          onClick={() => abrirEdicion(b)}
                        >
                          <i className="bi bi-pencil-square" />
                        </button>
                        <button
                          type="button"
                          className={`btn btn-sm ${b.activo ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          onClick={() => handleToggleEstado(b)}
                        >
                          <i className={`bi ${b.activo ? 'bi-ban' : 'bi-arrow-counterclockwise'}`} />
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
        titulo={editando ? `Editar Beneficio #${editando.numero}` : 'Registrar Nuevo Beneficio'}
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Plan *</label>
            <select
              className="form-select"
              value={codigoPlan}
              onChange={(e) => setCodigoPlan(e.target.value)}
              disabled={Boolean(editando)}
              required
            >
              <option value="">Seleccioná un plan...</option>
              {planes.map((p) => (
                <option key={p.codigo} value={p.codigo}>
                  {p.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Descripción *</label>
            <textarea
              className="form-control"
              rows={2}
              value={descripcion}
              onChange={(e) => setDescripcion(e.target.value)}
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
