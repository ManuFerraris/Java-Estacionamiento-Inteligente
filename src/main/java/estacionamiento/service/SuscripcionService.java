package estacionamiento.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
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
        Usuario usuario = usuarioRepository.buscarPorNumero(numeroUsuario);
        if (usuario == null) throw new IllegalArgumentException("El usuario seleccionado no existe.");

        TipoPlan plan = tipoPlanRepository.buscarPorClave(codigoPlan);

        if (plan == null) {
            throw new IllegalArgumentException("El tipo de plan seleccionado no existe.");
        }

        if (plan.getFechaBaja() != null) {
            throw new IllegalArgumentException("No se puede asignar un plan que se encuentra dado de baja.");
        }

        // 1. Verificamos que el plan tenga un precio vigente antes de hacer cualquier cosa
        PrecioHistoricoTP precioVigente = precioRepository.obtenerPrecioVigente(codigoPlan);
        if (precioVigente == null) {
            throw new IllegalArgumentException("No se puede asignar el plan. Aún no tiene un precio configurado.");
        }

        Suscripcion activaActual = suscripcionRepository.buscarActivaPorUsuario(numeroUsuario);
        LocalDateTime ahora = LocalDateTime.now(clock);

        // 2. Cancelamos la suscripción anterior si es un Upgrade
        if (activaActual != null) {
            if (activaActual.getTipoPlan().getCodigo() == codigoPlan) {
                throw new IllegalArgumentException("El usuario ya posee este mismo plan activo.");
            }
            activaActual.setEstado(EstadoSuscripcion.CANCELADA);
            activaActual.setFechaHasta(ahora);
            suscripcionRepository.actualizar(activaActual);
        }

        // 3. Creamos y guardamos la nueva suscripción
        Suscripcion nuevaSuscripcion = new Suscripcion(plan, usuario, ahora, ahora.plusDays(30));
        nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
        suscripcionRepository.guardar(nuevaSuscripcion);
        
        // 4. FACTURACIÓN AUTOMÁTICA
        System.out.println("\n--- DEBUG SERVICE: INICIO CREACIÓN DE PAGO ---");
        System.out.println("Monto del precio vigente: " + precioVigente.getPrecio());
        PagoSuscripcion comprobante = new PagoSuscripcion(
            nuevaSuscripcion, 
            ahora,                      // fechaEmision
            null,                       // fechaPago (Aún no pagó)
            precioVigente.getPrecio(),  // Monto extraído del historial vigente
            TipoPago.A_DEFINIR,         // TipoPago nulo porque aún no va a la caja
            EstadoPago.PENDIENTE
        );
        
        System.out.println("Objeto Comprobante armado. ¿El tipoPago es nulo? " + (comprobante.getTipoPago() == null));
        System.out.println("Enviando al repositorio...");
        
        pagoRepository.guardar(comprobante);
        System.out.println("--- DEBUG SERVICE: FIN CREACIÓN DE PAGO ---\n");
        System.out.println("ID Generado en Base de Datos: " + comprobante.getId());
        System.out.println("Servicio: Suscripción creada y comprobante PENDIENTE generado automáticamente.");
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

                LocalDateTime nuevaFechaHasta = suscripcion.getFechaHasta().plusDays(DURACION_CICLO_DIAS);
                if (!nuevaFechaHasta.toLocalDate().isAfter(hoy)) {
                    nuevaFechaHasta = ahora.plusDays(DURACION_CICLO_DIAS);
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