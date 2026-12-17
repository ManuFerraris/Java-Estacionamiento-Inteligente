import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeCanvas } from 'qrcode.react';
import { obtenerMiPlanApi } from '../api/suscripcionesApi';
import QrPassModal from '../components/QrPassModal';

function formatearFecha(isoStr) {
  if (!isoStr) return '-';
  const dt = new Date(isoStr);
  if (Number.isNaN(dt.getTime())) return isoStr;
  return dt.toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

export default function MiPlanPage() {
  const [miPlan, setMiPlan] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [patenteSeleccionada, setPatenteSeleccionada] = useState('');
  const [modalQrAbierto, setModalQrAbierto] = useState(false);

  const canvasMensualistaRef = useRef(null);

  const cargarPlan = async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerMiPlanApi();
      setMiPlan(data);
      const qrs = data?.qrsMensualistaPorPatente || {};
      const patentes = Object.keys(qrs);
      if (patentes.length > 0) {
        setPatenteSeleccionada(patentes[0]);
      }
    } catch (err) {
      setError(err.message || 'No se pudo obtener la información de tu suscripción.');
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    cargarPlan();
  }, []);

  const qrsMensualista = miPlan?.qrsMensualistaPorPatente || {};
  const patentesMensualista = Object.keys(qrsMensualista);
  const qrMensualistaActual = patenteSeleccionada ? qrsMensualista[patenteSeleccionada] : '';

  const handleDescargarQrMensualista = () => {
    const canvas = canvasMensualistaRef.current?.querySelector('canvas');
    if (!canvas) return;
    const enlace = document.createElement('a');
    enlace.href = canvas.toDataURL('image/png');
    enlace.download = `Pase-QR-Mensualista-${patenteSeleccionada}.png`;
    enlace.click();
  };

  if (cargando) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-primary" role="status" />
        <p className="small text-muted mt-3 mb-0">Cargando tu plan y beneficios...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="container py-4">
        <div className="alert alert-danger rounded-4 d-flex justify-content-between align-items-center">
          <span>{error}</span>
          <button type="button" className="btn btn-sm btn-outline-danger" onClick={cargarPlan}>
            Reintentar
          </button>
        </div>
      </div>
    );
  }

  const politica = miPlan?.politicaReserva;
  const pendientes = Array.isArray(miPlan?.pagosPendientes) ? miPlan.pagosPendientes : [];
  const esMensualistaConBox =
    Boolean(miPlan?.tieneSuscripcionActiva) &&
    Boolean(miPlan?.incluyeBoxMensual) &&
    miPlan?.codigoCocheraFija != null &&
    miPlan?.codigoLugarFijo != null;

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
        <div>
          <h1 className="h3 fw-bold mb-1">
            <i className="bi bi-award-fill text-warning me-2" />
            Mi Plan y Suscripción
          </h1>
          <p className="text-muted small mb-0">
            Consultá el estado de tu abono, los beneficios aplicados a tus reservas y tu Pase QR
            Mensualista.
          </p>
        </div>
        <Link to="/reservas" className="btn btn-primary btn-sm fw-semibold">
          <i className="bi bi-calendar2-check me-1" />
          Ir a Mis Reservas
        </Link>
      </div>

      <div className="row g-4">
        {/* Plan actual */}
        <div className="col-lg-6">
          <div className="card card-modern h-100">
            <div className="card-header bg-white border-bottom py-3 rounded-top-4 d-flex justify-content-between align-items-center">
              <h5 className="mb-0 fw-bold text-dark">
                <i className="bi bi-star-fill text-warning me-2" />
                Suscripción Actual
              </h5>
              {miPlan?.tieneSuscripcionActiva ? (
                <span className="badge bg-success rounded-pill px-3">
                  {miPlan.estado || 'ACTIVA'}
                </span>
              ) : (
                <span className="badge bg-secondary rounded-pill px-3">SIN PLAN ACTIVO</span>
              )}
            </div>

            <div className="card-body p-4">
              {miPlan?.tieneSuscripcionActiva ? (
                <>
                  <h3 className="fw-bold text-primary mb-2">{miPlan.nombrePlan}</h3>
                  <div className="row g-3 small mt-2">
                    <div className="col-6">
                      <div className="text-muted">Inicio del ciclo</div>
                      <div className="fw-semibold">{formatearFecha(miPlan.fechaDesde)}</div>
                    </div>
                    <div className="col-6">
                      <div className="text-muted">Vencimiento actual</div>
                      <div className="fw-semibold">{formatearFecha(miPlan.fechaHasta)}</div>
                    </div>
                  </div>

                  {miPlan.planSiguiente && (
                    <div className="alert alert-info small rounded-3 mt-3 mb-0">
                      <i className="bi bi-arrow-repeat me-2" />
                      Cambio de plan programado para el próximo ciclo:{' '}
                      <strong>{miPlan.planSiguiente}</strong>.
                    </div>
                  )}

                  {esMensualistaConBox && (
                    <div className="mt-3 p-3 rounded-3 bg-light border">
                      <div className="small text-muted fw-bold text-uppercase mb-1">
                        Box Mensual Garantizado
                      </div>
                      <div className="fw-bold text-dark">
                        <i className="bi bi-building text-primary me-1" />
                        {miPlan.nombreCocheraFija} ·{' '}
                        <span className="badge bg-primary">Box #{miPlan.codigoLugarFijo}</span>
                      </div>
                    </div>
                  )}
                </>
              ) : (
                <div className="py-2">
                  <p className="text-muted mb-3">
                    Actualmente operás como <strong>Cliente Eventual</strong> sin suscripción
                    mensual activa. Con una suscripción podés acceder a descuentos tarifarios, mayor
                    ventana de anticipación y reembolso de seña cancelando con +24 hs.
                  </p>
                  <div className="alert alert-light border small mb-0">
                    <i className="bi bi-info-circle text-primary me-2" />
                    Para contratar un plan con box mensual fijo, acercate a la cochera de tu
                    preferencia para que el encargado te asigne tu lugar.
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Política de beneficios */}
        <div className="col-lg-6">
          <div className="card card-modern h-100">
            <div className="card-header bg-white border-bottom py-3 rounded-top-4">
              <h5 className="mb-0 fw-bold text-dark">
                <i className="bi bi-shield-check text-success me-2" />
                Beneficios Aplicados en Reservas
              </h5>
            </div>
            <div className="card-body p-4">
              {politica ? (
                <div className="d-flex flex-column gap-3">
                  <div className="cupo-pill d-flex justify-content-between align-items-center p-3">
                    <span>
                      <i className="bi bi-percent text-primary me-2" />
                      Descuento tarifario
                    </span>
                    <strong className="fs-5 text-primary">{politica.porcentajeDescuento}%</strong>
                  </div>

                  <div className="cupo-pill d-flex justify-content-between align-items-center p-3">
                    <span>
                      <i className="bi bi-calendar-range text-primary me-2" />
                      Ventana máxima de anticipación
                    </span>
                    <strong>
                      {politica.diasAnticipacionMax} día(s) ({politica.horasAnticipacionMax} hs)
                    </strong>
                  </div>

                  <div className="cupo-pill d-flex justify-content-between align-items-center p-3">
                    <span>
                      <i className="bi bi-arrow-counterclockwise text-primary me-2" />
                      Cancelación con +24 hs de anticipación
                    </span>
                    <span
                      className={`badge ${
                        politica.reembolsoCancelacion24h ? 'bg-success' : 'bg-secondary'
                      }`}
                    >
                      {politica.reembolsoCancelacion24h
                        ? 'Seña Reembolsable'
                        : 'Sin Reembolso'}
                    </span>
                  </div>
                </div>
              ) : (
                <p className="text-muted small mb-0">No se encontró información de beneficios.</p>
              )}
            </div>
          </div>
        </div>

        {/* Pagos pendientes de suscripción */}
        {pendientes.length > 0 && (
          <div className="col-12">
            <div className="card card-modern border-start border-warning border-4">
              <div className="card-header bg-white border-bottom py-3 rounded-top-4">
                <h5 className="mb-0 fw-bold text-dark">
                  <i className="bi bi-receipt-cutoff text-warning me-2" />
                  Comprobantes de Suscripción Pendientes ({pendientes.length})
                </h5>
              </div>
              <div className="card-body p-0">
                <div className="table-responsive">
                  <table className="table table-hover align-middle mb-0">
                    <thead className="table-light small text-muted">
                      <tr>
                        <th className="ps-4">Comprobante</th>
                        <th>Fecha de Emisión</th>
                        <th>Monto</th>
                        <th>Estado</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pendientes.map((p) => (
                        <tr key={p.id}>
                          <td className="ps-4 fw-bold">#{p.id}</td>
                          <td>{formatearFecha(p.fechaHoraEmision)}</td>
                          <td className="fw-bold text-danger">${p.monto}</td>
                          <td>
                            <span className="badge bg-warning text-dark">{p.estado}</span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* Pase QR Mensualista firmado */}
        {esMensualistaConBox && (
          <div className="col-12">
            <div className="card card-modern">
              <div className="card-header bg-municipal text-white py-3 rounded-top-4">
                <h5 className="mb-0 fw-bold">
                  <i className="bi bi-qr-code-scan me-2 text-warning" />
                  Pase QR Mensualista Firmado (Ingreso / Egreso Libre)
                </h5>
              </div>
              <div className="card-body p-4">
                {patentesMensualista.length === 0 ? (
                  <div className="alert alert-warning small mb-0">
                    <i className="bi bi-exclamation-circle-fill me-2" />
                    Registrá al menos un vehículo en{' '}
                    <Link to="/vehiculos" className="fw-bold">
                      Mis Vehículos
                    </Link>{' '}
                    para emitir tu Pase QR Mensualista firmado.
                  </div>
                ) : (
                  <div className="row align-items-center g-4">
                    <div className="col-md-5 text-center">
                      <div
                        ref={canvasMensualistaRef}
                        className="p-3 bg-white rounded-4 d-inline-block border shadow-sm"
                      >
                        <QRCodeCanvas
                          value={qrMensualistaActual}
                          size={210}
                          level="M"
                          includeMargin
                          bgColor="#ffffff"
                          fgColor="#0f172a"
                        />
                      </div>
                    </div>
                    <div className="col-md-7">
                      <label
                        htmlFor="selectPatenteMensual"
                        className="form-label small fw-bold text-secondary"
                      >
                        Seleccioná tu vehículo registrado
                      </label>
                      <select
                        id="selectPatenteMensual"
                        className="form-select mb-3"
                        value={patenteSeleccionada}
                        onChange={(e) => setPatenteSeleccionada(e.target.value)}
                      >
                        {patentesMensualista.map((pat) => (
                          <option key={pat} value={pat}>
                            {pat}
                          </option>
                        ))}
                      </select>

                      <p className="small text-muted mb-3">
                        <i className="bi bi-shield-lock-fill text-success me-1" />
                        Este Pase QR está firmado con <strong>HMAC-SHA256</strong> y habilita el
                        acceso automático en el tótem nocturno y en cabina para tu{' '}
                        <strong>Box #{miPlan.codigoLugarFijo}</strong> en{' '}
                        <strong>{miPlan.nombreCocheraFija}</strong>.
                      </p>

                      <div className="d-flex flex-wrap gap-2">
                        <button
                          type="button"
                          className="btn btn-primary fw-semibold"
                          onClick={handleDescargarQrMensualista}
                        >
                          <i className="bi bi-download me-2" />
                          Descargar PNG
                        </button>
                        <button
                          type="button"
                          className="btn btn-outline-secondary fw-semibold"
                          onClick={() => setModalQrAbierto(true)}
                        >
                          <i className="bi bi-arrows-fullscreen me-2" />
                          Ampliar Pase
                        </button>
                      </div>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </div>
        )}
      </div>

      <QrPassModal
        abierto={modalQrAbierto}
        onClose={() => setModalQrAbierto(false)}
        titulo={`Pase QR Mensualista · ${patenteSeleccionada}`}
        subtitulo={`${miPlan?.nombreCocheraFija || ''} · Box #${miPlan?.codigoLugarFijo || '-'}`}
        codigoQr={qrMensualistaActual}
        nombreArchivo={`Pase-QR-Mensualista-${patenteSeleccionada}.png`}
        colorHeader="bg-municipal"
      />
    </div>
  );
}
