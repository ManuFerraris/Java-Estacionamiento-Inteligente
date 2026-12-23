import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeCanvas } from 'qrcode.react';
import {
  asignarMensualistaEncargadoApi,
  cobrarReservaManualApi,
  configurarCuposEncargadoApi,
  consultarEstadoPagoEncargadoApi,
  generarQrMpExcedenteApi,
  liberarBarreraPorMpApi,
  obtenerPanelEncargadoApi,
  procesarSalidaReservaApi,
  registrarIngresoReservaApi,
} from '../../api/encargadoApi';
import FormModal from '../../components/FormModal';

function formatearHora(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function formatearMoneda(val) {
  const num = Number(val);
  if (Number.isNaN(num)) return `$${val}`;
  return `$${num.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function estiloBox(estadoOperativo) {
  switch (estadoOperativo) {
    case 'LIBRE':
      return { card: 'border-success bg-success-subtle', badge: 'text-bg-success', texto: 'Libre' };
    case 'RESERVADO':
      return { card: 'border-warning bg-warning-subtle', badge: 'text-bg-warning text-dark', texto: 'Reservado' };
    case 'OCUPADO':
      return { card: 'border-danger bg-danger-subtle', badge: 'text-bg-danger', texto: 'Ocupado' };
    case 'SALIDA_PARCIAL':
      return { card: 'border-info bg-info-subtle', badge: 'text-bg-info text-dark', texto: 'Salida Parcial' };
    case 'MENSUALISTA':
      return { card: 'border-dark bg-secondary-subtle', badge: 'text-bg-dark', texto: 'Mensualista' };
    default:
      return { card: 'border-secondary bg-light opacity-75', badge: 'text-bg-secondary', texto: 'Inactivo' };
  }
}

export default function EncargadoPanelPage() {
  const [panel, setPanel] = useState(null);
  const [cocheraSelId, setCocheraSelId] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');
  const [procesandoKey, setProcesandoKey] = useState('');

  // Escaneo rápido en cabina
  const [codigoQrManual, setCodigoQrManual] = useState('');

  // Modal de Excedente (> 10 min de cortesía)
  const [excedenteModal, setExcedenteModal] = useState(null);
  // { reservaPayload, patente, montoDeuda, mensaje, tipoPagoManual, qrData: { idPago, urlCheckout, monto } | null, pollingActivo }
  const [procesandoExcedente, setProcesandoExcedente] = useState(false);
  const [errorExcedente, setErrorExcedente] = useState('');
  const pollingRef = useRef(null);

  // Modal Cupos / Mensualistas
  const [modalCuposAbierto, setModalCuposAbierto] = useState(false);
  const [cuposForm, setCuposForm] = useState({});
  const [cupoMensForm, setCupoMensForm] = useState(0);
  const [modalMensAbierto, setModalMensAbierto] = useState(false);
  const [mensForm, setMensForm] = useState({ numeroUsuario: '', codigoPlan: '', codigoLugar: '' });

  const detenerPolling = useCallback(() => {
    if (pollingRef.current) {
      clearInterval(pollingRef.current);
      pollingRef.current = null;
    }
  }, []);

  useEffect(() => () => detenerPolling(), [detenerPolling]);

  const cargarPanel = useCallback(async (idCochera) => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerPanelEncargadoApi(idCochera);
      setPanel(data);
      if (data?.cocheraActual?.codigo) {
        setCocheraSelId(data.cocheraActual.codigo);
      }
    } catch (err) {
      setError(err.message || 'No se pudo cargar el panel operativo de la cochera.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarPanel(undefined);
  }, [cargarPanel]);

  const codigoCocheraActual = panel?.cocheraActual?.codigo ?? cocheraSelId;

  const conteosBoxes = useMemo(() => {
    const boxes = panel?.boxes || [];
    const c = { LIBRE: 0, RESERVADO: 0, OCUPADO: 0, MENSUALISTA: 0, INACTIVO: 0 };
    for (const b of boxes) {
      if (b.estadoOperativo === 'SALIDA_PARCIAL') c.OCUPADO += 1;
      else if (c[b.estadoOperativo] != null) c[b.estadoOperativo] += 1;
    }
    return c;
  }, [panel]);

  const construirPayloadReserva = (r) => ({
    codigoCochera: codigoCocheraActual,
    patente: r.patente,
    numeroUsuario: r.numeroUsuario,
    numeroTipoEstadia: r.numeroTipoEstadia,
    fechaDesde: r.fechaDesde,
  });

  const handleIngresoReserva = async (r) => {
    const key = `in-${r.patente}-${r.fechaDesde}`;
    setProcesandoKey(key);
    setError('');
    setExito('');
    try {
      const res = await registrarIngresoReservaApi(construirPayloadReserva(r));
      setExito(res?.mensaje || `Ingreso registrado para ${r.patente}.`);
      await cargarPanel(codigoCocheraActual);
    } catch (err) {
      setError(err.message || 'No se pudo registrar el ingreso.');
    } finally {
      setProcesandoKey('');
    }
  };

  const handleSalidaReserva = async (r, esDefinitiva) => {
    const key = `out-${esDefinitiva ? 'def' : 'par'}-${r.patente}-${r.fechaDesde}`;
    setProcesandoKey(key);
    setError('');
    setExito('');
    const payload = { ...construirPayloadReserva(r), esDefinitiva };
    try {
      const res = await procesarSalidaReservaApi(payload);
      if (res?.barreraAbierta) {
        setExito(res.mensaje || 'Salida registrada y barrera liberada.');
        await cargarPanel(codigoCocheraActual);
      } else {
        detenerPolling();
        setErrorExcedente('');
        setExcedenteModal({
          reservaPayload: construirPayloadReserva(r),
          patente: r.patente,
          montoDeuda: res?.montoDeuda ?? 0,
          mensaje: res?.mensaje || 'Se detectó un excedente superior al período de cortesía.',
          tipoPagoManual: 'EFECTIVO',
          qrData: null,
          pollingActivo: false,
        });
      }
    } catch (err) {
      setError(err.message || 'No se pudo procesar la salida.');
    } finally {
      setProcesandoKey('');
    }
  };

  const handleAccesoQrCabina = async (operacion) => {
    const qr = codigoQrManual.trim();
    if (!qr || !codigoCocheraActual) return;
    setError('');
    setExito('');
    setProcesandoKey(`qr-${operacion}`);
    try {
      if (operacion === 'INGRESO') {
        const res = await registrarIngresoReservaApi({
          codigoCochera: codigoCocheraActual,
          codigoQR: qr,
        });
        setExito(res?.mensaje || 'Ingreso autorizado.');
        setCodigoQrManual('');
        await cargarPanel(codigoCocheraActual);
      } else {
        const res = await procesarSalidaReservaApi({
          codigoCochera: codigoCocheraActual,
          codigoQR: qr,
          esDefinitiva: true,
        });
        if (res?.barreraAbierta === false) {
          detenerPolling();
          setErrorExcedente('');
          setExcedenteModal({
            reservaPayload: { codigoCochera: codigoCocheraActual, codigoQR: qr },
            patente: qr.split('|')[0] || qr,
            montoDeuda: res.montoDeuda ?? 0,
            mensaje: res.mensaje || 'Excedente detectado.',
            tipoPagoManual: 'EFECTIVO',
            qrData: null,
            pollingActivo: false,
          });
        } else {
          setExito(res?.mensaje || 'Salida autorizada.');
          setCodigoQrManual('');
          await cargarPanel(codigoCocheraActual);
        }
      }
    } catch (err) {
      setError(err.message || 'No se pudo validar el pase.');
    } finally {
      setProcesandoKey('');
    }
  };

  const handleCobroManual = async (tipoPago) => {
    if (!excedenteModal) return;
    setProcesandoExcedente(true);
    setErrorExcedente('');
    try {
      detenerPolling();
      const res = await cobrarReservaManualApi({
        ...excedenteModal.reservaPayload,
        tipoPago,
      });
      setExcedenteModal(null);
      setCodigoQrManual('');
      setExito(res?.mensaje || `Cobro (${tipoPago}) registrado y barrera liberada.`);
      await cargarPanel(codigoCocheraActual);
    } catch (err) {
      setErrorExcedente(err.message || 'No se pudo registrar el cobro manual.');
    } finally {
      setProcesandoExcedente(false);
    }
  };

  const handleGenerarQrMp = async () => {
    if (!excedenteModal) return;
    setProcesandoExcedente(true);
    setErrorExcedente('');
    try {
      const qrData = await generarQrMpExcedenteApi(excedenteModal.reservaPayload);
      if (!qrData?.urlCheckout || !qrData.urlCheckout.startsWith('https://')) {
        throw new Error('No se recibió un enlace seguro de Mercado Pago.');
      }
      setExcedenteModal((prev) => (prev ? { ...prev, qrData, pollingActivo: true } : null));

      detenerPolling();
      const payloadCaptura = excedenteModal.reservaPayload;
      pollingRef.current = setInterval(async () => {
        try {
          const estadoRes = await consultarEstadoPagoEncargadoApi(qrData.idPago);
          if (estadoRes?.estado === 'APROBADO' || estadoRes?.estado === 'PAGADO') {
            detenerPolling();
            const libRes = await liberarBarreraPorMpApi(payloadCaptura);
            setExcedenteModal(null);
            setCodigoQrManual('');
            setExito(
              libRes?.mensaje || '¡Pago Mercado Pago acreditado! Barrera liberada automáticamente.'
            );
            await cargarPanel(codigoCocheraActual);
          }
        } catch {
          // Reintentamos en el siguiente tick de 3 segundos
        }
      }, 3000);
    } catch (err) {
      setErrorExcedente(err.message || 'No se pudo generar el QR de Mercado Pago.');
    } finally {
      setProcesandoExcedente(false);
    }
  };

  const cerrarModalExcedente = () => {
    detenerPolling();
    setExcedenteModal(null);
    setErrorExcedente('');
  };

  const abrirModalCupos = () => {
    const mapa = {};
    for (const c of panel?.cuposCochera || []) {
      mapa[c.numeroTipoEstadia] = c.cupo;
    }
    setCuposForm(mapa);
    setCupoMensForm(panel?.cocheraActual?.cupoMensualistas ?? 0);
    setModalCuposAbierto(true);
  };

  const handleGuardarCupos = async (e) => {
    e.preventDefault();
    setError('');
    setExito('');
    try {
      await configurarCuposEncargadoApi({
        codigoCochera: codigoCocheraActual,
        cuposPorTipoEstadia: cuposForm,
        cupoMensualistas: Number(cupoMensForm),
      });
      setModalCuposAbierto(false);
      setExito('Cupos de la cochera actualizados correctamente.');
      await cargarPanel(codigoCocheraActual);
    } catch (err) {
      setError(err.message || 'No se pudieron actualizar los cupos.');
    }
  };

  const handleAsignarMensualista = async (e) => {
    e.preventDefault();
    setError('');
    setExito('');
    try {
      const res = await asignarMensualistaEncargadoApi({
        codigoCochera: codigoCocheraActual,
        numeroUsuario: Number(mensForm.numeroUsuario),
        codigoPlan: Number(mensForm.codigoPlan),
        codigoLugar: Number(mensForm.codigoLugar),
      });
      setModalMensAbierto(false);
      setMensForm({ numeroUsuario: '', codigoPlan: '', codigoLugar: '' });
      setExito(res?.mensaje || 'Mensualista asignado al box fijo correctamente.');
      await cargarPanel(codigoCocheraActual);
    } catch (err) {
      setError(err.message || 'No se pudo asignar el mensualista.');
    }
  };

  if (cargando && !panel) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-primary" role="status" />
        <p className="text-muted small mt-3">Cargando puesto operativo...</p>
      </div>
    );
  }

  if (panel?.sinAsignacion) {
    return (
      <div className="container py-5">
        <div className="alert alert-warning shadow-sm">
          <h2 className="h5 fw-bold mb-1">Sin cochera asignada</h2>
          <p className="mb-0 small">
            Tu cuenta de Encargado todavía no tiene una cochera activa asignada. Solicitá la asignación en la oficina municipal.
          </p>
        </div>
      </div>
    );
  }

  const cocherasAutorizadas = panel?.cocherasAutorizadas || [];
  const boxes = panel?.boxes || [];
  const reservasActivas = panel?.reservasActivas || [];

  return (
    <div className="container-fluid py-4 px-3 px-lg-4">
      {/* Cabecera y Selector de Cochera */}
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <span className="badge text-bg-warning text-dark mb-1">Mi Puesto · Cabina Operativa</span>
          <h1 className="h3 fw-bold mb-0">{panel?.cocheraActual?.nombre || 'Panel de Cochera'}</h1>
          <div className="small text-muted">{panel?.cocheraActual?.direccion}</div>
        </div>

        <div className="d-flex flex-wrap align-items-center gap-2">
          {cocherasAutorizadas.length > 1 && (
            <select
              className="form-select form-select-sm"
              style={{ width: 'auto' }}
              value={codigoCocheraActual || ''}
              onChange={(e) => cargarPanel(Number(e.target.value))}
            >
              {cocherasAutorizadas.map((c) => (
                <option key={c.codigo} value={c.codigo}>
                  #{c.codigo} - {c.nombre}
                </option>
              ))}
            </select>
          )}
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm fw-semibold"
            onClick={() => cargarPanel(codigoCocheraActual)}
          >
            <i className="bi bi-arrow-clockwise me-1" />
            Refrescar
          </button>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm fw-semibold"
            onClick={abrirModalCupos}
          >
            <i className="bi bi-sliders me-1" />
            Cupos
          </button>
          <button
            type="button"
            className="btn btn-outline-dark btn-sm fw-semibold"
            onClick={() => setModalMensAbierto(true)}
          >
            <i className="bi bi-person-badge me-1" />
            Alta Mensualista
          </button>
          <Link to="/terminal-barrera" className="btn btn-dark btn-sm fw-semibold">
            <i className="bi bi-upc-scan me-1" />
            Modo Tótem Nocturno
          </Link>
        </div>
      </div>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      {/* Escaneo rápido en cabina */}
      <div className="card border-0 shadow-sm mb-4">
        <div className="card-body py-3">
          <div className="row g-2 align-items-center">
            <div className="col-lg-6">
              <div className="input-group input-group-sm">
                <span className="input-group-text bg-white">
                  <i className="bi bi-qr-code-scan text-primary" />
                </span>
                <input
                  type="text"
                  className="form-control"
                  placeholder="Escanear Pase QR firmado o ingresar patente de mensualista..."
                  value={codigoQrManual}
                  onChange={(e) => setCodigoQrManual(e.target.value)}
                />
              </div>
            </div>
            <div className="col-lg-6 d-flex flex-wrap gap-2">
              <button
                type="button"
                className="btn btn-success btn-sm fw-semibold"
                disabled={!codigoQrManual.trim() || procesandoKey !== ''}
                onClick={() => handleAccesoQrCabina('INGRESO')}
              >
                <i className="bi bi-box-arrow-in-right me-1" />
                Autorizar Ingreso
              </button>
              <button
                type="button"
                className="btn btn-primary btn-sm fw-semibold"
                disabled={!codigoQrManual.trim() || procesandoKey !== ''}
                onClick={() => handleAccesoQrCabina('SALIDA')}
              >
                <i className="bi bi-box-arrow-right me-1" />
                Procesar Salida
              </button>
            </div>
          </div>
        </div>
      </div>

      {/* KPIs y Grilla de Boxes en tiempo real */}
      <div className="card border-0 shadow-sm mb-4">
        <div className="card-header bg-white d-flex flex-wrap justify-content-between align-items-center gap-2 py-3">
          <h2 className="h6 fw-bold mb-0">
            <i className="bi bi-grid-3x3-gap-fill text-primary me-2" />
            Estado de Boxes en Tiempo Real ({boxes.length})
          </h2>
          <div className="d-flex flex-wrap gap-2 small">
            <span className="badge text-bg-success">Libres: {conteosBoxes.LIBRE}</span>
            <span className="badge text-bg-warning text-dark">Reservados: {conteosBoxes.RESERVADO}</span>
            <span className="badge text-bg-danger">Ocupados: {conteosBoxes.OCUPADO}</span>
            <span className="badge text-bg-dark">Mensualistas: {conteosBoxes.MENSUALISTA}</span>
            {conteosBoxes.INACTIVO > 0 && (
              <span className="badge text-bg-secondary">Inactivos: {conteosBoxes.INACTIVO}</span>
            )}
          </div>
        </div>
        <div className="card-body">
          {boxes.length === 0 ? (
            <p className="text-muted small mb-0">No hay boxes registrados en esta cochera.</p>
          ) : (
            <div className="row g-2">
              {boxes.map((b) => {
                const st = estiloBox(b.estadoOperativo);
                return (
                  <div key={b.codigo} className="col-6 col-sm-4 col-md-3 col-xl-2">
                    <div className={`card h-100 border ${st.card}`}>
                      <div className="card-body p-2">
                        <div className="d-flex justify-content-between align-items-center mb-1">
                          <strong className="small">Box #{b.codigo}</strong>
                          <span className={`badge ${st.badge}`} style={{ fontSize: '0.68rem' }}>
                            {st.texto}
                          </span>
                        </div>
                        <div className="text-muted" style={{ fontSize: '0.75rem' }}>
                          Piso {b.numeroPiso} · {b.descripcion}
                        </div>
                        {b.patenteActual && (
                          <div className="fw-bold text-dark mt-1" style={{ fontSize: '0.78rem' }}>
                            <i className="bi bi-car-front-fill me-1" />
                            {b.patenteActual}
                          </div>
                        )}
                        {b.titularActual && (
                          <div className="text-truncate text-secondary" style={{ fontSize: '0.72rem' }}>
                            {b.titularActual}
                          </div>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* Tabla de Reservas del Día */}
      <div className="card border-0 shadow-sm">
        <div className="card-header bg-white py-3">
          <h2 className="h6 fw-bold mb-0">
            <i className="bi bi-calendar2-check-fill text-primary me-2" />
            Reservas Activas y Pendientes ({reservasActivas.length})
          </h2>
        </div>
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Patente / Cliente</th>
                <th>Box</th>
                <th>Modalidad</th>
                <th>Franja Horaria</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones de Barrera</th>
              </tr>
            </thead>
            <tbody>
              {reservasActivas.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    No hay reservas activas o pendientes para esta cochera.
                  </td>
                </tr>
              ) : (
                reservasActivas.map((r) => {
                  const rowKey = `${r.patente}-${r.numeroUsuario}-${r.fechaDesde}`;
                  return (
                    <tr key={rowKey}>
                      <td className="ps-3">
                        <div className="fw-bold">{r.patente}</div>
                        <div className="text-muted">{r.nombreCliente}</div>
                      </td>
                      <td>
                        {r.codigoLugar ? `Box #${r.codigoLugar} (P${r.numeroPiso})` : '-'}
                      </td>
                      <td>{r.descripcionTipoEstadia}</td>
                      <td>
                        <div>{formatearHora(r.fechaDesde)}</div>
                        <div className="text-muted">hasta {formatearHora(r.fechaHastaTentativa)}</div>
                      </td>
                      <td>
                        <span
                          className={`badge ${
                            r.estado === 'EN_CURSO'
                              ? 'text-bg-primary'
                              : r.estado === 'SALIDA_PARCIAL'
                                ? 'text-bg-info text-dark'
                                : 'text-bg-warning text-dark'
                          }`}
                        >
                          {r.estado}
                        </span>
                      </td>
                      <td className="text-end pe-3">
                        <div className="d-inline-flex flex-wrap justify-content-end gap-1">
                          {(r.estado === 'PENDIENTE' || r.estado === 'SALIDA_PARCIAL') && (
                            <button
                              type="button"
                              className="btn btn-success btn-sm fw-semibold"
                              disabled={procesandoKey !== ''}
                              onClick={() => handleIngresoReserva(r)}
                            >
                              <i className="bi bi-box-arrow-in-right me-1" />
                              {r.estado === 'SALIDA_PARCIAL' ? 'Reingreso' : 'Dar Ingreso'}
                            </button>
                          )}
                          {r.estado === 'EN_CURSO' && (
                            <button
                              type="button"
                              className="btn btn-outline-info btn-sm fw-semibold text-dark"
                              disabled={procesandoKey !== ''}
                              onClick={() => handleSalidaReserva(r, false)}
                            >
                              Salida Parcial
                            </button>
                          )}
                          {(r.estado === 'EN_CURSO' || r.estado === 'SALIDA_PARCIAL') && (
                            <button
                              type="button"
                              className="btn btn-danger btn-sm fw-semibold"
                              disabled={procesandoKey !== ''}
                              onClick={() => handleSalidaReserva(r, true)}
                            >
                              Salida Definitiva
                            </button>
                          )}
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

      {/* Modal de Cobro de Excedente (> 10 min) */}
      <FormModal
        abierto={Boolean(excedenteModal)}
        titulo={`Excedente Detectado · ${excedenteModal?.patente || ''}`}
        onCerrar={cerrarModalExcedente}
      >
        {excedenteModal && (
          <div>
            <div className="alert alert-warning small">
              <div className="fw-bold mb-1">{excedenteModal.mensaje}</div>
              <div>
                Importe a abonar:{' '}
                <strong className="fs-6 text-danger">
                  {formatearMoneda(excedenteModal.montoDeuda)}
                </strong>
              </div>
            </div>

            {errorExcedente && <div className="alert alert-danger py-2 small">{errorExcedente}</div>}

            {!excedenteModal.qrData ? (
              <div className="d-grid gap-3">
                <div className="border rounded p-3 bg-light">
                  <div className="small fw-bold mb-2">Opción 1: Cobro Manual en Cabina</div>
                  <div className="d-flex gap-2">
                    <button
                      type="button"
                      className="btn btn-success flex-fill fw-semibold"
                      disabled={procesandoExcedente}
                      onClick={() => handleCobroManual('EFECTIVO')}
                    >
                      <i className="bi bi-cash-stack me-1" />
                      Cobrar Efectivo
                    </button>
                    <button
                      type="button"
                      className="btn btn-outline-success flex-fill fw-semibold"
                      disabled={procesandoExcedente}
                      onClick={() => handleCobroManual('TRANSFERENCIA')}
                    >
                      <i className="bi bi-bank me-1" />
                      Transferencia
                    </button>
                  </div>
                </div>

                <div className="border rounded p-3">
                  <div className="small fw-bold mb-2">Opción 2: Cobro Digital con QR Mercado Pago</div>
                  <button
                    type="button"
                    className="btn btn-primary w-100 fw-semibold"
                    disabled={procesandoExcedente}
                    onClick={handleGenerarQrMp}
                  >
                    <i className="bi bi-qr-code me-1" />
                    {procesandoExcedente ? 'Generando QR...' : 'Generar QR de Mercado Pago'}
                  </button>
                </div>
              </div>
            ) : (
              <div className="text-center">
                <p className="small text-muted mb-2">
                  Pedile al cliente que escanee este código QR desde Mercado Pago:
                </p>
                <div className="d-inline-block p-3 bg-white border rounded-3 shadow-sm mb-3">
                  <QRCodeCanvas value={excedenteModal.qrData.urlCheckout} size={220} level="M" />
                </div>
                <div className="d-flex align-items-center justify-content-center gap-2 text-primary small fw-semibold mb-3">
                  <span className="spinner-border spinner-border-sm" role="status" />
                  Esperando confirmación automática de pago (polling cada 3s)...
                </div>
                <div className="d-flex justify-content-center gap-2">
                  <a
                    href={excedenteModal.qrData.urlCheckout}
                    target="_blank"
                    rel="noreferrer"
                    className="btn btn-outline-primary btn-sm"
                  >
                    Abrir enlace MP
                  </a>
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm"
                    onClick={cerrarModalExcedente}
                  >
                    Cancelar espera
                  </button>
                </div>
              </div>
            )}
          </div>
        )}
      </FormModal>

      {/* Modal Configurar Cupos */}
      <FormModal
        abierto={modalCuposAbierto}
        titulo="Configurar Cupos de Cochera"
        onCerrar={() => setModalCuposAbierto(false)}
      >
        <form onSubmit={handleGuardarCupos}>
          <p className="small text-muted">
            Boxes físicos activos: <strong>{panel?.lugaresActivos ?? 0}</strong>. La suma de cupos eventuales más mensualistas no puede superar los boxes activos.
          </p>
          {(panel?.cuposCochera || []).map((c) => (
            <div key={c.numeroTipoEstadia} className="mb-2">
              <label className="form-label small fw-bold">{c.descripcionTipoEstadia}</label>
              <input
                type="number"
                min="0"
                className="form-control form-control-sm"
                value={cuposForm[c.numeroTipoEstadia] ?? 0}
                onChange={(e) =>
                  setCuposForm({ ...cuposForm, [c.numeroTipoEstadia]: Number(e.target.value) })
                }
              />
            </div>
          ))}
          <div className="mb-3">
            <label className="form-label small fw-bold">Cupo destinado a Mensualistas</label>
            <input
              type="number"
              min="0"
              className="form-control form-control-sm"
              value={cupoMensForm}
              onChange={(e) => setCupoMensForm(Number(e.target.value))}
            />
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalCuposAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold">
              Guardar Cupos
            </button>
          </div>
        </form>
      </FormModal>

      {/* Modal Alta Mensualista */}
      <FormModal
        abierto={modalMensAbierto}
        titulo="Asignar Mensualista a Box Fijo"
        onCerrar={() => setModalMensAbierto(false)}
      >
        <form onSubmit={handleAsignarMensualista}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Cliente *</label>
            <select
              className="form-select"
              value={mensForm.numeroUsuario}
              onChange={(e) => setMensForm({ ...mensForm, numeroUsuario: e.target.value })}
              required
            >
              <option value="">Seleccioná cliente...</option>
              {(panel?.clientesActivos || []).map((u) => (
                <option key={u.numero} value={u.numero}>
                  {u.nombre} {u.apellido} ({u.mail})
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Plan Mensualista *</label>
            <select
              className="form-select"
              value={mensForm.codigoPlan}
              onChange={(e) => setMensForm({ ...mensForm, codigoPlan: e.target.value })}
              required
            >
              <option value="">Seleccioná plan...</option>
              {(panel?.planesMensualistas || []).map((p) => (
                <option key={p.codigo} value={p.codigo}>
                  {p.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Box disponible *</label>
            <select
              className="form-select"
              value={mensForm.codigoLugar}
              onChange={(e) => setMensForm({ ...mensForm, codigoLugar: e.target.value })}
              required
            >
              <option value="">Seleccioná box físico...</option>
              {(panel?.lugaresDisponiblesMensualista || []).map((l) => (
                <option key={l.codigo} value={l.codigo}>
                  Box #{l.codigo} · Piso {l.numeroPiso} ({l.descripcion})
                </option>
              ))}
            </select>
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalMensAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold">
              Asignar Box
            </button>
          </div>
        </form>
      </FormModal>
    </div>
  );
}
