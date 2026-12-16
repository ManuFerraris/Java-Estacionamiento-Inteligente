package estacionamiento.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO.TipoOperacionPlan;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.util.AppLogger;

public class SuscripcionService {

    public static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    public static final int DIAS_AVISO_PREVENTIVO = 3;
    public static final int DURACION_CICLO_DIAS = 30;
    public static final int DIAS_GRACIA_MORA = 5;

    private final SuscripcionRepository suscripcionRepository;
    private final UsuarioRepository usuarioRepository;
    private final TipoPlanRepository tipoPlanRepository;
    private final PrecioHistoricoTPRepository precioRepository;
    private final PagoSuscripcionRepository pagoRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public SuscripcionService(
    		SuscripcionRepository suscripcionRepository, 
    		UsuarioRepository usuarioRepository, 
    		TipoPlanRepository tipoPlanRepository,
    		PrecioHistoricoTPRepository precioRepository,
            PagoSuscripcionRepository pagoRepository) {
        this(
            suscripcionRepository,
            usuarioRepository,
            tipoPlanRepository,
            precioRepository,
            pagoRepository,
            new NotificacionService(),
            Clock.system(ZONA_ARGENTINA)
        );
    }

    public SuscripcionService(
            SuscripcionRepository suscripcionRepository,
            UsuarioRepository usuarioRepository,
            TipoPlanRepository tipoPlanRepository,
            PrecioHistoricoTPRepository precioRepository,
            PagoSuscripcionRepository pagoRepository,
            NotificacionService notificacionService,
            Clock clock) {
        this.suscripcionRepository = suscripcionRepository;
        this.usuarioRepository = usuarioRepository;
        this.tipoPlanRepository = tipoPlanRepository;
        this.precioRepository = precioRepository;
        this.pagoRepository = pagoRepository;
        this.notificacionService = (notificacionService != null) ? notificacionService : new NotificacionService();
        this.clock = (clock != null) ? clock : Clock.system(ZONA_ARGENTINA);
    }

    public void registrarOActualizarSuscripcion(int numeroUsuario, int codigoPlan) {
        cambiarOContratarPlan(numeroUsuario, codigoPlan);
    }

    /**
     * Calcula el monto prorrateado exacto con BigDecimal (HALF_UP, escala 2)
     * para un upgrade en curso: (precioDestino - precioActual) * diasRestantes / 30.
     */
    public BigDecimal calcularMontoProrrateado(BigDecimal precioActual, BigDecimal precioDestino, long diasRestantes) {
        if (precioActual == null || precioDestino == null) {
            throw new IllegalArgumentException("Los precios para calcular el prorrateo son obligatorios.");
        }
        long diasAcotados = Math.max(0L, Math.min(DURACION_CICLO_DIAS, diasRestantes));
        BigDecimal diferenciaMensual = precioDestino.subtract(precioActual);

        if (diferenciaMensual.compareTo(BigDecimal.ZERO) <= 0 || diasAcotados == 0L) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return diferenciaMensual
                .multiply(BigDecimal.valueOf(diasAcotados))
                .divide(BigDecimal.valueOf(DURACION_CICLO_DIAS), 2, RoundingMode.HALF_UP);
    }

