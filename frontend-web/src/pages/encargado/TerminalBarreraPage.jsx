import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { QRCodeCanvas } from 'qrcode.react';
import {
  obtenerPanelEncargadoApi,
  operarBarreraTotemApi,
  verificarPagoBarreraApi,
} from '../../api/encargadoApi';

function formatearMoneda(val) {
  const num = Number(val);
  if (Number.isNaN(num)) return `$${val}`;
  return `$${num.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export default function TerminalBarreraPage() {
  const [cocheras, setCocheras] = useState([]);
  const [codigoCochera, setCodigoCochera] = useState(null);
  const [operacion, setOperacion] = useState('INGRESO'); // 'INGRESO' | 'SALIDA'
  const [salidaTemporal, setSalidaTemporal] = useState(false);
  const [codigoQR, setCodigoQR] = useState('');

  // Estados del tótem: 'IDLE' | 'PROCESANDO' | 'EXITO' | 'COBRAR_MP' | 'ERROR'
  const [estadoTotem, setEstadoTotem] = useState('IDLE');
  const [mensaje, setMensaje] = useState('');
  const [cobroMp, setCobroMp] = useState(null); // { idPago, monto, urlCheckout, codigoQrOriginal }
  const [segundosReset, setSegundosReset] = useState(0);

  const inputRef = useRef(null);
  const pollingRef = useRef(null);
  const resetTimerRef = useRef(null);

  const limpiarTimers = useCallback(() => {
    if (pollingRef.current) {
      clearInterval(pollingRef.current);
      pollingRef.current = null;
    }
    if (resetTimerRef.current) {
      clearInterval(resetTimerRef.current);
      resetTimerRef.current = null;
    }
  }, []);

  const resetearTotem = useCallback(() => {
    limpiarTimers();
    setEstadoTotem('IDLE');
    setMensaje('');
    setCobroMp(null);
    setCodigoQR('');
    setSegundosReset(0);
    setTimeout(() => inputRef.current?.focus(), 80);
  }, [limpiarTimers]);

  const programarAutoReset = useCallback(() => {
    limpiarTimers();
    setSegundosReset(5);
    let restante = 5;
    resetTimerRef.current = setInterval(() => {
      restante -= 1;
      setSegundosReset(restante);
      if (restante <= 0) {
        resetearTotem();
      }
    }, 1000);
  }, [limpiarTimers, resetearTotem]);

  useEffect(() => {
    obtenerPanelEncargadoApi()
      .then((data) => {
        const lista = data?.cocherasAutorizadas || [];
        setCocheras(lista);
        if (data?.cocheraActual?.codigo) {
          setCodigoCochera(data.cocheraActual.codigo);
        } else if (lista[0]?.codigo) {
          setCodigoCochera(lista[0].codigo);
        }
      })
      .catch(() => {});
    setTimeout(() => inputRef.current?.focus(), 120);
    return () => limpiarTimers();
  }, [limpiarTimers]);

  const iniciarPollingPagoMp = useCallback(
    (idPago, codigoQrOriginal, cocheraId) => {
      limpiarTimers();
      pollingRef.current = setInterval(async () => {
        try {
          const res = await verificarPagoBarreraApi(idPago);
          if (res?.estado === 'APROBADO' || res?.estado === 'PAGADO') {
            limpiarTimers();
            const libRes = await operarBarreraTotemApi({
              codigoCochera: cocheraId,
              operacion: 'LIBERAR_POR_MP',
              codigoQR: codigoQrOriginal,
            });
            setCobroMp(null);
            setEstadoTotem('EXITO');
            setMensaje(
              libRes?.mensaje || '¡Pago acreditado en Mercado Pago! Barrera liberada.'
            );
            programarAutoReset();
          }
        } catch {
          // Sigue intentando en el próximo ciclo de 3 segundos
        }
      }, 3000);
    },
    [limpiarTimers, programarAutoReset]
  );

  const handleEscanear = async (e) => {
    e.preventDefault();
    const qrLimpio = codigoQR.trim();
    if (!qrLimpio || estadoTotem === 'PROCESANDO' || estadoTotem === 'COBRAR_MP') return;

    limpiarTimers();
    setEstadoTotem('PROCESANDO');
    setMensaje('Validando Pase QR firmado...');

    try {
      const res = await operarBarreraTotemApi({
        codigoCochera,
        operacion,
        codigoQR: qrLimpio,
        esDefinitiva: operacion === 'SALIDA' ? !salidaTemporal : true,
      });

      setEstadoTotem('EXITO');
      setMensaje(res?.mensaje || '¡Barrera abierta!');
      programarAutoReset();
    } catch (err) {
      if (err.status === 402 && err.data?.accion === 'COBRAR') {
        const { idPago, monto, urlCheckout, mensaje: msgCobro } = err.data;
        if (!urlCheckout || !urlCheckout.startsWith('https://')) {
          setEstadoTotem('ERROR');
          setMensaje('Excedente detectado pero no se recibió un enlace válido de Mercado Pago.');
          programarAutoReset();
          return;
        }
        setCobroMp({
          idPago,
          monto,
          urlCheckout,
          codigoQrOriginal: qrLimpio,
        });
        setEstadoTotem('COBRAR_MP');
        setMensaje(msgCobro || 'Excedente detectado. Aboná con QR para levantar la barrera.');
        iniciarPollingPagoMp(idPago, qrLimpio, codigoCochera);
      } else {
        setEstadoTotem('ERROR');
        setMensaje(err.message || 'Acceso rechazado por el sistema de barrera.');
        programarAutoReset();
      }
    }
  };

  const bloqueado = estadoTotem === 'PROCESANDO' || estadoTotem === 'COBRAR_MP';

  return (
    <div className="min-vh-100 bg-dark text-white py-4">
      <div className="container" style={{ maxWidth: 720 }}>
        {/* Barra superior de kiosco */}
        <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
          <div>
            <span className="badge text-bg-warning text-dark">Tótem Nocturno Desatendido</span>
            <h1 className="h4 fw-bold mb-0 mt-1">Control Automático de Barrera</h1>
          </div>
          <div className="d-flex align-items-center gap-2">
            {cocheras.length > 1 && (
              <select
                className="form-select form-select-sm bg-secondary text-white border-0"
                value={codigoCochera || ''}
                disabled={bloqueado}
                onChange={(e) => setCodigoCochera(Number(e.target.value))}
              >
                {cocheras.map((c) => (
                  <option key={c.codigo} value={c.codigo}>
                    {c.nombre}
                  </option>
                ))}
              </select>
            )}
            <Link to="/encargado" className="btn btn-outline-light btn-sm">
              <i className="bi bi-arrow-left me-1" />
              Volver a Cabina
            </Link>
          </div>
        </div>

        {/* Tarjeta principal Kiosco */}
        <div className="card bg-white text-dark border-0 rounded-4 shadow-lg overflow-hidden">
          <div className="card-body p-4 p-md-5">
            {/* Switch INGRESO / SALIDA */}
            <div className="btn-group w-100 mb-3" role="group" aria-label="Tipo de operación">
              <button
                type="button"
                className={`btn btn-lg fw-bold ${
                  operacion === 'INGRESO' ? 'btn-success' : 'btn-outline-secondary'
                }`}
                disabled={bloqueado}
                onClick={() => {
                  setOperacion('INGRESO');
                  setSalidaTemporal(false);
                  inputRef.current?.focus();
                }}
              >
                <i className="bi bi-box-arrow-in-right me-2" />
                INGRESO
              </button>
              <button
                type="button"
                className={`btn btn-lg fw-bold ${
                  operacion === 'SALIDA' ? 'btn-primary' : 'btn-outline-secondary'
                }`}
                disabled={bloqueado}
                onClick={() => {
                  setOperacion('SALIDA');
                  inputRef.current?.focus();
                }}
              >
                <i className="bi bi-box-arrow-right me-2" />
                SALIDA
              </button>
            </div>

            {operacion === 'SALIDA' && (
              <div className="form-check form-switch mb-3">
                <input
                  id="switchSalidaTemporal"
                  type="checkbox"
                  className="form-check-input"
                  checked={salidaTemporal}
                  disabled={bloqueado}
                  onChange={(e) => setSalidaTemporal(e.target.checked)}
                />
                <label htmlFor="switchSalidaTemporal" className="form-check-label small fw-semibold">
                  Salida temporal (estadías 12/24 hs con reingreso habilitado)
                </label>
              </div>
            )}

            {/* Input lector QR */}
            <form onSubmit={handleEscanear} className="mb-4">
              <label htmlFor="inputQrTotem" className="form-label small fw-bold text-secondary">
                Lector de Pase QR Firmado (Reserva o Mensualista)
              </label>
              <div className="input-group input-group-lg">
                <span className="input-group-text bg-light">
                  <i className="bi bi-qr-code-scan text-primary" />
                </span>
                <input
                  ref={inputRef}
                  id="inputQrTotem"
                  type="text"
                  className="form-control font-monospace"
                  placeholder="Escaneá el Pase QR firmado (Reserva o Mensualista)"
                  value={codigoQR}
                  disabled={bloqueado}
                  onChange={(e) => setCodigoQR(e.target.value)}
                  autoComplete="off"
                />
                <button
                  type="submit"
                  className="btn btn-dark fw-bold px-4"
                  disabled={bloqueado || !codigoQR.trim()}
                >
                  Validar
                </button>
              </div>
              <div className="form-text">
                Terminal sin caja manual: los excedentes se abonan exclusivamente mediante QR de Mercado Pago.
              </div>
            </form>

            {/* Panel de Estado en Vivo */}
            {estadoTotem === 'PROCESANDO' && (
              <div className="alert alert-info text-center py-4 mb-0">
                <div className="spinner-border text-primary mb-2" role="status" />
                <div className="fw-bold">{mensaje}</div>
              </div>
            )}

            {estadoTotem === 'EXITO' && (
              <div className="alert alert-success text-center py-4 mb-0">
                <i className="bi bi-check-circle-fill display-4 d-block mb-2" />
                <h2 className="h4 fw-bold mb-1">BARRERA ABIERTA</h2>
                <p className="mb-2 fw-semibold">{mensaje}</p>
                <div className="small text-muted">
                  Reiniciando lector automáticamente en {segundosReset}s...
                </div>
                <button
                  type="button"
                  className="btn btn-outline-success btn-sm mt-2"
                  onClick={resetearTotem}
                >
                  Listo para siguiente vehículo
                </button>
              </div>
            )}

            {estadoTotem === 'ERROR' && (
              <div className="alert alert-danger text-center py-4 mb-0">
                <i className="bi bi-x-octagon-fill display-4 d-block mb-2" />
                <h2 className="h5 fw-bold mb-1">ACCESO DENEGADO</h2>
                <p className="mb-2">{mensaje}</p>
                <div className="small text-muted">
                  Reiniciando automáticamente en {segundosReset}s...
                </div>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-sm mt-2"
                  onClick={resetearTotem}
                >
                  Reintentar ahora
                </button>
              </div>
            )}

            {estadoTotem === 'COBRAR_MP' && cobroMp && (
              <div className="border border-warning bg-warning-subtle rounded-4 p-4 text-center">
                <span className="badge text-bg-warning text-dark mb-2">
                  HTTP 402 · Pago Requerido para Liberar Barrera
                </span>
                <h2 className="h5 fw-bold text-dark mb-1">Excedente de Estadía</h2>
                <p className="small text-secondary mb-2">{mensaje}</p>
                <div className="display-6 fw-bold text-danger mb-3">
                  {formatearMoneda(cobroMp.monto)}
                </div>

                <div className="d-inline-block p-3 bg-white rounded-3 shadow-sm border mb-3">
                  <QRCodeCanvas value={cobroMp.urlCheckout} size={230} level="M" />
                </div>

                <div className="d-flex align-items-center justify-content-center gap-2 text-primary fw-bold small mb-3">
                  <span className="spinner-border spinner-border-sm" role="status" />
                  Escaneá con Mercado Pago · Verificando acreditación automáticamente...
                </div>

                <button
                  type="button"
                  className="btn btn-outline-secondary btn-sm"
                  onClick={resetearTotem}
                >
                  Cancelar operación y volver
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
