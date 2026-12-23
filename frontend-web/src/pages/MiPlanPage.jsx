import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeCanvas } from 'qrcode.react';
import {
  cambiarPlanApi,
  cancelarDowngradeApi,
  obtenerMiPlanApi,
  obtenerPlanesDisponiblesApi,
  pagarSuscripcionPendienteApi,
} from '../api/suscripcionesApi';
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

function formatearPrecio(valor) {
  if (valor == null) return 'Consultar';
  const num = Number(valor);
  if (Number.isNaN(num)) return `$${valor}`;
  return `$${num.toLocaleString('es-AR', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export default function MiPlanPage() {
  const [miPlan, setMiPlan] = useState(null);
  const [planes, setPlanes] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [alerta, setAlerta] = useState(null);

  const [pagandoId, setPagandoId] = useState(null);
  const [cambiandoPlanCodigo, setCambiandoPlanCodigo] = useState(null);
  const [cancelandoDowngrade, setCancelandoDowngrade] = useState(false);

  const [patenteSeleccionada, setPatenteSeleccionada] = useState('');
  const [modalQrAbierto, setModalQrAbierto] = useState(false);

  const canvasMensualistaRef = useRef(null);

  const cargarTodo = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const [planData, planesData] = await Promise.all([
        obtenerMiPlanApi(),
        obtenerPlanesDisponiblesApi(),
      ]);
      setMiPlan(planData);
      setPlanes(Array.isArray(planesData) ? planesData : []);

      const qrs = planData?.qrsMensualistaPorPatente || {};
      const patentes = Object.keys(qrs);
      if (patentes.length > 0) {
        setPatenteSeleccionada((prev) => (prev && patentes.includes(prev) ? prev : patentes[0]));
      }
    } catch (err) {
      setError(err.message || 'No se pudo obtener la información de tu suscripción.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarTodo();
  }, [cargarTodo]);

  const precioPlanActual = useMemo(() => {
    if (!miPlan?.tieneSuscripcionActiva || miPlan.codigoPlan == null) return null;
    const planActual = planes.find((p) => Number(p.codigo) === Number(miPlan.codigoPlan));
    return planActual?.precioVigente != null ? Number(planActual.precioVigente) : null;
  }, [miPlan, planes]);

  const handlePagarPendiente = async (idPagoSuscripcion) => {
    setAlerta(null);
    setPagandoId(idPagoSuscripcion);
    try {
      const res = await pagarSuscripcionPendienteApi(idPagoSuscripcion);
      if (typeof res?.urlCheckout === 'string' && res.urlCheckout.startsWith('https://')) {
        setAlerta({
          tipo: 'info',
          texto: 'Redirigiendo a Mercado Pago para abonar tu comprobante de suscripción...',
        });
        window.location.assign(res.urlCheckout);
      } else {
        throw new Error('No se recibió un enlace seguro de Mercado Pago.');
      }
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo iniciar el pago de la suscripción.',
      });
      setPagandoId(null);
    }
  };

  const handleSeleccionarPlan = async (plan, accionEtiqueta, detalleConfirmacion) => {
    const confirmado = window.confirm(
      `¿Confirmás "${accionEtiqueta}" al plan ${plan.nombre} (${formatearPrecio(plan.precioVigente)}/mes)?\n\n${detalleConfirmacion}`
    );
    if (!confirmado) return;

    setAlerta(null);
    setCambiandoPlanCodigo(plan.codigo);
    try {
      const res = await cambiarPlanApi(plan.codigo);
      const mensajeResultado = res?.resultado?.mensaje || 'Operación procesada correctamente.';

      if (typeof res?.urlCheckout === 'string' && res.urlCheckout.startsWith('https://')) {
        setAlerta({
          tipo: 'info',
          texto: `${mensajeResultado} Redirigiendo a Mercado Pago...`,
        });
        window.location.assign(res.urlCheckout);
        return;
      }

      setAlerta({
        tipo: 'success',
        texto: mensajeResultado,
      });
      await cargarTodo();
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo procesar el cambio de plan.',
      });
    } finally {
      setCambiandoPlanCodigo(null);
    }
  };

  const handleCancelarDowngrade = async () => {
    const confirmado = window.confirm(
      `¿Seguro que querés cancelar el cambio programado al plan ${miPlan?.planSiguiente}? Mantendrás tu plan actual en el próximo ciclo.`
    );
    if (!confirmado) return;

    setAlerta(null);
    setCancelandoDowngrade(true);
    try {
      const res = await cancelarDowngradeApi();
      setAlerta({
        tipo: 'success',
        texto: res?.mensaje || 'Cambio programado cancelado correctamente.',
      });
      await cargarTodo();
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo cancelar el cambio programado.',
      });
    } finally {
      setCancelandoDowngrade(false);
    }
  };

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
        <p className="small text-muted mt-3 mb-0">Cargando tu plan y catálogo de beneficios...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="container py-4">
        <div className="alert alert-danger rounded-4 d-flex justify-content-between align-items-center">
          <span>{error}</span>
          <button type="button" className="btn btn-sm btn-outline-danger" onClick={cargarTodo}>
            Reintentar
          </button>
        </div>
      </div>
    );
  }

  const politica = miPlan?.politicaReserva;
  const pendientes = Array.isArray(miPlan?.pagosPendientes) ? miPlan.pagosPendientes : [];
  const tienePendientes = pendientes.length > 0;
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
            Consultá tu plan vigente, aboná cuotas pendientes o contratá y mejorá tu suscripción.
          </p>
        </div>
        <Link to="/reservas" className="btn btn-primary btn-sm fw-semibold">
          <i className="bi bi-calendar2-check me-1" />
          Ir a Mis Reservas
        </Link>
      </div>

      {alerta && (
        <div
          className={`alert alert-${alerta.tipo} alert-dismissible fade show rounded-4 shadow-sm mb-4`}
          role="alert"
        >
          <i
            className={`bi ${
              alerta.tipo === 'danger'
                ? 'bi-exclamation-triangle-fill'
                : 'bi-check-circle-fill'
            } me-2`}
          />
          {alerta.texto}
          <button
            type="button"
            className="btn-close"
            aria-label="Cerrar"
            onClick={() => setAlerta(null)}
          />
        </div>
      )}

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
                    <div className="alert alert-info small rounded-3 mt-3 mb-0 d-flex flex-wrap justify-content-between align-items-center gap-2">
                      <div>
                        <i className="bi bi-arrow-repeat me-2" />
                        Cambio programado para el próximo ciclo:{' '}
                        <strong>{miPlan.planSiguiente}</strong>.
                      </div>
                      <button
                        type="button"
                        className="btn btn-outline-primary btn-sm fw-semibold"
                        disabled={cancelandoDowngrade}
                        onClick={handleCancelarDowngrade}
                      >
                        {cancelandoDowngrade ? 'Cancelando...' : 'Cancelar cambio'}
                      </button>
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
                    mensual activa. Elegí un plan debajo para acceder a descuentos, mayor
                    anticipación y reembolso de seña cancelando con +24 hs.
                  </p>
                  <div className="alert alert-light border small mb-0">
                    <i className="bi bi-info-circle text-primary me-2" />
                    Los planes con box mensual fijo se habilitan de forma presencial en la cochera
                    junto al encargado.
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

        {/* Pagos pendientes de suscripción con botón Pagar ahora */}
        {tienePendientes && (
          <div className="col-12">
            <div className="card card-modern border-start border-warning border-4">
              <div className="card-header bg-white border-bottom py-3 rounded-top-4 d-flex justify-content-between align-items-center">
                <h5 className="mb-0 fw-bold text-dark">
                  <i className="bi bi-receipt-cutoff text-warning me-2" />
                  Comprobantes de Suscripción Pendientes
                </h5>
                <span className="badge bg-warning text-dark rounded-pill px-3">
                  {pendientes.length}
                </span>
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
                        <th className="text-end pe-4">Acción</th>
                      </tr>
                    </thead>
                    <tbody>
                      {pendientes.map((p) => (
                        <tr key={p.id}>
                          <td className="ps-4 fw-bold">#{p.id}</td>
                          <td>{formatearFecha(p.fechaHoraEmision)}</td>
                          <td className="fw-bold text-danger">{formatearPrecio(p.monto)}</td>
                          <td>
                            <span className="badge bg-warning text-dark">{p.estado}</span>
                          </td>
                          <td className="text-end pe-4">
                            <button
                              type="button"
                              className="btn btn-warning btn-sm fw-bold text-dark px-3"
                              disabled={pagandoId === p.id}
                              onClick={() => handlePagarPendiente(p.id)}
                            >
                              {pagandoId === p.id ? (
                                <>
                                  <span
                                    className="spinner-border spinner-border-sm me-2"
                                    role="status"
                                  />
                                  Redirigiendo...
                                </>
                              ) : (
                                <>
                                  <i className="bi bi-credit-card-2-front me-1" />
                                  Pagar ahora
                                </>
                              )}
                            </button>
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

        {/* Catálogo de Planes Disponibles */}
        <div className="col-12">
          <div className="card card-modern">
            <div className="card-header bg-white border-bottom py-3 rounded-top-4 d-flex flex-wrap justify-content-between align-items-center gap-2">
              <h5 className="mb-0 fw-bold text-dark">
                <i className="bi bi-tags-fill text-primary me-2" />
                Planes Disponibles
              </h5>
              {tienePendientes && (
                <span className="small text-warning fw-semibold">
                  <i className="bi bi-exclamation-circle me-1" />
                  Aboná tus comprobantes pendientes antes de cambiar de plan.
                </span>
              )}
            </div>
            <div className="card-body p-4">
              {planes.length === 0 ? (
                <p className="text-muted small mb-0">
                  No hay planes disponibles configurados en este momento.
                </p>
              ) : (
                <div className="row g-4">
                  {planes.map((plan) => {
                    const esPlanActual =
                      Boolean(miPlan?.tieneSuscripcionActiva) &&
                      Number(miPlan.codigoPlan) === Number(plan.codigo);
                    const precioPlan =
                      plan.precioVigente != null ? Number(plan.precioVigente) : null;

                    let etiquetaBoton = 'Contratar';
                    let claseBoton = 'btn-primary';
                    let detalleConfirm =
                      'Se activará el ciclo mensual y se generará el enlace de pago en Mercado Pago.';

                    if (miPlan?.tieneSuscripcionActiva && !esPlanActual) {
                      if (precioPlanActual != null && precioPlan != null) {
                        if (precioPlan > precioPlanActual) {
                          etiquetaBoton = 'Mejorar plan';
                          claseBoton = 'btn-success';
                          detalleConfirm =
                            'El upgrade se aplica de inmediato con cobro prorrateado por los días restantes del ciclo actual vía Mercado Pago.';
                        } else if (precioPlan < precioPlanActual) {
                          etiquetaBoton = 'Cambiar al próximo ciclo';
                          claseBoton = 'btn-outline-primary';
                          detalleConfirm =
                            'Mantendrás tus beneficios actuales hasta el vencimiento del ciclo y el nuevo plan se activará automáticamente en la próxima renovación (sin cargos ahora).';
                        } else {
                          etiquetaBoton = 'Cambiar plan';
                          claseBoton = 'btn-outline-primary';
                          detalleConfirm =
                            'El cambio lateral de igual tarifa se aplica de inmediato conservando tu vencimiento actual sin cargo adicional.';
                        }
                      }
                    }

                    const procesandoEste = cambiandoPlanCodigo === plan.codigo;

                    return (
                      <div className="col-md-6 col-lg-4" key={plan.codigo}>
                        <div
                          className={`card h-100 rounded-4 ${
                            esPlanActual ? 'border-primary border-2 shadow-sm' : 'border'
                          }`}
                        >
                          <div className="card-body p-4 d-flex flex-column">
                            <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
                              <h5 className="fw-bold text-dark mb-0">{plan.nombre}</h5>
                              {esPlanActual && (
                                <span className="badge bg-primary rounded-pill">Plan Actual</span>
                              )}
                              {!esPlanActual && plan.incluyeBoxMensual && (
                                <span className="badge bg-dark rounded-pill">Mensualista</span>
                              )}
                            </div>

                            <div className="mb-3">
                              <span className="fs-4 fw-bold text-primary">
                                {formatearPrecio(plan.precioVigente)}
                              </span>
                              {plan.precioVigente != null && (
                                <span className="text-muted small"> / mes</span>
                              )}
                            </div>

                            {plan.detalle && (
                              <p className="small text-secondary mb-3">{plan.detalle}</p>
                            )}

                            <div className="d-flex flex-wrap gap-1 mb-4">
                              <span className="badge bg-primary bg-opacity-10 text-primary">
                                {plan.porcentajeDescuento}% desc.
                              </span>
                              <span className="badge bg-info bg-opacity-10 text-dark">
                                {plan.diasAnticipacionMax} días ant.
                              </span>
                              <span
                                className={`badge ${
                                  plan.reembolsoCancelacion24h
                                    ? 'bg-success bg-opacity-10 text-success'
                                    : 'bg-light text-secondary border'
                                }`}
                              >
                                {plan.reembolsoCancelacion24h ? 'Reemb. +24h' : 'Sin reemb.'}
                              </span>
                            </div>

                            <div className="mt-auto">
                              {plan.incluyeBoxMensual ? (
                                <div className="alert alert-light border small text-muted mb-0 py-2">
                                  <i className="bi bi-building-check me-1 text-primary" />
                                  Alta presencial: acercate a la cochera para asignar tu box fijo.
                                </div>
                              ) : esPlanActual ? (
                                <button
                                  type="button"
                                  className="btn btn-outline-primary w-100 fw-semibold"
                                  disabled
                                >
                                  <i className="bi bi-check-circle me-1" />
                                  Tu plan vigente
                                </button>
                              ) : !plan.disponibleAutogestion ? (
                                <button
                                  type="button"
                                  className="btn btn-outline-secondary w-100"
                                  disabled
                                >
                                  Sin precio configurado
                                </button>
                              ) : (
                                <button
                                  type="button"
                                  className={`btn ${claseBoton} w-100 fw-bold`}
                                  disabled={
                                    tienePendientes ||
                                    cambiandoPlanCodigo != null ||
                                    pagandoId != null
                                  }
                                  onClick={() =>
                                    handleSeleccionarPlan(plan, etiquetaBoton, detalleConfirm)
                                  }
                                >
                                  {procesandoEste ? (
                                    <>
                                      <span
                                        className="spinner-border spinner-border-sm me-2"
                                        role="status"
                                      />
                                      Procesando...
                                    </>
                                  ) : (
                                    etiquetaBoton
                                  )}
                                </button>
                              )}
                            </div>
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        </div>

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