    /**
     * Gestiona alta inicial, Upgrade inmediato (con prorrateo BigDecimal), cambio lateral
     * (igual tarifa sin cargo extra) y Downgrade diferido para el próximo ciclo.
     */
    public ResultadoCambioPlanDTO cambiarOContratarPlan(int numeroUsuario, int codigoPlanDestino) {
        Usuario usuario = usuarioRepository.buscarPorNumero(numeroUsuario);
        if (usuario == null) {
            throw new IllegalArgumentException("El usuario seleccionado no existe.");
        }

        TipoPlan planDestino = tipoPlanRepository.buscarPorClave(codigoPlanDestino);
        if (planDestino == null) {
            throw new IllegalArgumentException("El tipo de plan seleccionado no existe.");
        }
        if (planDestino.getFechaBaja() != null) {
            throw new IllegalArgumentException("No se puede asignar un plan que se encuentra dado de baja.");
        }

        PrecioHistoricoTP precioDestinoObj = precioRepository.obtenerPrecioVigente(codigoPlanDestino);
        if (precioDestinoObj == null || precioDestinoObj.getPrecio() == null) {
            throw new IllegalArgumentException("No se puede asignar el plan. Aún no tiene un precio configurado.");
        }
        BigDecimal precioDestino = precioDestinoObj.getPrecio();

        Suscripcion activaActual = suscripcionRepository.buscarActivaPorUsuario(numeroUsuario);
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();

        // 1. Caso Alta Nueva (sin suscripción activa previa)
        if (activaActual == null) {
            Suscripcion nuevaSuscripcion = new Suscripcion(
                planDestino, usuario, ahora, ahora.plusDays(DURACION_CICLO_DIAS)
            );
            nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
            suscripcionRepository.guardar(nuevaSuscripcion);

            PagoSuscripcion comprobante = new PagoSuscripcion(
                nuevaSuscripcion,
                ahora,
                null,
                precioDestino,
                TipoPago.A_DEFINIR,
                EstadoPago.PENDIENTE
            );
            pagoRepository.guardar(comprobante);

            return new ResultadoCambioPlanDTO(
                TipoOperacionPlan.ALTA_NUEVA,
                planDestino.getNombre(),
                precioDestino,
                DURACION_CICLO_DIAS,
                hoy,
                "¡Plan " + planDestino.getNombre() + " contratado con éxito! Se generó una factura pendiente por $" + precioDestino + "."
            );
        }

        // 2. Validaciones para cambio de plan sobre una suscripción ACTIVA
        if (activaActual.getTipoPlan().getCodigo().equals(planDestino.getCodigo())) {
            throw new IllegalArgumentException("El usuario ya posee este mismo plan activo.");
        }

        List<PagoSuscripcion> pendientes = pagoRepository.buscarPorSuscripcionYEstado(
            activaActual.getId(), EstadoPago.PENDIENTE
        );
        if (pendientes != null && !pendientes.isEmpty()) {
            throw new IllegalArgumentException(
                "No se puede cambiar de plan mientras exista una factura pendiente de pago en el ciclo actual. Abonala primero."
            );
        }

        List<PagoSuscripcion> vencidos = pagoRepository.buscarPorSuscripcionYEstado(
            activaActual.getId(), EstadoPago.VENCIDO
        );
        if (vencidos != null && !vencidos.isEmpty()) {
            throw new IllegalArgumentException(
                "No se puede cambiar de plan porque tu suscripción registra un comprobante vencido impago. Regularizá tu deuda primero."
            );
        }

        PrecioHistoricoTP precioActualObj = precioRepository.obtenerPrecioVigente(
            activaActual.getTipoPlan().getCodigo()
        );
        if (precioActualObj == null || precioActualObj.getPrecio() == null) {
            throw new IllegalArgumentException("No existe un precio vigente configurado para el plan actual.");
        }
        BigDecimal precioActual = precioActualObj.getPrecio();

        int comparacionPrecio = precioDestino.compareTo(precioActual);

        // 3. DOWNGRADE (Plan destino de menor valor -> diferido al próximo ciclo)
        if (comparacionPrecio < 0) {
            if (activaActual.getTipoPlanSiguiente() != null
                    && activaActual.getTipoPlanSiguiente().getCodigo().equals(planDestino.getCodigo())) {
                throw new IllegalArgumentException(
                    "Ya tenés programado el cambio al plan " + planDestino.getNombre() + " para el próximo ciclo."
                );
            }

            activaActual.setTipoPlanSiguiente(planDestino);
            suscripcionRepository.actualizar(activaActual);
            notificacionService.enviarAvisoDowngradeProgramado(activaActual, planDestino);

            LocalDate fechaEfectiva = (activaActual.getFechaHasta() != null)
                    ? activaActual.getFechaHasta().toLocalDate()
                    : hoy;

            return new ResultadoCambioPlanDTO(
                TipoOperacionPlan.DOWNGRADE_PROGRAMADO,
                planDestino.getNombre(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                0L,
                fechaEfectiva,
                "Cambio al plan " + planDestino.getNombre() + " programado para el " + fechaEfectiva
                    + ". Seguirás disfrutando " + activaActual.getTipoPlan().getNombre() + " hasta el fin del ciclo actual sin cargos adicionales."
            );
        }

        // 4. UPGRADE (comparacionPrecio > 0) o CAMBIO LATERAL (comparacionPrecio == 0)
        // Se aplica de forma inmediata respetando la PK compuesta y el fechaHasta original del ciclo.
        LocalDateTime fechaHastaOriginal = (activaActual.getFechaHasta() != null
                && !activaActual.getFechaHasta().toLocalDate().isBefore(hoy))
                ? activaActual.getFechaHasta()
                : ahora.plusDays(DURACION_CICLO_DIAS);

        long diasRestantes = Math.max(
            0L,
            Math.min(DURACION_CICLO_DIAS, ChronoUnit.DAYS.between(hoy, fechaHastaOriginal.toLocalDate()))
        );

        BigDecimal montoProrrateado = (comparacionPrecio > 0)
                ? calcularMontoProrrateado(precioActual, precioDestino, diasRestantes)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String nombrePlanAnterior = activaActual.getTipoPlan().getNombre();

        // Cerramos la suscripción anterior preservando todos sus PagoSuscripcion históricos
        activaActual.setEstado(EstadoSuscripcion.CANCELADA);
        activaActual.setFechaHasta(ahora);
        activaActual.setTipoPlanSiguiente(null);
        suscripcionRepository.actualizar(activaActual);

        // Creamos la nueva suscripción ACTIVA con el nuevo código de plan conservando fechaHasta original
        Suscripcion nuevaSuscripcion = new Suscripcion(planDestino, usuario, ahora, fechaHastaOriginal);
        nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
        nuevaSuscripcion.setTipoPlanSiguiente(null);
        suscripcionRepository.guardar(nuevaSuscripcion);

        if (montoProrrateado.compareTo(BigDecimal.ZERO) > 0) {
            PagoSuscripcion comprobanteProrrateo = new PagoSuscripcion(
                nuevaSuscripcion,
                ahora,
                null,
                montoProrrateado,
                TipoPago.A_DEFINIR,
                EstadoPago.PENDIENTE
            );
            pagoRepository.guardar(comprobanteProrrateo);
        }

        notificacionService.enviarAvisoUpgradeSuscripcion(
            nuevaSuscripcion, nombrePlanAnterior, montoProrrateado, diasRestantes
        );

        if (comparacionPrecio == 0) {
            return new ResultadoCambioPlanDTO(
                TipoOperacionPlan.CAMBIO_LATERAL,
                planDestino.getNombre(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                diasRestantes,
                hoy,
                "Cambio al plan " + planDestino.getNombre() + " aplicado de inmediato sin cargo adicional (misma tarifa mensual)."
            );
        }

        String mensajeUpgrade = (montoProrrateado.compareTo(BigDecimal.ZERO) > 0)
                ? "¡Upgrade al plan " + planDestino.getNombre() + " aplicado! Se generó un comprobante prorrateado de $"
                    + montoProrrateado + " por los " + diasRestantes + " día(s) restantes del ciclo."
                : "¡Upgrade al plan " + planDestino.getNombre() + " aplicado de inmediato! Sin cargo prorrateado en el cierre del ciclo actual.";

        return new ResultadoCambioPlanDTO(
            TipoOperacionPlan.UPGRADE_INMEDIATO,
            planDestino.getNombre(),
            montoProrrateado,
            diasRestantes,
            hoy,
            mensajeUpgrade
        );
    }

    public void cancelarDowngradeProgramado(int numeroUsuario) {
        Suscripcion activa = suscripcionRepository.buscarActivaPorUsuario(numeroUsuario);
        if (activa == null) {
            throw new IllegalArgumentException("El usuario no posee una suscripción activa.");
        }
        if (activa.getTipoPlanSiguiente() == null) {
            throw new IllegalArgumentException("No existe ningún cambio de plan programado para cancelar.");
        }
        activa.setTipoPlanSiguiente(null);
        suscripcionRepository.actualizar(activa);
    }

    public Map<Integer, BigDecimal> obtenerPreciosVigentesPorPlan() {
        Map<Integer, BigDecimal> mapa = new HashMap<>();
        List<TipoPlan> planes = tipoPlanRepository.obtenerTodos();
        if (planes == null) {
            return mapa;
        }
        for (TipoPlan plan : planes) {
            if (plan != null && plan.getCodigo() != null && plan.getFechaBaja() == null) {
                PrecioHistoricoTP vigente = precioRepository.obtenerPrecioVigente(plan.getCodigo());
                if (vigente != null && vigente.getPrecio() != null) {
                    mapa.put(plan.getCodigo(), vigente.getPrecio());
                }
            }
        }
        return mapa;
    }

    public void cancelarSuscripcionManual(int numeroUsuario, int codigoPlan, LocalDateTime fechaDesde) {
        SuscripcionId id = new SuscripcionId(numeroUsuario, codigoPlan, fechaDesde);
        Suscripcion suscripcion = suscripcionRepository.buscarPorClave(id);

        if (suscripcion == null) {
            throw new IllegalArgumentException("La suscripción no existe.");
        }
        
        if (suscripcion.getEstado() == EstadoSuscripcion.CANCELADA) {
            throw new IllegalArgumentException("Esta suscripción ya se encuentra cancelada.");
        }

        suscripcion.setEstado(EstadoSuscripcion.CANCELADA);
        suscripcion.setFechaHasta(LocalDateTime.now(clock)); // Cortamos la vigencia hoy
        
        suscripcionRepository.actualizar(suscripcion);
    }

    /**
     * Orquestador del proceso batch diario de suscripciones y facturación.
     * Ejecuta las 3 pasadas idempotentes en orden seguro:
     * 1) Control de mora (> 5 días sin pago -> VENCIDA)
     * 2) Renovación y emisión de factura del siguiente ciclo (+30 días)
     * 3) Aviso preventivo (1 a 3 días antes del vencimiento del ciclo)
     */
    public ResultadoBatchSuscripcionesDTO ejecutarProcesoBatchDiario() {
        ResultadoBatchSuscripcionesDTO resultado = new ResultadoBatchSuscripcionesDTO();
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDate hoy = ahora.toLocalDate();

        procesarControlDeMora(hoy, resultado);
        procesarRenovacionesYFacturacion(ahora, hoy, resultado);
        procesarAvisosPreventivosVencimiento(hoy, resultado);

        return resultado;
    }

    private void procesarControlDeMora(LocalDate hoy, ResultadoBatchSuscripcionesDTO resultado) {
        List<Suscripcion> activas = suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA);
        if (activas == null) {
            return;
        }

        for (Suscripcion suscripcion : activas) {
            try {
                if (suscripcion == null || suscripcion.getEstado() != EstadoSuscripcion.ACTIVA) {
                    continue;
                }

                List<PagoSuscripcion> pendientes = pagoRepository.buscarPorSuscripcionYEstado(
                    suscripcion.getId(), EstadoPago.PENDIENTE
                );
                if (pendientes == null || pendientes.isEmpty()) {
                    continue;
                }

                List<PagoSuscripcion> comprobantesVencidos = new ArrayList<>();
                for (PagoSuscripcion pago : pendientes) {
                    if (pago.getFechaHoraEmision() != null
                            && hoy.isAfter(pago.getFechaHoraEmision().toLocalDate().plusDays(DIAS_GRACIA_MORA))) {
                        comprobantesVencidos.add(pago);
                    }
                }

                if (!comprobantesVencidos.isEmpty()) {
                    for (PagoSuscripcion pagoVencido : comprobantesVencidos) {
                        pagoVencido.setEstado(EstadoPago.VENCIDO);
                        pagoRepository.actualizar(pagoVencido);
                    }

                    suscripcion.setEstado(EstadoSuscripcion.VENCIDA);
                    suscripcionRepository.actualizar(suscripcion);
                    notificacionService.enviarAvisoSuscripcionVencida(suscripcion, comprobantesVencidos.get(0));
                    resultado.incrementarSuscripcionesVencidasPorMora();
                }
            } catch (Exception e) {
                AppLogger.error("Error en control de mora de suscripción: " + describirSuscripcion(suscripcion), e);
                resultado.incrementarErrores();
            }
        }
    }

    private void procesarRenovacionesYFacturacion(
            LocalDateTime ahora,
            LocalDate hoy,
            ResultadoBatchSuscripcionesDTO resultado) {
        List<Suscripcion> activas = suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA);
        if (activas == null) {
            return;
        }

        for (Suscripcion suscripcion : activas) {
            try {
                if (suscripcion == null
                        || suscripcion.getEstado() != EstadoSuscripcion.ACTIVA
                        || suscripcion.getFechaHasta() == null) {
                    continue;
                }

                LocalDate fechaFinCiclo = suscripcion.getFechaHasta().toLocalDate();
                if (fechaFinCiclo.isAfter(hoy)) {
                    continue;
                }

                // Guarda de idempotencia 1: no emitir si ya existe un comprobante PENDIENTE en curso
                List<PagoSuscripcion> pendientes = pagoRepository.buscarPorSuscripcionYEstado(
                    suscripcion.getId(), EstadoPago.PENDIENTE
                );
                if (pendientes != null && !pendientes.isEmpty()) {
                    continue;
                }

                // Guarda de idempotencia 2: no emitir si ya se facturó un comprobante para este ciclo
                LocalDateTime inicioVentanaCiclo = fechaFinCiclo.atStartOfDay();
                if (pagoRepository.existeComprobanteEmitidoDesde(suscripcion.getId(), inicioVentanaCiclo)) {
                    continue;
                }

                TipoPlan planSiguiente = suscripcion.getTipoPlanSiguiente();
                LocalDateTime nuevaFechaHasta = suscripcion.getFechaHasta().plusDays(DURACION_CICLO_DIAS);
                if (!nuevaFechaHasta.toLocalDate().isAfter(hoy)) {
                    nuevaFechaHasta = ahora.plusDays(DURACION_CICLO_DIAS);
                }

                // Caso A: Existe un Downgrade programado -> transición a nueva Suscripcion respetando PK compuesta
                if (planSiguiente != null) {
                    if (planSiguiente.getFechaBaja() != null) {
                        AppLogger.error(
                            "No se pudo aplicar downgrade programado para " + describirSuscripcion(suscripcion)
                                + ": plan destino #" + planSiguiente.getCodigo() + " dado de baja.",
                            new IllegalStateException("Plan destino dado de baja")
                        );
                        resultado.incrementarErrores();
                        continue;
                    }

                    PrecioHistoricoTP precioSiguiente = precioRepository.obtenerPrecioVigente(planSiguiente.getCodigo());
                    if (precioSiguiente == null || precioSiguiente.getPrecio() == null) {
                        AppLogger.error(
                            "No se pudo aplicar downgrade programado para " + describirSuscripcion(suscripcion)
                                + ": plan destino #" + planSiguiente.getCodigo() + " sin precio vigente.",
                            new IllegalStateException("PrecioHistoricoTP vigente inexistente")
                        );
                        resultado.incrementarErrores();
                        continue;
                    }

                    // Cerramos la suscripción del ciclo terminado limpiando tipoPlanSiguiente
                    suscripcion.setEstado(EstadoSuscripcion.CANCELADA);
                    suscripcion.setTipoPlanSiguiente(null);
                    suscripcionRepository.actualizar(suscripcion);

                    // Creamos la nueva suscripción ACTIVA con el plan de downgrade por 30 días
                    Suscripcion nuevaSuscripcion = new Suscripcion(
                        planSiguiente, suscripcion.getUsuario(), ahora, nuevaFechaHasta
                    );
                    nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
                    nuevaSuscripcion.setTipoPlanSiguiente(null);
                    suscripcionRepository.guardar(nuevaSuscripcion);

                    PagoSuscripcion nuevoComprobante = new PagoSuscripcion(
                        nuevaSuscripcion,
                        ahora,
                        null,
                        precioSiguiente.getPrecio(),
                        TipoPago.A_DEFINIR,
                        EstadoPago.PENDIENTE
                    );
                    pagoRepository.guardar(nuevoComprobante);

                    notificacionService.enviarAvisoNuevaFacturaSuscripcion(nuevaSuscripcion, nuevoComprobante);
                    resultado.incrementarSuscripcionesRenovadas();
                    continue;
                }

                // Caso B: Renovación normal sobre el mismo plan
                PrecioHistoricoTP precioVigente = precioRepository.obtenerPrecioVigente(
                    suscripcion.getTipoPlan().getCodigo()
                );
                if (precioVigente == null || precioVigente.getPrecio() == null) {
                    AppLogger.error(
                        "No se pudo renovar " + describirSuscripcion(suscripcion) + ": sin precio vigente.",
                        new IllegalStateException("PrecioHistoricoTP vigente inexistente")
                    );
                    resultado.incrementarErrores();
                    continue;
                }

                PagoSuscripcion nuevoComprobante = new PagoSuscripcion(
                    suscripcion,
                    ahora,
                    null,
                    precioVigente.getPrecio(),
                    TipoPago.A_DEFINIR,
                    EstadoPago.PENDIENTE
                );
                pagoRepository.guardar(nuevoComprobante);

                suscripcion.setFechaHasta(nuevaFechaHasta);
                suscripcionRepository.actualizar(suscripcion);

                notificacionService.enviarAvisoNuevaFacturaSuscripcion(suscripcion, nuevoComprobante);
                resultado.incrementarSuscripcionesRenovadas();

            } catch (Exception e) {
                AppLogger.error("Error en renovación de suscripción: " + describirSuscripcion(suscripcion), e);
                resultado.incrementarErrores();
            }
        }
    }

