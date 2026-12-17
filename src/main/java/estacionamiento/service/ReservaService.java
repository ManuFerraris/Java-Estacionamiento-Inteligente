package estacionamiento.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.PoliticaReservaPlanDTO;
import estacionamiento.dto.ResultadoCancelacionDTO;
import estacionamiento.dto.SalidaDTO;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.PrecioHistoricoTVRepository;
import java.time.temporal.ChronoUnit;

public class ReservaService {

    public static final ZoneId ZONA_ARGENTINA = ZoneId.of("America/Argentina/Buenos_Aires");
    public static final int DIAS_ANTICIPACION_SIN_PLAN = 2; // 48 horas
    public static final int DIAS_ANTICIPACION_BASICO_DEFAULT = 7;
    public static final int DIAS_ANTICIPACION_SUPERIOR_DEFAULT = 30;
    public static final int HORAS_ANTICIPACION_REEMBOLSO = 24;

	private final ReservaRepository reservaRepository;
    private final LugarRepository lugarRepository;
    private final VehiculoRepository vehiculoRepository;
    private final UsuarioRepository usuarioRepository;
    private final TipoEstadiaRepository tipoEstadiaRepository;
    private final PrecioHistoricoTVRepository precioRepository;
    private final SuscripcionService suscripcionService;
    private final PagoRepository pagoRepository;
    private final PagoService pagoService;
    private final CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;
    private final Clock clock;
    private NotificacionService notificacionService = new NotificacionService();
    private static final ConcurrentHashMap<Integer, Object> LOCKS_COCHERA = new ConcurrentHashMap<>();
 
    public ReservaService(
    		ReservaRepository reservaRepository, 
            LugarRepository lugarRepository,
            VehiculoRepository vehiculoRepository,
            UsuarioRepository usuarioRepository,
            TipoEstadiaRepository tipoEstadiaRepository,
            PrecioHistoricoTVRepository precioRepository,
            SuscripcionService suscripcionService,
            PagoRepository pagoRepository,
            NotificacionService notificacionService,
            CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository) {
        this(
            reservaRepository,
            lugarRepository,
            vehiculoRepository,
            usuarioRepository,
            tipoEstadiaRepository,
            precioRepository,
            suscripcionService,
            pagoRepository,
            notificacionService,
            cocheraTipoEstadiaRepository,
            Clock.system(ZONA_ARGENTINA)
        );
    }

    public ReservaService(
            ReservaRepository reservaRepository,
            LugarRepository lugarRepository,
            VehiculoRepository vehiculoRepository,
            UsuarioRepository usuarioRepository,
            TipoEstadiaRepository tipoEstadiaRepository,
            PrecioHistoricoTVRepository precioRepository,
            SuscripcionService suscripcionService,
            PagoRepository pagoRepository,
            NotificacionService notificacionService,
            CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository,
            Clock clock) {
    	this.reservaRepository = reservaRepository;
        this.lugarRepository = lugarRepository;
        this.vehiculoRepository = vehiculoRepository;
        this.usuarioRepository = usuarioRepository;
        this.tipoEstadiaRepository = tipoEstadiaRepository;
        this.precioRepository = precioRepository;
        this.suscripcionService = suscripcionService;
        this.pagoRepository = pagoRepository;
        this.pagoService = new PagoService(pagoRepository);
        this.notificacionService = (notificacionService != null) ? notificacionService : new NotificacionService();
        this.cocheraTipoEstadiaRepository = cocheraTipoEstadiaRepository;
        this.clock = (clock != null) ? clock : Clock.system(ZONA_ARGENTINA);
    }

    public PoliticaReservaPlanDTO obtenerPoliticaReservaParaUsuario(Integer numeroUsuario) {
        Suscripcion activa = (numeroUsuario != null && suscripcionService != null)
                ? suscripcionService.obtenerActivaPorUsuario(numeroUsuario)
                : null;
        return resolverPoliticaDesdeSuscripcion(activa);
    }

