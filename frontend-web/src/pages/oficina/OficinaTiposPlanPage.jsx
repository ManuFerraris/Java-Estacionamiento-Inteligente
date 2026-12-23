import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  actualizarTipoPlanApi,
  crearTipoPlanApi,
  darDeBajaTipoPlanApi,
  obtenerTiposPlanOficinaApi,
  reactivarTipoPlanApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';

const FORM_INICIAL = {
  nombre: '',
  detalle: '',
  porcentajeDescuento: '0',
  diasAnticipacionMax: '7',
  reembolsoCancelacion24h: false,
  incluyeBoxMensual: false,
};

export default function OficinaTiposPlanPage() {
  const [planes, setPlanes] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [busqueda, setBusqueda] = useState('');
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoCodigo, setEditandoCodigo] = useState(null);
  const [form, setForm] = useState(FORM_INICIAL);
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargar = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerTiposPlanOficinaApi();
      setPlanes(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los tipos de plan.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return planes;
    return planes.filter(
      (p) =>
        (p.nombre || '').toLowerCase().includes(q) ||
        (p.detalle || '').toLowerCase().includes(q)
    );
  }, [planes, busqueda]);

  const abrirAlta = () => {
    setEditandoCodigo(null);
    setForm(FORM_INICIAL);
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (p) => {
    setEditandoCodigo(p.codigo);
    setForm({
      nombre: p.nombre || '',
      detalle: p.detalle || '',
      porcentajeDescuento: String(p.porcentajeDescuento ?? 0),
      diasAnticipacionMax: String(p.diasAnticipacionMax ?? 7),
      reembolsoCancelacion24h: Boolean(p.reembolsoCancelacion24h),
      incluyeBoxMensual: Boolean(p.incluyeBoxMensual),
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
        nombre: form.nombre.trim(),
        detalle: form.detalle.trim(),
        porcentajeDescuento: Number(form.porcentajeDescuento),
        diasAnticipacionMax: Number(form.diasAnticipacionMax),
        reembolsoCancelacion24h: Boolean(form.reembolsoCancelacion24h),
        incluyeBoxMensual: Boolean(form.incluyeBoxMensual),
      };
      if (editandoCodigo) {
        await actualizarTipoPlanApi(editandoCodigo, payload);
        setExito('Plan actualizado correctamente.');
      } else {
        await crearTipoPlanApi(payload);
        setExito('Plan registrado correctamente.');
      }
      setModalAbierto(false);
      await cargar();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el plan.');
    } finally {
      setGuardando(false);
    }
  };

  const handleToggleEstado = async (p) => {
    const accion = p.activo ? 'dar de baja' : 'reactivar';
    if (!window.confirm(`¿Confirmás ${accion} el plan "${p.nombre}"?`)) return;
    setError('');
    setExito('');
    try {
      if (p.activo) {
        await darDeBajaTipoPlanApi(p.codigo);
        setExito('Plan dado de baja correctamente.');
      } else {
        await reactivarTipoPlanApi(p.codigo);
        setExito('Plan reactivado correctamente.');
      }
      await cargar();
    } catch (err) {
      setError(err.message || 'No se pudo cambiar el estado del plan.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Planes"
      subtitulo="Configurá descuentos, ventana de anticipación, reembolso +24h y modalidad mensualista."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nuevo Plan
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
            placeholder="Buscar plan por nombre o detalle..."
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
                <th className="ps-3">Código</th>
                <th>Nombre y Detalle</th>
                <th>Descuento</th>
                <th>Anticipación</th>
                <th>Reglas</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="7" className="text-center py-4 text-muted">
                    Cargando planes...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="7" className="text-center py-4 text-muted">
                    No hay planes registrados.
                  </td>
                </tr>
              ) : (
                filtrados.map((p) => (
                  <tr key={p.codigo}>
                    <td className="ps-3 fw-bold text-secondary">#{p.codigo}</td>
                    <td>
                      <div className="fw-semibold">{p.nombre}</div>
                      <div className="text-muted">{p.detalle}</div>
                    </td>
                    <td className="fw-bold">{p.porcentajeDescuento}%</td>
                    <td>{p.diasAnticipacionMax} días</td>
                    <td>
                      <div className="d-flex flex-wrap gap-1">
                        {p.reembolsoCancelacion24h && (
                          <span className="badge text-bg-info">Reemb. +24h</span>
                        )}
                        {p.incluyeBoxMensual && (
                          <span className="badge text-bg-dark">Box Mensual</span>
                        )}
                      </div>
                    </td>
                    <td>
                      <span className={`badge ${p.activo ? 'text-bg-success' : 'text-bg-danger'}`}>
                        {p.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        <button
                          type="button"
                          className="btn btn-outline-warning btn-sm text-dark"
                          onClick={() => abrirEdicion(p)}
                        >
                          <i className="bi bi-pencil-square" />
                        </button>
                        <button
                          type="button"
                          className={`btn btn-sm ${p.activo ? 'btn-outline-danger' : 'btn-outline-success'}`}
                          onClick={() => handleToggleEstado(p)}
                        >
                          <i className={`bi ${p.activo ? 'bi-ban' : 'bi-arrow-counterclockwise'}`} />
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
        titulo={editandoCodigo ? `Editar Plan #${editandoCodigo}` : 'Registrar Nuevo Plan'}
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Nombre *</label>
            <input
              type="text"
              className="form-control"
              value={form.nombre}
              onChange={(e) => setForm({ ...form, nombre: e.target.value })}
              required
            />
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Detalle *</label>
            <textarea
              className="form-control"
              rows={2}
              value={form.detalle}
              onChange={(e) => setForm({ ...form, detalle: e.target.value })}
              required
            />
          </div>
          <div className="row g-2 mb-3">
            <div className="col-6">
              <label className="form-label small fw-bold">Descuento (%) *</label>
              <input
                type="number"
                min="0"
                max="100"
                className="form-control"
                value={form.porcentajeDescuento}
                onChange={(e) => setForm({ ...form, porcentajeDescuento: e.target.value })}
                required
              />
            </div>
            <div className="col-6">
              <label className="form-label small fw-bold">Anticipación máx. (días) *</label>
              <input
                type="number"
                min="1"
                max="365"
                className="form-control"
                value={form.diasAnticipacionMax}
                onChange={(e) => setForm({ ...form, diasAnticipacionMax: e.target.value })}
                required
              />
            </div>
          </div>
          <div className="form-check mb-2">
            <input
              id="chkReembolso"
              type="checkbox"
              className="form-check-input"
              checked={form.reembolsoCancelacion24h}
              onChange={(e) => setForm({ ...form, reembolsoCancelacion24h: e.target.checked })}
            />
            <label htmlFor="chkReembolso" className="form-check-label small">
              Reembolso de seña al cancelar con +24 hs de anticipación
            </label>
          </div>
          <div className="form-check mb-3">
            <input
              id="chkMensual"
              type="checkbox"
              className="form-check-input"
              checked={form.incluyeBoxMensual}
              onChange={(e) => setForm({ ...form, incluyeBoxMensual: e.target.checked })}
            />
            <label htmlFor="chkMensual" className="form-check-label small">
              Incluye box físico garantizado (Plan Mensualista — alta presencial)
            </label>
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : 'Guardar Plan'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