    private void procesarAvisosPreventivosVencimiento(LocalDate hoy, ResultadoBatchSuscripcionesDTO resultado) {
        List<Suscripcion> activas = suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA);
        if (activas == null) {
            return;
        }

        for (Suscripcion suscripcion : activas) {
            try {
                if (suscripcion == null
                        || suscripcion.getEstado() != EstadoSuscripcion.ACTIVA
                        || suscripcion.getFechaHasta() == null) {
                    continue;
                }

                LocalDate fechaFinCiclo = suscripcion.getFechaHasta().toLocalDate();
                long diasRestantes = ChronoUnit.DAYS.between(hoy, fechaFinCiclo);

                if (diasRestantes < 1 || diasRestantes > DIAS_AVISO_PREVENTIVO) {
                    continue;
                }

                // Guarda de idempotencia: solo 1 aviso por cada fecha de fin de ciclo
                if (fechaFinCiclo.equals(suscripcion.getUltimoAvisoCicloHasta())) {
                    continue;
                }

                suscripcion.setUltimoAvisoCicloHasta(fechaFinCiclo);
                suscripcionRepository.actualizar(suscripcion);

                notificacionService.enviarAvisoVencimientoProximoSuscripcion(suscripcion, diasRestantes);
                resultado.incrementarAvisosPreventivos();

            } catch (Exception e) {
                AppLogger.error("Error en aviso preventivo de suscripción: " + describirSuscripcion(suscripcion), e);
                resultado.incrementarErrores();
            }
        }
    }

    private String describirSuscripcion(Suscripcion s) {
        if (s == null || s.getId() == null) {
            return "[suscripción nula]";
        }
        return "[usuario=" + s.getId().getNumero() + ", plan=" + s.getId().getCodigo() + "]";
    }

    public List<Suscripcion> obtenerTodas() {
        return suscripcionRepository.obtenerTodas();
    }
    
    public Suscripcion obtenerActivaPorUsuario(int numeroUsuario) {
        return suscripcionRepository.buscarActivaPorUsuario(numeroUsuario);
    }
    
    public List<PadronMorosidadDTO> obtenerPadronMorosidad(String filtroSuscripcion, String filtroPago) {
        EstadoSuscripcion estadoSub = null;
        EstadoPago estadoPago = null;
        boolean soloSinPagos = false;

        if (filtroSuscripcion != null && !filtroSuscripcion.trim().isEmpty()) {
            try {
                estadoSub = EstadoSuscripcion.valueOf(filtroSuscripcion.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Estado de suscripción no válido: " + filtroSuscripcion);
            }
        }

        if (filtroPago != null && !filtroPago.trim().isEmpty()) {
            String limpio = filtroPago.trim().toUpperCase();
            if ("SIN_PAGOS".equals(limpio)) {
                soloSinPagos = true;
            } else {
                try {
                    estadoPago = EstadoPago.valueOf(limpio);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Estado de pago no válido: " + filtroPago);
                }
            }
        }

        return suscripcionRepository.filtrarPadronMorosidad(estadoSub, estadoPago, soloSinPagos);
    }
}