    private PoliticaReservaPlanDTO resolverPoliticaDesdeSuscripcion(Suscripcion suscripcionActiva) {
        if (suscripcionActiva == null || suscripcionActiva.getTipoPlan() == null) {
            return new PoliticaReservaPlanDTO(
                false,
                "Sin suscripción",
                0,
                DIAS_ANTICIPACION_SIN_PLAN,
                false
            );
        }

        TipoPlan plan = suscripcionActiva.getTipoPlan();
        String nombrePlan = (plan.getNombre() != null) ? plan.getNombre() : "Suscripción";
        String nombreUpper = nombrePlan.toUpperCase();

        int porcentajeDescuento;
        if (plan.getPorcentajeDescuento() != null) {
            porcentajeDescuento = Math.max(0, Math.min(100, plan.getPorcentajeDescuento()));
        } else if (nombreUpper.contains("PREMIUM")) {
            porcentajeDescuento = 100;
        } else if (nombreUpper.contains("MEDIUM") || nombreUpper.contains("INTERMED")) {
            porcentajeDescuento = 20;
        } else if (nombreUpper.contains("BASIC") || nombreUpper.contains("BÁSIC")) {
            porcentajeDescuento = 10;
        } else {
            porcentajeDescuento = 0;
        }

        int diasAnticipacionMax;
        if (plan.getDiasAnticipacionMax() != null && plan.getDiasAnticipacionMax() > 0) {
            diasAnticipacionMax = plan.getDiasAnticipacionMax();
        } else if (nombreUpper.contains("PREMIUM") || nombreUpper.contains("MEDIUM") || nombreUpper.contains("INTERMED")) {
            diasAnticipacionMax = DIAS_ANTICIPACION_SUPERIOR_DEFAULT;
        } else {
            diasAnticipacionMax = DIAS_ANTICIPACION_BASICO_DEFAULT;
        }

        boolean reembolso24h = (plan.getReembolsoCancelacion24h() != null)
                ? plan.getReembolsoCancelacion24h()
                : true;

        return new PoliticaReservaPlanDTO(
            true,
            nombrePlan,
            porcentajeDescuento,
            diasAnticipacionMax,
            reembolso24h
        );
    }

    public void validarVentanaAnticipacion(Integer numeroUsuario, LocalDateTime fechaDesde) {
        PoliticaReservaPlanDTO politica = obtenerPoliticaReservaParaUsuario(numeroUsuario);
        validarVentanaAnticipacion(politica, fechaDesde);
    }

