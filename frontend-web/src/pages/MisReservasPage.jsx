import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { consultarDisponibilidadApi, obtenerCocherasApi } from '../api/cocherasApi';
import {
  cancelarReservaApi,
  crearReservaApi,
  obtenerReservasApi,
  pagarPendienteApi,
} from '../api/reservasApi';
import { obtenerMiPlanApi } from '../api/suscripcionesApi';
import { obtenerVehiculosApi } from '../api/vehiculosApi';
import QrPassModal from '../components/QrPassModal';

const HORAS_EN_PUNTO = Array.from({ length: 24 }, (_, h) => String(h).padStart(2, '0'));

function formatearFechaInput(date) {
  const yyyy = date.getFullYear();
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

function construirIsoHoraEnPunto(dia, hora) {
  if (!dia || hora === '') return '';
  return `${dia}T${hora}:00:00`;
}

function sumarHorasEnPunto(dia, hora, horasASumar) {
  if (!dia || hora === '') return { dia: '', hora: '00' };
  const [y, m, d] = dia.split('-').map(Number);
  const dt = new Date(y, m - 1, d, Number(hora), 0, 0, 0);
  dt.setHours(dt.getHours() + horasASumar);
  return {
    dia: formatearFechaInput(dt),
    hora: String(dt.getHours()).padStart(2, '0'),
  };
}

function formatearFechaVisual(isoStr) {
  if (!isoStr) return '-';
  const dt = new Date(isoStr);
  if (Number.isNaN(dt.getTime())) return isoStr;
  return dt.toLocaleString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function obtenerHorasFijasModalidad(descripcion) {
  const norm = (descripcion || '').toLowerCase();
  if (norm.includes('media')) return 12;
  if (norm.includes('completa') || norm.includes('24')) return 24;
  return null;
}

function badgeEstadoReserva(estado) {
  switch (estado) {
    case 'PENDIENTE':
      return 'bg-warning text-dark';
    case 'EN_CURSO':
      return 'bg-primary';
    case 'SALIDA_PARCIAL':
      return 'bg-info text-dark';
    case 'FINALIZADA':
      return 'bg-success';
    case 'CANCELADA':
      return 'bg-danger';
    case 'NO_PRESENTADO':
      return 'bg-dark';
    default:
      return 'bg-secondary';
  }
}

function badgeEstadoPago(estado) {
  switch (estado) {
    case 'APROBADO':
    case 'PAGADO':
    case 'BONIFICADO':
      return 'bg-success bg-opacity-10 text-success border border-success-subtle';
    case 'REEMBOLSABLE':
      return 'bg-info bg-opacity-10 text-info border border-info-subtle';
    case 'PENDIENTE':
      return 'bg-warning bg-opacity-25 text-dark border border-warning-subtle';
    default:
      return 'bg-light text-secondary border';
  }
}

export default function MisReservasPage() {
  const ahora = useMemo(() => {
    const base = new Date();
    base.setMinutes(0, 0, 0);
    base.setHours(base.getHours() + 1);
    return base;
  }, []);

  const inicialHasta = useMemo(() => {
    const fin = new Date(ahora.getTime());
    fin.setHours(fin.getHours() + 2);
    return fin;
  }, [ahora]);

  const [cocheras, setCocheras] = useState([]);
  const [vehiculos, setVehiculos] = useState([]);
  const [reservas, setReservas] = useState([]);
  const [politica, setPolitica] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [errorCarga, setErrorCarga] = useState('');

  const [patente, setPatente] = useState('');
  const [idCochera, setIdCochera] = useState('');
  const [idTipoEstadia, setIdTipoEstadia] = useState('');
  const [diaDesde, setDiaDesde] = useState(() => formatearFechaInput(ahora));
  const [horaDesde, setHoraDesde] = useState(() => String(ahora.getHours()).padStart(2, '0'));
  const [diaHasta, setDiaHasta] = useState(() => formatearFechaInput(inicialHasta));
  const [horaHasta, setHoraHasta] = useState(() =>
    String(inicialHasta.getHours()).padStart(2, '0')
  );

  const [estadoDisp, setEstadoDisp] = useState({
    cargando: false,
    disponibles: null,
    habilitado: true,
    mensaje: '',
    valido: false,
  });

  const [enviando, setEnviando] = useState(false);
  const [cancelandoKey, setCancelandoKey] = useState(null);
  const [pagandoId, setPagandoId] = useState(null);
  const [alerta, setAlerta] = useState(null);
  const [qrModal, setQrModal] = useState({
    abierto: false,
    codigoQr: '',
    patente: '',
    detalle: '',
  });

  const cargarTodo = useCallback(async () => {
    setCargando(true);
    setErrorCarga('');
    try {
      const [cocherasData, vehiculosData, reservasData, planData] = await Promise.all([
        obtenerCocherasApi(),
        obtenerVehiculosApi({ incluirTipos: false }),
        obtenerReservasApi(),
        obtenerMiPlanApi(),
      ]);

      const listaCocheras = Array.isArray(cocherasData) ? cocherasData : [];
      const listaVehiculos = Array.isArray(vehiculosData) ? vehiculosData : [];
      const listaReservas = Array.isArray(reservasData) ? reservasData : [];

      setCocheras(listaCocheras);
      setVehiculos(listaVehiculos);
      setReservas(listaReservas);
      setPolitica(planData?.politicaReserva || null);

      if (listaVehiculos.length > 0) {
        setPatente((prev) => prev || listaVehiculos[0].patente);
      }
      if (listaCocheras.length > 0) {
        setIdCochera((prev) => {
          const elegido = prev || String(listaCocheras[0].codigo);
          const cocheraObj = listaCocheras.find((c) => String(c.codigo) === elegido);
          const cupos = cocheraObj?.cuposPorModalidad || [];
          const primeraHabilitada = cupos.find((item) => item.cupo > 0) || cupos[0];
          if (primeraHabilitada) {
            setIdTipoEstadia((prevTipo) => prevTipo || String(primeraHabilitada.numeroTipoEstadia));
          }
          return elegido;
        });
      }
    } catch (err) {
      setErrorCarga(err.message || 'No se pudo cargar el módulo de reservas.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarTodo();
  }, [cargarTodo]);

  const cocheraSeleccionada = useMemo(
    () => cocheras.find((c) => String(c.codigo) === String(idCochera)) || null,
    [cocheras, idCochera]
  );

  const modalidadesDisponibles = useMemo(
    () => cocheraSeleccionada?.cuposPorModalidad || [],
    [cocheraSeleccionada]
  );

  const modalidadSeleccionada = useMemo(
    () =>
      modalidadesDisponibles.find(
        (m) => String(m.numeroTipoEstadia) === String(idTipoEstadia)
      ) || null,
    [modalidadesDisponibles, idTipoEstadia]
  );

  const horasFijas = obtenerHorasFijasModalidad(modalidadSeleccionada?.descripcionTipoEstadia);

  // Al cambiar de cochera, aseguramos un tipo de estadía válido
  useEffect(() => {
    if (!cocheraSeleccionada) return;
    const cupos = cocheraSeleccionada.cuposPorModalidad || [];
    const existeActual = cupos.some(
      (item) => String(item.numeroTipoEstadia) === String(idTipoEstadia)
    );
    if (!existeActual && cupos.length > 0) {
      const habilitada = cupos.find((item) => item.cupo > 0) || cupos[0];
      setIdTipoEstadia(String(habilitada.numeroTipoEstadia));
    }
  }, [cocheraSeleccionada, idTipoEstadia]);

  // Si la modalidad es de duración fija (12h o 24h), recalculamos salida automáticamente
  useEffect(() => {
    if (horasFijas && diaDesde && horaDesde !== '') {
      const calc = sumarHorasEnPunto(diaDesde, horaDesde, horasFijas);
      setDiaHasta(calc.dia);
      setHoraHasta(calc.hora);
    }
  }, [horasFijas, diaDesde, horaDesde]);

  const fechaDesdeIso = construirIsoHoraEnPunto(diaDesde, horaDesde);
  const fechaHastaIso = construirIsoHoraEnPunto(diaHasta, horaHasta);

  // Verificación de disponibilidad en tiempo real
  useEffect(() => {
    if (!idCochera || !idTipoEstadia || !fechaDesdeIso || !fechaHastaIso) {
      return;
    }

    const dtDesde = new Date(fechaDesdeIso);
    const dtHasta = new Date(fechaHastaIso);
    if (dtHasta <= dtDesde) {
      setEstadoDisp({
        cargando: false,
        disponibles: 0,
        habilitado: true,
        mensaje: 'La fecha/hora de salida debe ser posterior al ingreso.',
        valido: false,
      });
      return;
    }

    if (politica?.horasAnticipacionMax) {
      const diffHoras = (dtDesde.getTime() - Date.now()) / (1000 * 60 * 60);
      if (diffHoras > politica.horasAnticipacionMax) {
        setEstadoDisp({
          cargando: false,
          disponibles: 0,
          habilitado: true,
          mensaje: `Tu plan actual permite reservar con hasta ${politica.diasAnticipacionMax} día(s) (${politica.horasAnticipacionMax} hs) de anticipación.`,
          valido: false,
        });
        return;
      }
    }

    let cancelado = false;
    setEstadoDisp((prev) => ({ ...prev, cargando: true }));

    consultarDisponibilidadApi({
      idCochera,
      idTipoEstadia,
      fechaDesde: fechaDesdeIso,
      fechaHasta: fechaHastaIso,
    })
      .then((res) => {
        if (cancelado) return;
        const habilitado = Boolean(res?.habilitado);
        const disponibles = Number(res?.disponibles ?? 0);
        if (!habilitado) {
          setEstadoDisp({
            cargando: false,
            disponibles: 0,
            habilitado: false,
            mensaje: 'Esta modalidad no está habilitada en la cochera seleccionada.',
            valido: false,
          });
        } else if (disponibles > 0) {
          setEstadoDisp({
            cargando: false,
            disponibles,
            habilitado: true,
            mensaje: `¡Hay ${disponibles} lugar(es) disponible(s) para el horario elegido!`,
            valido: true,
          });
        } else {
          setEstadoDisp({
            cargando: false,
            disponibles: 0,
            habilitado: true,
            mensaje: 'Sin cupo disponible para la cochera, modalidad y horario seleccionados.',
            valido: false,
          });
        }
      })
      .catch((err) => {
        if (cancelado) return;
        setEstadoDisp({
          cargando: false,
          disponibles: 0,
          habilitado: true,
          mensaje: err.message || 'No se pudo verificar la disponibilidad.',
          valido: false,
        });
      });

    return () => {
      cancelado = true;
    };
  }, [idCochera, idTipoEstadia, fechaDesdeIso, fechaHastaIso, politica]);

  const handleCrearReserva = async (e) => {
    e.preventDefault();
    setAlerta(null);

    if (!patente) {
      setAlerta({ tipo: 'danger', texto: 'Seleccioná un vehículo registrado para reservar.' });
      return;
    }

    setEnviando(true);
    try {
      const resultado = await crearReservaApi({
        patente,
        idCochera: Number(idCochera),
        idTipoEstadia: Number(idTipoEstadia),
        fechaDesde: fechaDesdeIso,
        fechaHasta: fechaHastaIso,
      });

      if (resultado?.bonificada) {
        setAlerta({
          tipo: 'success',
          texto:
            '¡Reserva confirmada 100% bonificada! Tu Pase QR firmado ya está disponible en el listado.',
        });
        await cargarTodo();
      } else if (
        typeof resultado?.urlCheckout === 'string' &&
        resultado.urlCheckout.startsWith('https://')
      ) {
        setAlerta({
          tipo: 'info',
          texto: 'Reserva generada. Redirigiendo a Mercado Pago para abonar la seña...',
        });
        window.location.assign(resultado.urlCheckout);
      } else {
        setAlerta({
          tipo: 'success',
          texto: 'Reserva generada correctamente.',
        });
        await cargarTodo();
      }
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo generar la reserva.',
      });
    } finally {
      setEnviando(false);
    }
  };

  const handleCancelarReserva = async (r) => {
    const avisoPolitica =
      politica?.tieneSuscripcionActiva && politica?.reembolsoCancelacion24h
        ? 'Si cancelás con al menos 24 horas de anticipación, tu seña abonada quedará marcada como REEMBOLSABLE.'
        : 'Según las condiciones vigentes, la seña abonada no es reembolsable.';

    const confirmado = window.confirm(
      `¿Confirmás cancelar la reserva de ${r.patente} (${formatearFechaVisual(r.fechaDesde)})?\n\n${avisoPolitica}`
    );
    if (!confirmado) return;

    const key = `${r.patente}|${r.idTipoEstadia}|${r.fechaDesde}`;
    setCancelandoKey(key);
    setAlerta(null);

    try {
      const res = await cancelarReservaApi({
        patente: r.patente,
        idTipoEstadia: r.idTipoEstadia,
        fechaDesde: r.fechaDesde,
      });

      setAlerta({
        tipo: res?.seniaReembolsable ? 'info' : 'success',
        texto: res?.mensaje || 'Reserva cancelada correctamente.',
      });
      await cargarTodo();
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo cancelar la reserva.',
      });
    } finally {
      setCancelandoKey(null);
    }
  };

  const pagosPendientes = useMemo(() => {
    const items = [];
    for (const r of reservas) {
      if (
        r.estado === 'CANCELADA' ||
        r.estado === 'FINALIZADA' ||
        r.estado === 'NO_PRESENTADO'
      ) {
        continue;
      }
      if (r.estadoPagoSenia === 'PENDIENTE' && r.idPagoSenia) {
        items.push({
          key: `senia-${r.idPagoSenia}`,
          idPago: r.idPagoSenia,
          tipoEtiqueta: 'Seña Pendiente',
          badgeClase: 'bg-warning text-dark',
          patente: r.patente,
          cochera: r.nombreCochera || `Cochera #${r.codigoCochera}`,
          fechaDesde: r.fechaDesde,
          monto: r.montoSenia,
        });
      }
      if (r.estadoPagoSaldo === 'PENDIENTE' && r.idPagoSaldo) {
        items.push({
          key: `saldo-${r.idPagoSaldo}`,
          idPago: r.idPagoSaldo,
          tipoEtiqueta: 'Pago Saldo',
          badgeClase: 'bg-info text-dark',
          patente: r.patente,
          cochera: r.nombreCochera || `Cochera #${r.codigoCochera}`,
          fechaDesde: r.fechaDesde,
          monto: r.montoSaldo,
        });
      }
    }
    return items;
  }, [reservas]);

  const handlePagarPendiente = async (idPago) => {
    setAlerta(null);
    setPagandoId(idPago);
    try {
      const res = await pagarPendienteApi(idPago);
      if (typeof res?.urlCheckout === 'string' && res.urlCheckout.startsWith('https://')) {
        setAlerta({
          tipo: 'info',
          texto: 'Redirigiendo a Mercado Pago para completar el pago...',
        });
        window.location.assign(res.urlCheckout);
      } else {
        throw new Error('No se recibió un enlace seguro de Mercado Pago.');
      }
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo iniciar el pago pendiente.',
      });
      setPagandoId(null);
    }
  };

  const abrirPaseQr = (r) => {
    setQrModal({
      abierto: true,
      codigoQr: r.qrToken || r.codigoQrFirmado,
      patente: r.patente,
      detalle: `${r.nombreCochera || 'Cochera'} · Box #${r.codigoLugar || '-'} · Ingreso: ${formatearFechaVisual(r.fechaDesde)}`,
    });
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
        <div>
          <h1 className="h3 fw-bold mb-1">
            <i className="bi bi-calendar2-check-fill text-primary me-2" />
            Mis Reservas
          </h1>
          <p className="text-muted small mb-0">
            Reservá por horas en punto (:00), obtené tu Pase QR firmado y gestioná cancelaciones.
          </p>
        </div>
        <Link to="/mi-plan" className="btn btn-outline-primary btn-sm fw-semibold">
          <i className="bi bi-award me-1" />
          Ver Mi Plan y Beneficios
        </Link>
      </div>

      {/* Banner de política del plan */}
      {politica && (
        <div
          className={`alert ${
            politica.tieneSuscripcionActiva ? 'alert-primary' : 'alert-light border'
          } rounded-4 shadow-sm py-3 mb-4`}
        >
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 small">
            <div>
              <strong>
                <i className="bi bi-stars me-1" />
                {politica.tieneSuscripcionActiva
                  ? `Plan Activo: ${politica.nombrePlan}`
                  : 'Cliente Eventual (Sin suscripción activa)'}
              </strong>
              <span className="ms-2 text-muted">
                · Descuento: <strong>{politica.porcentajeDescuento}%</strong> · Anticipación máx.:{' '}
                <strong>{politica.diasAnticipacionMax} día(s)</strong> · Cancelación +24hs:{' '}
                <strong>
                  {politica.reembolsoCancelacion24h ? 'Seña reembolsable' : 'Sin reembolso'}
                </strong>
              </span>
            </div>
          </div>
        </div>
      )}

      {alerta && (
        <div
          className={`alert alert-${alerta.tipo} alert-dismissible fade show rounded-4 shadow-sm`}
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

      {cargando ? (
        <div className="card card-modern p-5 text-center">
          <div className="spinner-border text-primary mx-auto" role="status" />
          <p className="small text-muted mt-3 mb-0">Cargando reservas y disponibilidad...</p>
        </div>
      ) : errorCarga ? (
        <div className="alert alert-danger rounded-4 d-flex justify-content-between align-items-center">
          <span>{errorCarga}</span>
          <button type="button" className="btn btn-sm btn-outline-danger" onClick={cargarTodo}>
            Reintentar
          </button>
        </div>
      ) : (
        <div className="row g-4">
          {/* Columna izquierda: Nueva Reserva */}
          <div className="col-lg-4">
            <div className="card card-modern">
              <div className="card-header bg-white border-bottom py-3 rounded-top-4">
                <h5 className="mb-0 fw-bold text-dark">
                  <i className="bi bi-plus-circle-fill text-primary me-2" />
                  Nueva Reserva
                </h5>
              </div>
              <div className="card-body p-4">
                {vehiculos.length === 0 ? (
                  <div className="alert alert-warning rounded-3 small mb-0">
                    <i className="bi bi-exclamation-circle-fill me-2" />
                    Necesitás registrar al menos un vehículo antes de crear una reserva.
                    <div className="mt-3">
                      <Link to="/vehiculos" className="btn btn-warning btn-sm fw-bold text-dark">
                        Ir a Mis Vehículos
                      </Link>
                    </div>
                  </div>
                ) : (
                  <form onSubmit={handleCrearReserva}>
                    <div className="mb-3">
                      <label className="form-label small fw-bold text-secondary">Vehículo</label>
                      <select
                        className="form-select"
                        value={patente}
                        onChange={(e) => setPatente(e.target.value)}
                        required
                      >
                        {vehiculos.map((v) => (
                          <option key={v.patente} value={v.patente}>
                            {v.patente}
                            {v.descripcion ? ` - ${v.descripcion}` : ''} ({v.tipoVehiculo})
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="mb-3">
                      <label className="form-label small fw-bold text-secondary">Cochera</label>
                      <select
                        className="form-select"
                        value={idCochera}
                        onChange={(e) => setIdCochera(e.target.value)}
                        required
                      >
                        {cocheras.map((c) => (
                          <option key={c.codigo} value={c.codigo}>
                            {c.nombre} ({c.direccion})
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="mb-3">
                      <label className="form-label small fw-bold text-secondary">
                        Modalidad de Estadía
                      </label>
                      <select
                        className="form-select"
                        value={idTipoEstadia}
                        onChange={(e) => setIdTipoEstadia(e.target.value)}
                        required
                      >
                        {modalidadesDisponibles.map((m) => (
                          <option key={m.numeroTipoEstadia} value={m.numeroTipoEstadia}>
                            {m.descripcionTipoEstadia}{' '}
                            {m.cupo > 0 ? `(Cupo: ${m.cupo})` : '(No habilitada)'}
                          </option>
                        ))}
                      </select>
                    </div>

                    <div className="row g-2 mb-3">
                      <div className="col-7">
                        <label className="form-label small fw-bold text-secondary">
                          Día Ingreso
                        </label>
                        <input
                          type="date"
                          className="form-control"
                          value={diaDesde}
                          onChange={(e) => setDiaDesde(e.target.value)}
                          required
                        />
                      </div>
                      <div className="col-5">
                        <label className="form-label small fw-bold text-secondary">
                          Hora (:00)
                        </label>
                        <select
                          className="form-select"
                          value={horaDesde}
                          onChange={(e) => setHoraDesde(e.target.value)}
                          required
                        >
                          {HORAS_EN_PUNTO.map((h) => (
                            <option key={h} value={h}>
                              {h}:00 hs
                            </option>
                          ))}
                        </select>
                      </div>
                    </div>

                    <div className="row g-2 mb-3">
                      <div className="col-7">
                        <label className="form-label small fw-bold text-secondary">
                          Día Salida
                        </label>
                        <input
                          type="date"
                          className="form-control"
                          value={diaHasta}
                          onChange={(e) => setDiaHasta(e.target.value)}
                          disabled={Boolean(horasFijas)}
                          required
                        />
                      </div>
                      <div className="col-5">
                        <label className="form-label small fw-bold text-secondary">
                          Hora (:00)
                        </label>
                        <select
                          className="form-select"
                          value={horaHasta}
                          onChange={(e) => setHoraHasta(e.target.value)}
                          disabled={Boolean(horasFijas)}
                          required
                        >
                          {HORAS_EN_PUNTO.map((h) => (
                            <option key={h} value={h}>
                              {h}:00 hs
                            </option>
                          ))}
                        </select>
                      </div>
                      {horasFijas && (
                        <div className="col-12">
                          <div className="form-text">
                            Salida calculada automáticamente (+{horasFijas} hs) según modalidad.
                          </div>
                        </div>
                      )}
                    </div>

                    {/* Estado de disponibilidad en tiempo real */}
                    <div
                      className={`alert py-2 px-3 small fw-semibold rounded-3 mb-3 ${
                        estadoDisp.cargando
                          ? 'alert-secondary'
                          : estadoDisp.valido
                            ? 'alert-success'
                            : 'alert-warning'
                      }`}
                    >
                      {estadoDisp.cargando ? (
                        <>
                          <span className="spinner-border spinner-border-sm me-2" role="status" />
                          Verificando cupo disponible...
                        </>
                      ) : (
                        <>
                          <i
                            className={`bi ${
                              estadoDisp.valido
                                ? 'bi-check-circle-fill'
                                : 'bi-info-circle-fill'
                            } me-2`}
                          />
                          {estadoDisp.mensaje || 'Seleccioná horario para verificar cupo.'}
                        </>
                      )}
                    </div>

                    <button
                      type="submit"
                      className="btn btn-primary w-100 fw-bold py-2"
                      disabled={enviando || estadoDisp.cargando || !estadoDisp.valido}
                    >
                      {enviando ? (
                        <>
                          <span className="spinner-border spinner-border-sm me-2" role="status" />
                          Procesando reserva...
                        </>
                      ) : (
                        <>
                          <i className="bi bi-calendar-plus me-2" />
                          Confirmar Reserva
                        </>
                      )}
                    </button>
                  </form>
                )}
              </div>
            </div>
          </div>

          {/* Columna derecha: Pagos Pendientes + Historial de reservas */}
          <div className="col-lg-8">
            {pagosPendientes.length > 0 && (
              <div className="card card-modern border-start border-warning border-4 mb-4">
                <div className="card-header bg-white border-bottom py-3 rounded-top-4 d-flex justify-content-between align-items-center">
                  <h5 className="mb-0 fw-bold text-dark">
                    <i className="bi bi-wallet2 text-warning me-2" />
                    Pagos Pendientes
                  </h5>
                  <span className="badge bg-warning text-dark rounded-pill px-3">
                    {pagosPendientes.length}
                  </span>
                </div>
                <div className="card-body p-3 p-md-4">
                  <div className="d-flex flex-column gap-3">
                    {pagosPendientes.map((item) => (
                      <div
                        key={item.key}
                        className="d-flex flex-wrap justify-content-between align-items-center gap-3 p-3 rounded-3 bg-light border"
                      >
                        <div>
                          <div className="d-flex align-items-center gap-2 mb-1">
                            <span className={`badge ${item.badgeClase}`}>{item.tipoEtiqueta}</span>
                            <span className="fw-bold font-monospace text-dark">{item.patente}</span>
                            <span className="small text-muted">· {item.cochera}</span>
                          </div>
                          <div className="small text-muted">
                            Ingreso: {formatearFechaVisual(item.fechaDesde)} · Monto:{' '}
                            <strong className="text-dark fs-6">${item.monto}</strong>
                          </div>
                        </div>

                        <button
                          type="button"
                          className="btn btn-warning fw-bold text-dark px-3"
                          disabled={pagandoId === item.idPago}
                          onClick={() => handlePagarPendiente(item.idPago)}
                        >
                          {pagandoId === item.idPago ? (
                            <>
                              <span
                                className="spinner-border spinner-border-sm me-2"
                                role="status"
                              />
                              Redirigiendo...
                            </>
                          ) : (
                            <>
                              <i className="bi bi-credit-card-2-front me-2" />
                              Pagar ahora
                            </>
                          )}
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            )}

            <div className="card card-modern">
              <div className="card-header bg-white border-bottom py-3 rounded-top-4 d-flex justify-content-between align-items-center">
                <h5 className="mb-0 fw-bold text-dark">
                  <i className="bi bi-card-list text-primary me-2" />
                  Historial de Reservas
                </h5>
                <button
                  type="button"
                  className="btn btn-outline-secondary btn-sm"
                  onClick={cargarTodo}
                >
                  <i className="bi bi-arrow-clockwise me-1" />
                  Actualizar
                </button>
              </div>
              <div className="card-body p-0">
                {reservas.length === 0 ? (
                  <div className="p-5 text-center text-muted">
                    <i className="bi bi-calendar-x fs-1 d-block mb-2 opacity-50" />
                    <p className="mb-0">Aún no tenés reservas registradas.</p>
                  </div>
                ) : (
                  <div className="table-responsive">
                    <table className="table table-hover align-middle mb-0">
                      <thead className="table-light small text-muted">
                        <tr>
                          <th className="ps-3">Horario / Modalidad</th>
                          <th>Vehículo / Box</th>
                          <th>Pagos</th>
                          <th>Estado</th>
                          <th className="text-end pe-3">Acciones</th>
                        </tr>
                      </thead>
                      <tbody>
                        {reservas.map((r) => {
                          const rowKey = `${r.patente}|${r.idTipoEstadia}|${r.fechaDesde}`;
                          return (
                            <tr key={rowKey}>
                              <td className="ps-3 small">
                                <div className="fw-bold text-dark">
                                  {formatearFechaVisual(r.fechaDesde)}
                                </div>
                                <div className="text-muted">
                                  Hasta: {formatearFechaVisual(r.fechaHastaTentativa)}
                                </div>
                                <span className="badge bg-light text-secondary border mt-1">
                                  {r.tipoEstadia}
                                </span>
                              </td>

                              <td className="small">
                                <div className="fw-bold font-monospace">{r.patente}</div>
                                <div className="text-muted">
                                  {r.nombreCochera || `Cochera #${r.codigoCochera}`}
                                </div>
                                {r.codigoLugar && (
                                  <span className="badge bg-light text-dark border">
                                    Box #{r.codigoLugar}
                                  </span>
                                )}
                              </td>

                              <td className="small">
                                {r.montoSenia != null && (
                                  <div className="mb-1">
                                    <span className="text-muted">Seña: </span>
                                    <strong>${r.montoSenia}</strong>{' '}
                                    {r.estadoPagoSenia && (
                                      <span className={`badge ${badgeEstadoPago(r.estadoPagoSenia)}`}>
                                        {r.estadoPagoSenia}
                                      </span>
                                    )}
                                  </div>
                                )}
                                {r.montoSaldo != null && (
                                  <div>
                                    <span className="text-muted">Saldo: </span>
                                    <strong>${r.montoSaldo}</strong>{' '}
                                    {r.estadoPagoSaldo && (
                                      <span className={`badge ${badgeEstadoPago(r.estadoPagoSaldo)}`}>
                                        {r.estadoPagoSaldo}
                                      </span>
                                    )}
                                  </div>
                                )}
                              </td>

                              <td>
                                <span
                                  className={`badge rounded-pill ${badgeEstadoReserva(r.estado)}`}
                                >
                                  {r.estado}
                                </span>
                              </td>

                              <td className="text-end pe-3">
                                <div className="d-flex justify-content-end gap-1 flex-wrap">
                                  {(r.qrToken || r.codigoQrFirmado) && (
                                    <button
                                      type="button"
                                      className="btn btn-primary btn-sm fw-semibold"
                                      onClick={() => abrirPaseQr(r)}
                                    >
                                      <i className="bi bi-qr-code me-1" />
                                      Pase QR
                                    </button>
                                  )}
                                  {r.estado === 'PENDIENTE' && (
                                    <button
                                      type="button"
                                      className="btn btn-outline-danger btn-sm fw-semibold"
                                      disabled={cancelandoKey === rowKey}
                                      onClick={() => handleCancelarReserva(r)}
                                    >
                                      {cancelandoKey === rowKey ? (
                                        <span
                                          className="spinner-border spinner-border-sm"
                                          role="status"
                                        />
                                      ) : (
                                        <>
                                          <i className="bi bi-x-circle me-1" />
                                          Cancelar
                                        </>
                                      )}
                                    </button>
                                  )}
                                </div>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>
      )}

      <QrPassModal
        abierto={qrModal.abierto}
        onClose={() => setQrModal((prev) => ({ ...prev, abierto: false }))}
        titulo={`Pase QR Reserva · ${qrModal.patente}`}
        subtitulo={qrModal.detalle}
        codigoQr={qrModal.codigoQr}
        nombreArchivo={`Pase-QR-${qrModal.patente}.png`}
      />
    </div>
  );
}
