import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  anularPagoSuscripcionApi,
  cobrarPagoSuscripcionApi,
  obtenerPagosSuscripcionesOficinaApi,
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

function badgeEstadoPago(estado) {
  switch (estado) {
    case 'APROBADO':
      return 'text-bg-success';
    case 'PENDIENTE':
      return 'text-bg-warning text-dark';
    case 'VENCIDO':
    case 'ANULADO':
    case 'RECHAZADO':
      return 'text-bg-danger';
    default:
      return 'text-bg-secondary';
  }
}

export default function OficinaPagosSuscripcionesPage() {
  const [pagos, setPagos] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  const [busqueda, setBusqueda] = useState('');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Modal cobro presencial
  const [pagoACobrar, setPagoACobrar] = useState(null);
  const [tipoPago, setTipoPago] = useState('EFECTIVO');
  const [procesando, setProcesando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargar = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerPagosSuscripcionesOficinaApi();
      setPagos(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los comprobantes de suscripción.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargar();
  }, [cargar]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return pagos.filter((p) => {
      if (filtroEstado !== 'TODOS' && p.estado !== filtroEstado) return false;
      if (!q) return true;
      return (
        String(p.id).includes(q) ||
        (p.nombreCompletoUsuario || '').toLowerCase().includes(q) ||
        (p.nombrePlan || '').toLowerCase().includes(q)
      );
    });
  }, [pagos, busqueda, filtroEstado]);

  const totales = useMemo(() => {
    let aprobado = 0;
    let pendiente = 0;
    for (const p of pagos) {
      const m = Number(p.monto) || 0;
      if (p.estado === 'APROBADO') aprobado += m;
      if (p.estado === 'PENDIENTE') pendiente += m;
    }
    return { aprobado, pendiente };
  }, [pagos]);

  const abrirCobro = (p) => {
    setPagoACobrar(p);
    setTipoPago('EFECTIVO');
    setErrorModal('');
  };

  const handleConfirmarCobro = async (e) => {
    e.preventDefault();
    if (!pagoACobrar) return;
    setErrorModal('');
    setExito('');
    setProcesando(true);
    try {
      await cobrarPagoSuscripcionApi(pagoACobrar.id, tipoPago);
      setPagoACobrar(null);
      setExito(`Cobro presencial del comprobante #${pagoACobrar.id} registrado exitosamente.`);
      await cargar();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo registrar el cobro.');
    } finally {
      setProcesando(false);
    }
  };

  const handleAnular = async (p) => {
    if (!window.confirm(`¿Confirmás anular el comprobante #${p.id} de ${p.nombreCompletoUsuario}?`)) {
      return;
    }
    setError('');
    setExito('');
    try {
      await anularPagoSuscripcionApi(p.id);
      setExito(`Comprobante #${p.id} anulado correctamente.`);
      await cargar();
    } catch (err) {
      setError(err.message || 'No se pudo anular el comprobante.');
    }
  };

  return (
    <OficinaLayout
      titulo="Caja y Pagos de Suscripciones"
      subtitulo="Comprobantes emitidos, registro de cobro presencial en oficina y anulaciones."
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      {/* Resumen de caja */}
      <div className="row g-3 mb-3">
        <div className="col-sm-6">
          <div className="card border-0 shadow-sm">
            <div className="card-body py-3">
              <div className="small text-muted fw-semibold">Total Cobrado (APROBADO)</div>
              <div className="h5 fw-bold text-success mb-0">{formatearMoneda(totales.aprobado)}</div>
            </div>
          </div>
        </div>
        <div className="col-sm-6">
          <div className="card border-0 shadow-sm">
            <div className="card-body py-3">
              <div className="small text-muted fw-semibold">Saldo Pendiente de Cobro</div>
              <div className="h5 fw-bold text-warning mb-0">{formatearMoneda(totales.pendiente)}</div>
            </div>
          </div>
        </div>
      </div>

      {/* Filtros */}
      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <div className="row g-2">
            <div className="col-md-8">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar por # comprobante, cliente o plan..."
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
                <option value="TODOS">Todos los estados</option>
                <option value="PENDIENTE">PENDIENTE</option>
                <option value="APROBADO">APROBADO</option>
                <option value="VENCIDO">VENCIDO</option>
                <option value="ANULADO">ANULADO</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      {/* Tabla comprobantes */}
      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">#</th>
                <th>Cliente / Plan</th>
                <th>Emisión</th>
                <th>Pago</th>
                <th>Importe</th>
                <th>Medio</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="8" className="text-center py-4 text-muted">
                    Cargando comprobantes...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="8" className="text-center py-4 text-muted">
                    No se encontraron comprobantes.
                  </td>
                </tr>
              ) : (
                filtrados.map((p) => (
                  <tr key={p.id}>
                    <td className="ps-3 fw-bold text-secondary">#{p.id}</td>
                    <td>
                      <div className="fw-semibold">{p.nombreCompletoUsuario}</div>
                      <div className="text-muted">{p.nombrePlan}</div>
                    </td>
                    <td>{formatearFechaHora(p.fechaHoraEmision)}</td>
                    <td>{formatearFechaHora(p.fechaHoraPago)}</td>
                    <td className="fw-bold">{formatearMoneda(p.monto)}</td>
                    <td>{p.tipoPago || '-'}</td>
                    <td>
                      <span className={`badge ${badgeEstadoPago(p.estado)}`}>{p.estado}</span>
                    </td>
                    <td className="text-end pe-3">
                      {p.estado === 'PENDIENTE' ? (
                        <div className="d-inline-flex gap-1">
                          <button
                            type="button"
                            className="btn btn-success btn-sm fw-semibold"
                            onClick={() => abrirCobro(p)}
                          >
                            <i className="bi bi-cash-coin me-1" />
                            Cobrar
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-sm"
                            title="Anular comprobante"
                            onClick={() => handleAnular(p)}
                          >
                            <i className="bi bi-x-circle" />
                          </button>
                        </div>
                      ) : (
                        <span className="text-muted">-</span>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Modal Cobro Presencial */}
      <FormModal
        abierto={Boolean(pagoACobrar)}
        titulo={`Registrar Cobro Presencial · Comprobante #${pagoACobrar?.id || ''}`}
        onCerrar={() => setPagoACobrar(null)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        {pagoACobrar && (
          <form onSubmit={handleConfirmarCobro}>
            <div className="bg-light rounded p-3 mb-3 small">
              <div>
                <strong>Cliente:</strong> {pagoACobrar.nombreCompletoUsuario}
              </div>
              <div>
                <strong>Plan:</strong> {pagoACobrar.nombrePlan}
              </div>
              <div>
                <strong>Importe a cobrar:</strong>{' '}
                <span className="text-success fw-bold">{formatearMoneda(pagoACobrar.monto)}</span>
              </div>
            </div>
            <div className="mb-3">
              <label className="form-label small fw-bold">Medio de pago *</label>
              <select
                className="form-select"
                value={tipoPago}
                onChange={(e) => setTipoPago(e.target.value)}
                required
              >
                <option value="EFECTIVO">Efectivo</option>
                <option value="TRANSFERENCIA">Transferencia</option>
                <option value="DEBITO">Tarjeta de Débito</option>
                <option value="CREDITO">Tarjeta de Crédito</option>
              </select>
            </div>
            <div className="d-flex justify-content-end gap-2">
              <button
                type="button"
                className="btn btn-light"
                onClick={() => setPagoACobrar(null)}
              >
                Cancelar
              </button>
              <button type="submit" className="btn btn-success fw-semibold" disabled={procesando}>
                {procesando ? 'Registrando...' : 'Confirmar Cobro'}
              </button>
            </div>
          </form>
        )}
      </FormModal>
    </OficinaLayout>
  );
}