    private void validarVentanaAnticipacion(PoliticaReservaPlanDTO politica, LocalDateTime fechaDesde) {
        if (fechaDesde == null) {
            throw new IllegalArgumentException("La fecha de ingreso es obligatoria.");
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        LocalDateTime limiteMaximo = ahora.plusHours(politica.getHorasAnticipacionMax());

        if (fechaDesde.isAfter(limiteMaximo)) {
            if (!politica.isTieneSuscripcionActiva()) {
                throw new IllegalArgumentException(
                    "Los clientes sin suscripción pueden reservar con hasta 48 horas (2 días) de anticipación. " +
                    "Contratá un Plan Básico (hasta 7 días) o Medium/Premium (hasta 30 días)."
                );
            }
            throw new IllegalArgumentException(
                "Tu plan " + politica.getNombrePlan() + " permite reservar con hasta " +
                politica.getDiasAnticipacionMax() + " días de anticipación."
            );
        }
    }
    
    private void validarRangoFechas(LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
        if (fechaDesde == null || fechaHasta == null) {
            throw new IllegalArgumentException("Las fechas de ingreso y salida son obligatorias.");
        }
        if (!fechaHasta.isAfter(fechaDesde)) {
            throw new IllegalArgumentException("La fecha y hora de salida debe ser posterior a la de ingreso.");
        }
    }

    public boolean esModalidadHabilitadaEnCochera(int idCochera, int idTipoEstadia) {
        CocheraTipoEstadia config = cocheraTipoEstadiaRepository.buscarPorClave(idCochera, idTipoEstadia);
        return config != null && config.getCupo() > 0;
    }

    public long consultarDisponibilidad(int idCochera, int idTipoEstadia, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
        validarRangoFechas(fechaDesde, fechaHasta);

        // 1. Validación comercial: cupo configurado para esta cochera + tipo de estadía
        CocheraTipoEstadia config = cocheraTipoEstadiaRepository.buscarPorClave(idCochera, idTipoEstadia);
        if (config == null || config.getCupo() <= 0) {
            return 0L;
        }

        long reservasSolapadasModalidad = reservaRepository.contarReservasSolapadasPorCocheraYTipoEstadia(
            idCochera, idTipoEstadia, fechaDesde, fechaHasta
        );
        long cupoComercialDisponible = Math.max(0L, config.getCupo() - reservasSolapadasModalidad);
        if (cupoComercialDisponible == 0L) {
            return 0L;
        }

        // 2. Validación física: lugares físicos libres en la cochera para el mismo rango
        long lugaresFisicosLibres = lugarRepository.contarLugaresLibres(idCochera, fechaDesde, fechaHasta);

        return Math.min(cupoComercialDisponible, lugaresFisicosLibres);
    }
    
    public Reserva generarReserva(String patente, Integer numeroUsuario, Integer idCochera, Integer idTipoEstadia, LocalDateTime fechaDesde, LocalDateTime fechaHastaTentativa) {
        
    	validarRangoFechas(fechaDesde, fechaHastaTentativa);
    	
    	if (fechaDesde.getMinute() != 0 || fechaHastaTentativa.getMinute() != 0) {
            throw new IllegalArgumentException("Los horarios de reserva deben ser en bloques exactos de 1 hora (ej. 15:00, 16:00).");
        }
    	
    	TipoEstadia tipoEstadia = tipoEstadiaRepository.buscarPorNumero(idTipoEstadia);
        if (tipoEstadia == null) {
            throw new IllegalArgumentException("El tipo de estadía seleccionado no es válido.");
        }
        
        // Validaciones faltantes de duración según Tipo de Estadía
        String descTipo = tipoEstadia.getDescripcion().toLowerCase();
        long horasSolicitadas = ChronoUnit.HOURS.between(fechaDesde, fechaHastaTentativa);

        if (descTipo.contains("media") || descTipo.contains("12")) {
            if (horasSolicitadas != 12) {
                throw new IllegalArgumentException("Para Media Estadía, la duración debe ser exactamente de 12 horas.");
            }
        } else if (descTipo.contains("completa") || descTipo.contains("24")) {
            if (horasSolicitadas != 24) {
                throw new IllegalArgumentException("Para Estadía Completa, la duración debe ser exactamente de 24 horas.");
            }
        } else {
            // Caso "Por Hora"
            if (horasSolicitadas < 1) {
                throw new IllegalArgumentException("La reserva por hora debe ser de al menos 1 hora.");
            }
        }

        Vehiculo vehiculo = vehiculoRepository.buscarPorPatente(patente);
        if (vehiculo == null) {
        	throw new IllegalArgumentException( "El vehículo no se encuentra registrado.");
        }

        // Validación anti-IDOR (SEC-04): el vehículo debe pertenecer al cliente autenticado
        if (vehiculo.getUsuario() == null
                || vehiculo.getUsuario().getNumero() == null
                || !vehiculo.getUsuario().getNumero().equals(numeroUsuario)) {
            throw new IllegalArgumentException("El vehículo seleccionado no pertenece a tu cuenta.");
        }

        Usuario usuario = usuarioRepository.buscarPorNumero(numeroUsuario);
        if (usuario == null) {
            throw new IllegalArgumentException("El usuario no existe.");
        }

        // Validación de ventana máxima de anticipación según suscripción activa
        PoliticaReservaPlanDTO politicaPlan = obtenerPoliticaReservaParaUsuario(numeroUsuario);
        validarVentanaAnticipacion(politicaPlan, fechaDesde);

        BigDecimal montoFinal = calcularMontoConBeneficios(politicaPlan, vehiculo);

        ReservaId id = new ReservaId(patente, numeroUsuario, idTipoEstadia, fechaDesde);
        Reserva nuevaReserva;

        // Sección crítica por cochera: doble validación (cupo comercial + lugar físico) y persistencia inicial
        Object lockCochera = LOCKS_COCHERA.computeIfAbsent(idCochera, k -> new Object());
        synchronized (lockCochera) {
            // 1. Validación de cupo comercial por cochera + tipo de estadía
            CocheraTipoEstadia config = cocheraTipoEstadiaRepository.buscarPorClave(idCochera, idTipoEstadia);
            if (config == null || config.getCupo() <= 0) {
                throw new IllegalArgumentException(
                    "La cochera seleccionada no tiene habilitada la modalidad '" + tipoEstadia.getDescripcion() + "'."
                );
            }

            long reservasSolapadasModalidad = reservaRepository.contarReservasSolapadasPorCocheraYTipoEstadia(
                idCochera, idTipoEstadia, fechaDesde, fechaHastaTentativa
            );
            if (reservasSolapadasModalidad >= config.getCupo()) {
                throw new IllegalArgumentException(
                    "No queda cupo disponible para '" + tipoEstadia.getDescripcion() +
                    "' en esta cochera para el rango horario seleccionado."
                );
            }

            // 2. Validación de disponibilidad física real en Lugar
            Lugar lugarDisponible = lugarRepository.obtenerPrimerLugarLibre(idCochera, fechaDesde, fechaHastaTentativa);
            if (lugarDisponible == null) {
                throw new IllegalArgumentException("No hay lugares físicos disponibles en la cochera para ese rango horario.");
            }

            nuevaReserva = new Reserva(
                vehiculo, 
                usuario, 
                tipoEstadia, 
                fechaHastaTentativa, 
                null, // La fecha hastaTotal la asignamos cuando se retira el usuario fisicamente.
                EstadoReserva.PENDIENTE, 
                montoFinal, 
                null,
                null,
                lugarDisponible
            );
            
            nuevaReserva.setId(id);
            reservaRepository.guardar(nuevaReserva);
        }

        // Seña, ahora PagoService define si corresponde BONIFICADO para los premium o PENDIENTE
        Pago nuevoPagoSenia = pagoService.registrarPagoPorMonto(montoFinal);
        nuevaReserva.setPagoSenia(nuevoPagoSenia);

        // Saldo restante por si la seña no fue bonificada
        if (!pagoService.esBonificado(nuevoPagoSenia)) {
            BigDecimal saldoRestante = calcularSaldoRestante(nuevaReserva);
            if (saldoRestante.compareTo(BigDecimal.ZERO) > 0) {
                Pago nuevoPagoSaldo = pagoService.registrarPagoPorMonto(saldoRestante);
                nuevaReserva.setPagoSaldo(nuevoPagoSaldo);
            }
        }

        reservaRepository.actualizar(nuevaReserva);

        // Envio del mail con EmailUtil
        notificacionService.enviarConfirmacionReserva(nuevaReserva);

        return nuevaReserva;
    }

    public void actualizarReserva(Reserva reservaActualizada) {
        if (reservaActualizada == null || reservaActualizada.getId() == null) {
            throw new IllegalArgumentException("La reserva o su identificador principal no pueden ser nulos.");
        }
        
        // Regla de negocio de protección:
        if (reservaActualizada.getEstado() == EstadoReserva.CANCELADA || 
            reservaActualizada.getEstado() == EstadoReserva.FINALIZADA) {
            throw new IllegalArgumentException("No se pueden alterar los datos de una reserva inactiva o finalizada.");
        }

        reservaRepository.actualizar(reservaActualizada);
        System.out.println("Servicio: Reserva actualizada para la patente " + reservaActualizada.getVehiculo().getPatente());
    }
    
    public void registrarIngreso(ReservaId idReserva) {
        Reserva reserva = reservaRepository.buscarPorClave(idReserva);

        if (reserva == null) {
            throw new IllegalArgumentException("La reserva no existe.");
        }

        if (reserva.getEstado() != EstadoReserva.PENDIENTE && reserva.getEstado() != EstadoReserva.SALIDA_PARCIAL) {
            throw new IllegalArgumentException("El vehículo no está habilitado para ingresar. Estado actual: " + reserva.getEstado());
        }

        // Validamos que no intente entrar 3 horas antes. 
        // Le damos un margen de 15 minutos de ingreso anticipado.
        LocalDateTime limiteIngresoTemprano = reserva.getId().getFechaDesde().minusMinutes(15);
        if (LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")).isBefore(limiteIngresoTemprano)) {
            throw new IllegalArgumentException("Es demasiado temprano para ingresar. Tu horario de reserva comienza a las " + reserva.getId().getFechaDesde().toLocalTime());
        }
        
        // Validamos que la reserva no esté vencida
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        if (ahora.isAfter(reserva.getFechaHastaTentativa())) {
            // Podrías incluso pasar el estado a CANCELADA acá si quisieras
            throw new IllegalArgumentException("Operación denegada. La reserva se encuentra vencida desde las " + reserva.getFechaHastaTentativa().toLocalTime());
        }
        
        reserva.setEstado(EstadoReserva.EN_CURSO);
        notificacionService.enviarAvisoIngreso(reserva.getUsuario(), reserva.getVehiculo(), LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")));
        reservaRepository.actualizar(reserva);
    }

    public void registrarSalida(ReservaId idReserva, boolean esSalidaDefinitiva) {
        Reserva reserva = reservaRepository.buscarPorClave(idReserva);

        if (reserva == null) {
            throw new IllegalArgumentException("La reserva no existe.");
        }

        if (reserva.getEstado() != EstadoReserva.EN_CURSO) {
            throw new IllegalArgumentException("El vehículo no se encuentra físicamente en la cochera.");
        }

        if (reserva.getTipoEstadia().getDescripcion().equalsIgnoreCase("Por Hora")) {
            esSalidaDefinitiva = true;
        }

        if (esSalidaDefinitiva) {

            reserva.setFechaHastaReal(LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")));
            
            //Calculo de tiempo extra y los costos que corresponden (debemos debatirlo)
            Duration duracion = Duration.between(reserva.getFechaHastaTentativa(), reserva.getFechaHastaReal());
            long minutosExtra = duracion.toMinutes();

            if (minutosExtra > 10) {
            	// Buscamos cuánto cuesta la hora para este tipo de vehículo hoy
                BigDecimal tarifaHoraBase = precioRepository.obtenerPrecioVigente(reserva.getVehiculo().getTipoVehiculo().getNumero());
                BigDecimal recargo = BigDecimal.ZERO;
                if (minutosExtra < 30) {
                	// Fracción de media hora (50% del valor de la hora)
                    recargo = tarifaHoraBase.multiply(new BigDecimal("0.5"));
                } else {
                	// Hora completa iniciada
                    long horasACobrar = (long) Math.ceil(minutosExtra / 60.0); 
                    recargo = tarifaHoraBase.multiply(new BigDecimal(horasACobrar));
                }
                // Generamos la deuda (El objeto Pago queda PENDIENTE)
                Pago deudaExtra = new Pago();
                deudaExtra.setMonto(recargo);
                deudaExtra.setFechaHora(LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")));
                deudaExtra.setEstado(EstadoPago.PENDIENTE);
                
                pagoRepository.guardar(deudaExtra); // Guardamos el comprobante en nuestra BD
                
                reserva.setPagoSaldo(deudaExtra); // Lo enlazamos a la reserva
                
                // OJO: NO pasamos a FINALIZADA todavía. La barrera sigue baja hasta que pague.
                // Podríamos crear un estado "PENDIENTE_PAGO_SALDO" o dejarla EN_CURSO con el saldo cargado.
            }else {
            	// Salió a tiempo, se va sin deudas
                reserva.setEstado(EstadoReserva.FINALIZADA);
            }
        }else {
        	// Es solo una salida parcial
            reserva.setEstado(EstadoReserva.SALIDA_PARCIAL);
        }
        reservaRepository.actualizar(reserva);
    }

    private BigDecimal calcularMontoConBeneficios(PoliticaReservaPlanDTO politica, Vehiculo vehiculo) {
        BigDecimal precioBase = precioRepository.obtenerPrecioVigente(vehiculo.getTipoVehiculo().getNumero());
        
        if (precioBase == null) {
            throw new IllegalArgumentException("No hay un cuadro tarifario vigente para este tipo de vehículo.");
        }

        int porcentajeDescuento = (politica != null) ? politica.getPorcentajeDescuento() : 0;
        if (porcentajeDescuento >= 100) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if (porcentajeDescuento <= 0) {
            return precioBase.setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal factor = BigDecimal.valueOf(100 - porcentajeDescuento)
                .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        return precioBase.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    // Calcula el saldo restante según la duración total de la reserva
    public BigDecimal calcularSaldoRestante(Reserva reserva) {
        // Como reserva.getSenia() ya tiene el valor de 1 hora (con el descuento Medium/Premium incluido),
        // lo usamos directamente como valor hora del cliente.
        BigDecimal valorHoraConBeneficio = reserva.getSenia();

        // Si es PREMIUM ($0), no tiene saldo a pagar
        if (valorHoraConBeneficio.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        long horasTotales = ChronoUnit.HOURS.between(
            reserva.getId().getFechaDesde(), 
            reserva.getFechaHastaTentativa()
        );

        // Si reservó 1 hora o menos, con la seña ya cubrió el 100% de la estadía
        if (horasTotales <= 1) {
            return BigDecimal.ZERO;
        }

        String descTipo = reserva.getTipoEstadia().getDescripcion().toLowerCase();
        BigDecimal costoTotalEstadia;

        if (descTipo.contains("media") || descTipo.contains("12")) {
            costoTotalEstadia = valorHoraConBeneficio.multiply(BigDecimal.valueOf(10));
        } else if (descTipo.contains("completa") || descTipo.contains("24")) {
            costoTotalEstadia = valorHoraConBeneficio.multiply(BigDecimal.valueOf(18));
        } else {
            // Por Hora
            costoTotalEstadia = valorHoraConBeneficio.multiply(BigDecimal.valueOf(horasTotales));
        }

        // El saldo pendiente es el Total menos la Seña (1 hora) que paga al principio
        return costoTotalEstadia.subtract(valorHoraConBeneficio);
    }
    
    // Tarea rutinaria: Cancela las reservas impagas a punto de expirar.
    public void cancelarReservasNoPagadasPorVencer() {
        // Calculamos el límite: Ahora + 60 minutos
        LocalDateTime limiteTolerancia = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")).plusMinutes(60);
        
        List<Reserva> reservasEnRiesgo = reservaRepository.buscarReservasPendientesSinPagoCompleto(limiteTolerancia);
        
        for (Reserva reserva : reservasEnRiesgo) {
            reserva.setEstado(EstadoReserva.CANCELADA);
            try {
                reservaRepository.actualizar(reserva);
                notificacionService.notificarCancelacionPorFaltaDePago(reserva);
            } catch (Exception e) {
                System.err.println("Error al cancelar la reserva de patente: " + reserva.getId().getPatenteVehiculo());
                e.printStackTrace();
            }
        }
    }
    
    public void notificarAlertasDeTiempo() {
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        
        // Traemos TODAS las reservas activas para evaluarlas
        List<Reserva> reservasActivas = reservaRepository.obtenerTodasLasActivas(); 

        for (Reserva r : reservasActivas) {
            
            // A) ALERTA DE EXPIRACIÓN INMINENTE (Para reservas PENDIENTES que no llegaron)
            if (r.getEstado() == EstadoReserva.PENDIENTE) {
                // Ejemplo: La tolerancia es de 20 min. Queremos avisar a los 15 min de demora.
                LocalDateTime horaAvisoTolerancia = r.getId().getFechaDesde().plusMinutes(15);
                
                // Si pasaron 15 minutos, todavía no se canceló, y aún no le avisamos...
                if (ahora.isAfter(horaAvisoTolerancia) && ahora.isBefore(r.getId().getFechaDesde().plusMinutes(20))) {
                    // Acá deberías tener un flag booleano en Reserva (ej. 'alertaToleranciaEnviada') 
                    // para no mandarle 50 mails en esos 5 minutos.
                    if (!r.isAlertaToleranciaEnviada()) {
                        notificacionService.enviarAlertaTolerancia(r.getUsuario(), r);
                        r.setAlertaToleranciaEnviada(true);
                        reservaRepository.actualizar(r);
                    }
                }
            }
            
            // B) RECORDATORIO DE ESTADÍA (Para reservas EN_CURSO "Por Hora")
            if (r.getEstado() == EstadoReserva.EN_CURSO && r.getTipoEstadia().getDescripcion().equalsIgnoreCase("Por Hora")) {
                // Queremos avisar 15 minutos antes de que venza su hora
                LocalDateTime horaAvisoVencimiento = r.getFechaHastaTentativa().minusMinutes(15);
                
                if (ahora.isAfter(horaAvisoVencimiento) && ahora.isBefore(r.getFechaHastaTentativa())) {
                    if (!r.isAlertaVencimientoEnviada()) {
                        notificacionService.enviarRecordatorioEstadia(r.getUsuario(), r);
                        r.setAlertaVencimientoEnviada(true);
                        reservaRepository.actualizar(r);
                    }
                }
            }
        }
    }

    public SalidaDTO procesarIntentoSalida(ReservaId idReserva, boolean esSalidaDefinitiva) {
        
    	Reserva reserva = reservaRepository.buscarPorClave(idReserva);

        if (reserva == null) {
            throw new IllegalArgumentException("La reserva no existe.");
        }
        if (reserva.getEstado() != EstadoReserva.EN_CURSO) {
            throw new IllegalArgumentException("El vehículo no se encuentra físicamente en la cochera.");
        }

        if (reserva.getTipoEstadia().getDescripcion().equalsIgnoreCase("Por Hora")) {
            esSalidaDefinitiva = true;
        }

        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        //LocalDateTime limiteSalida = reserva.getFechaHastaTentativa().plusMinutes(10);
        
        if (esSalidaDefinitiva) {
            long minutosExtra = java.time.Duration.between(reserva.getFechaHastaTentativa(), ahora).toMinutes();

            if (minutosExtra > 10) {
                // Si la deuda no fue generada antes, la calculamos y guardamos
                if (reserva.getPagoSaldo() == null || reserva.getPagoSaldo().getEstado() != EstadoPago.PENDIENTE) {
                    BigDecimal tarifaHoraBase = precioRepository.obtenerPrecioVigente(reserva.getVehiculo().getTipoVehiculo().getNumero());
                    BigDecimal recargo = calcularMontoExcedente(minutosExtra, tarifaHoraBase);
                    
                    Pago deudaExtra = new Pago();
                    deudaExtra.setMonto(recargo);
                    deudaExtra.setFechaHora(ahora);
                    deudaExtra.setEstado(EstadoPago.PENDIENTE);
                    // Pongo null para que pueda aceptar tanto EFECTIVO como MP
                    deudaExtra.setTipoPago(null);
                    
                    pagoRepository.guardar(deudaExtra);
                    reserva.setPagoSaldo(deudaExtra);
                    reservaRepository.actualizar(reserva);
                }
                // Sin que salga le damos la deuda (no subimos la barrera en la vida real)
                return new SalidaDTO(false, reserva.getPagoSaldo().getMonto(), "Tiempo de cortesía excedido. Debe abonar saldo para salir.");
            } else {
                // Todo en orden entonces se va
                confirmarSalidaFisica(reserva, ahora, true);
                return new SalidaDTO(true, BigDecimal.ZERO, "Salida registrada exitosamente. ¡Buen viaje!");
            }
        } else {
            // Era una salida parcial
            confirmarSalidaFisica(reserva, ahora, false);
            return new SalidaDTO(true, BigDecimal.ZERO, "Salida parcial registrada. Recuerde regresar.");
        }
    }

    // MÉTODO AUXILIAR: Calcula el costo de lo excedido
    private BigDecimal calcularMontoExcedente(long minutosExtra, BigDecimal tarifaHoraBase) {
        if (minutosExtra < 30) {
            return tarifaHoraBase.multiply(new BigDecimal("0.5"));
        } else {
            long horasACobrar = (long) Math.ceil(minutosExtra / 60.0);
            return tarifaHoraBase.multiply(new BigDecimal(horasACobrar));
        }
    }

    // MÉTODO AUXILIAR: Guardamos en la base de datos cuando la barrera se abre
    private void confirmarSalidaFisica(Reserva reserva, LocalDateTime ahora, boolean esDefinitiva) {
        if (esDefinitiva) {
            reserva.setFechaHastaReal(ahora);
            reserva.setEstado(EstadoReserva.FINALIZADA);
        } else {
            reserva.setEstado(EstadoReserva.SALIDA_PARCIAL);
        }
        reservaRepository.actualizar(reserva);
    }

    // Metodo para cuando el empleado confirma que recibió la plata
    public SalidaDTO cobrarYLiberarBarrera(ReservaId idReserva, TipoPago tipoPago) {
        Reserva reserva = reservaRepository.buscarPorClave(idReserva);
        
        if (reserva == null || reserva.getPagoSaldo() == null) {
            throw new IllegalArgumentException("No hay deuda pendiente para esta reserva.");
        }

        Pago deuda = reserva.getPagoSaldo();
        if (deuda.getEstado() != EstadoPago.PENDIENTE) {
            throw new IllegalArgumentException("La deuda de esta reserva ya fue abonada anteriormente.");
        }

        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        
        deuda.setEstado(EstadoPago.APROBADO);
        deuda.setTipoPago(tipoPago != null ? tipoPago : TipoPago.EFECTIVO);
        deuda.setFechaHora(ahora);
        pagoRepository.actualizar(deuda);

        confirmarSalidaFisica(reserva, ahora, true);
        notificacionService.enviarAvisoSalida(reserva.getUsuario(), reserva.getVehiculo(), ahora);
        
        return new SalidaDTO(true, BigDecimal.ZERO, "Pago registrado correctamente (" + deuda.getTipoPago() + "). Barrera abierta.");
    }
    
    public List<Reserva> obtenerReservasPorUsuario(Integer idUsuario) {
        // 1. Traemos SOLO las reservas de este cliente
        List<Reserva> misReservas = reservaRepository.buscarPorUsuario(idUsuario);
        
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        
        for (Reserva r : misReservas) {
            
            if (r.getEstado() == EstadoReserva.PENDIENTE && ahora.isAfter(r.getFechaHastaTentativa())) {
                r.setEstado(EstadoReserva.NO_PRESENTADO); // Se le pasó la hora
                reservaRepository.actualizar(r);
            }
            
            if (r.getEstado() == EstadoReserva.SALIDA_PARCIAL && ahora.isAfter(r.getFechaHastaTentativa())) {
                r.setEstado(EstadoReserva.FINALIZADA); // Salió, se le venció y nunca volvió (el rata)
                reservaRepository.actualizar(r);
            }
        }
        return misReservas;
    }
    
    public List<Reserva> obtenerActivasPorCochera(int codigoCochera) {
    	return reservaRepository.obtenerActivasPorCochera(codigoCochera);
    }
    
    public ResultadoCancelacionDTO cancelarReservaCliente(String patente, int idUsuario, int idTipoEstadia, LocalDateTime fechaDesde) {
    	ReservaId id = new ReservaId(patente, idUsuario, idTipoEstadia, fechaDesde);
    	Reserva reserva = reservaRepository.buscarPorClave(id);
    	
    	if (reserva == null) {
            throw new IllegalArgumentException("No se encontró la reserva solicitada.");
        }
    	
        if (reserva.getEstado() != EstadoReserva.PENDIENTE) {
            throw new IllegalArgumentException("Solo se pueden cancelar reservas que todavía estén en estado PENDIENTE.");
        }

        PoliticaReservaPlanDTO politica = obtenerPoliticaReservaParaUsuario(idUsuario);
        LocalDateTime ahora = LocalDateTime.now(clock);
        boolean cumpleAnticipacion24h = !ahora.plusHours(HORAS_ANTICIPACION_REEMBOLSO)
                .isAfter(reserva.getId().getFechaDesde());

        // Anulamos saldo pendiente si existiera
        Pago pagoSaldo = reserva.getPagoSaldo();
        if (pagoSaldo != null && pagoSaldo.getEstado() == EstadoPago.PENDIENTE) {
            pagoSaldo.setEstado(EstadoPago.CANCELADO);
            pagoRepository.actualizar(pagoSaldo);
        }

        boolean seniaReembolsable = false;
        BigDecimal montoReembolsable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Pago pagoSenia = reserva.getPagoSenia();
        if (pagoSenia != null) {
            if (pagoSenia.getEstado() == EstadoPago.PENDIENTE) {
                pagoSenia.setEstado(EstadoPago.CANCELADO);
                pagoRepository.actualizar(pagoSenia);
            } else if ((pagoSenia.getEstado() == EstadoPago.APROBADO || pagoSenia.getEstado() == EstadoPago.PAGADO)
                    && !pagoService.esBonificado(pagoSenia)
                    && pagoSenia.getMonto() != null
                    && pagoSenia.getMonto().compareTo(BigDecimal.ZERO) > 0) {
                if (politica.isTieneSuscripcionActiva()
                        && politica.isReembolsoCancelacion24h()
                        && cumpleAnticipacion24h) {
                    pagoSenia.setEstado(EstadoPago.REEMBOLSABLE);
                    pagoRepository.actualizar(pagoSenia);
                    seniaReembolsable = true;
                    montoReembolsable = pagoSenia.getMonto().setScale(2, RoundingMode.HALF_UP);
                }
            }
        }
        
        reserva.setEstado(EstadoReserva.CANCELADA);
        reservaRepository.actualizar(reserva);
        
        notificacionService.enviarNotificacionCancelacion(reserva, seniaReembolsable, montoReembolsable);

        String mensaje = seniaReembolsable
                ? "La reserva para el vehículo " + patente + " fue cancelada. Por tu plan " + politica.getNombrePlan()
                    + " y cancelar con al menos 24 hs de anticipación, tu seña de $" + montoReembolsable
                    + " quedó acreditada como reembolsable / saldo a favor."
                : "La reserva para el vehículo " + patente + " fue cancelada correctamente.";

        return new ResultadoCancelacionDTO(seniaReembolsable, montoReembolsable, mensaje);
    }
    
    //Logica para pagar la deuda con MP (osea, una reserva con recargo por excederse del tiempo permitido).
    public Reserva obtenerReservaConDeudaPendiente(ReservaId idReserva) {
    	Reserva reserva = reservaRepository.buscarPorClave(idReserva);
    	if(reserva == null || reserva.getEstado() != EstadoReserva.EN_CURSO) {
    		throw new IllegalArgumentException("La reserva no se encuentra activa en cochera.");
    	}
    	
    	if (reserva.getPagoSaldo() == null || reserva.getPagoSaldo().getEstado() != EstadoPago.PENDIENTE) {
            throw new IllegalArgumentException("No existe un saldo pendiente para cobrar en esta reserva.");
        }
    	
    	return reserva;
    }
    
    /**
     * Valida que la reserva pertenezca a la cochera autorizada (anti-IDOR SEC-05).
     */
    public void validarReservaPerteneceACochera(ReservaId idReserva, Integer codigoCocheraAutorizada) {
        if (codigoCocheraAutorizada == null) {
            throw new SecurityException("No se especificó una cochera autorizada para operar esta reserva.");
        }
        Reserva reserva = reservaRepository.buscarPorClave(idReserva);
        if (reserva == null) {
            throw new IllegalArgumentException("No se encontró ninguna reserva con los datos proporcionados.");
        }
        if (reserva.getLugar() == null
                || reserva.getLugar().getCochera() == null
                || !codigoCocheraAutorizada.equals(reserva.getLugar().getCochera().getCodigo())) {
            throw new SecurityException("No tenés autorización para operar reservas pertenecientes a otra cochera.");
        }
    }

    // Mini consulta para determinar el estado del pago
    public EstadoPago consultarEstadoPago(int idPago) {
    	Pago pago = pagoRepository.buscarPorClave(idPago);
    	if(pago == null) {
    		throw new IllegalArgumentException("Pago no encontrado.");
    	}
    	
    	return pago.getEstado();
    }
    
    // Liberacion de barrera SOLO si el webhook de mp ya acredito el pago en MySQL
    public SalidaDTO liberarBarreraPorPagoMP(ReservaId idReserva) {
    	Reserva reserva = reservaRepository.buscarPorClave(idReserva);
        if (reserva == null || reserva.getEstado() != EstadoReserva.EN_CURSO) {
            throw new IllegalArgumentException("La reserva no se encuentra en curso.");
        }
        
        Pago pagoSaldo = reserva.getPagoSaldo();
        if (pagoSaldo == null || pagoSaldo.getEstado() != EstadoPago.APROBADO) {
            throw new IllegalArgumentException("El pago de Mercado Pago todavía no fue acreditado.");
        }
        
        LocalDateTime ahora = LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires"));
        confirmarSalidaFisica(reserva, ahora, true);
        
        // Si en cobrarYLiberarBarrera disparás el mail de salida, dejalo también acá:
        notificacionService.enviarAvisoSalida(reserva.getUsuario(), reserva.getVehiculo(), ahora);

        return new SalidaDTO(true, BigDecimal.ZERO, "Pago con Mercado Pago acreditado. ¡Barrera abierta!");
    }
    
    
    
    
    
    
    
    
    
    
}
