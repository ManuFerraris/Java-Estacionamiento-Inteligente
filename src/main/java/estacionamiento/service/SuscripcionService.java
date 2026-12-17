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

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO.TipoOperacionPlan;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.repository.CocheraRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.util.AppLogger;
import estacionamiento.util.QrSignatureUtil;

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
    private final CocheraRepository cocheraRepository;
    private final LugarRepository lugarRepository;
    private final VehiculoRepository vehiculoRepository;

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
            Clock.system(ZONA_ARGENTINA),
            new CocheraRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            new VehiculoRepositoryMySQL()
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
        this(
            suscripcionRepository,
            usuarioRepository,
            tipoPlanRepository,
            precioRepository,
            pagoRepository,
            notificacionService,
            clock,
            null,
            null,
            null
        );
    }

    public SuscripcionService(
            SuscripcionRepository suscripcionRepository,
            UsuarioRepository usuarioRepository,
            TipoPlanRepository tipoPlanRepository,
            PrecioHistoricoTPRepository precioRepository,
            PagoSuscripcionRepository pagoRepository,
            NotificacionService notificacionService,
            Clock clock,
            CocheraRepository cocheraRepository,
            LugarRepository lugarRepository,
            VehiculoRepository vehiculoRepository) {
        this.suscripcionRepository = suscripcionRepository;
        this.usuarioRepository = usuarioRepository;
        this.tipoPlanRepository = tipoPlanRepository;
        this.precioRepository = precioRepository;
        this.pagoRepository = pagoRepository;
        this.notificacionService = (notificacionService != null) ? notificacionService : new NotificacionService();
        this.clock = (clock != null) ? clock : Clock.system(ZONA_ARGENTINA);
        this.cocheraRepository = cocheraRepository;
        this.lugarRepository = lugarRepository;
        this.vehiculoRepository = vehiculoRepository;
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

    public ResultadoCambioPlanDTO cambiarOContratarPlan(int numeroUsuario, int codigoPlanDestino) {
        return cambiarOContratarPlan(numeroUsuario, codigoPlanDestino, null, null);
    }

    /**
     * Flujo exclusivo del portal del cliente (/mis-suscripciones-user).
     * Bloquea la auto-contratación de planes mensualistas con box fijo (alta presencial obligatoria).
     */
    public ResultadoCambioPlanDTO contratarOCambiarPlanCliente(int numeroUsuario, int codigoPlanDestino) {
        TipoPlan planDestino = tipoPlanRepository.buscarPorClave(codigoPlanDestino);
        if (planDestino != null && planDestino.isIncluyeBoxMensual()) {
            throw new IllegalArgumentException(
                "Alta presencial requerida: los planes mensualistas con box fijo deben gestionarse directamente en la cochera junto al encargado."
            );
        }
        return cambiarOContratarPlan(numeroUsuario, codigoPlanDestino, null, null);
    }

    /**
     * Flujo administrativo / operativo (ADMIN, ENCARGADO o TRABAJADOR).
     * Impide que TRABAJADOR asigne planes mensualistas con box fijo, y exige box específico para ENCARGADO.
     */
    public ResultadoCambioPlanDTO cambiarOContratarPlanPorOperador(
            int numeroUsuario,
            int codigoPlanDestino,
            Integer codigoCocheraFija,
            Integer codigoLugarFijoOpcional,
            RolesUsuario rolOperador) {
        TipoPlan planDestino = tipoPlanRepository.buscarPorClave(codigoPlanDestino);
        if (planDestino != null && planDestino.isIncluyeBoxMensual()) {
            if (rolOperador != RolesUsuario.ADMIN && rolOperador != RolesUsuario.ENCARGADO) {
                throw new IllegalArgumentException(
                    "Permiso denegado: solo el Encargado de cochera o un Administrador pueden asignar planes mensualistas con box fijo."
                );
            }
            if (rolOperador == RolesUsuario.ENCARGADO
                    && (codigoLugarFijoOpcional == null || codigoLugarFijoOpcional <= 0)) {
                throw new IllegalArgumentException(
                    "El encargado debe seleccionar un box físico específico disponible para completar el alta presencial del mensualista."
                );
            }
        }
        return cambiarOContratarPlan(numeroUsuario, codigoPlanDestino, codigoCocheraFija, codigoLugarFijoOpcional);
    }

    /**
     * Gestiona alta inicial, Upgrade inmediato (con prorrateo BigDecimal), cambio lateral
     * (igual tarifa sin cargo extra), Downgrade diferido para el próximo ciclo y
     * asignación de Cochera / Lugar fijo garantizado para planes mensualistas.
     */
    public ResultadoCambioPlanDTO cambiarOContratarPlan(
            int numeroUsuario,
            int codigoPlanDestino,
            Integer codigoCocheraFija,
            Integer codigoLugarFijoOpcional) {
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
            Cochera cocheraAsignada = null;
            Lugar lugarAsignado = null;
            if (planDestino.isIncluyeBoxMensual()) {
                Object[] asignacion = resolverCocheraYLugarMensualista(
                    null, codigoCocheraFija, codigoLugarFijoOpcional
                );
                cocheraAsignada = (Cochera) asignacion[0];
                lugarAsignado = (Lugar) asignacion[1];
            }

            Suscripcion nuevaSuscripcion = new Suscripcion(
                planDestino, usuario, ahora, ahora.plusDays(DURACION_CICLO_DIAS)
            );
            nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
            nuevaSuscripcion.setCocheraFija(cocheraAsignada);
            nuevaSuscripcion.setLugarFijo(lugarAsignado);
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

            String detalleBox = (cocheraAsignada != null && lugarAsignado != null)
                    ? " Box fijo asignado: #" + lugarAsignado.getCodigo() + " en " + cocheraAsignada.getNombre() + "."
                    : "";

            return new ResultadoCambioPlanDTO(
                TipoOperacionPlan.ALTA_NUEVA,
                planDestino.getNombre(),
                precioDestino,
                DURACION_CICLO_DIAS,
                hoy,
                "¡Plan " + planDestino.getNombre() + " contratado con éxito!" + detalleBox
                    + " Se generó una factura pendiente por $" + precioDestino + "."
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
        // Resolvemos cochera/lugar antes de cerrar la suscripción anterior para no dejar estado inconsistente si falla
        Cochera cocheraNueva = null;
        Lugar lugarNuevo = null;
        if (planDestino.isIncluyeBoxMensual()) {
            Object[] asignacion = resolverCocheraYLugarMensualista(
                activaActual, codigoCocheraFija, codigoLugarFijoOpcional
            );
            cocheraNueva = (Cochera) asignacion[0];
            lugarNuevo = (Lugar) asignacion[1];
        }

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

        // Cerramos la suscripción anterior preservando todos sus PagoSuscripcion históricos y liberando referencia de box
        activaActual.setEstado(EstadoSuscripcion.CANCELADA);
        activaActual.setFechaHasta(ahora);
        activaActual.setTipoPlanSiguiente(null);
        activaActual.setLugarFijo(null);
        suscripcionRepository.actualizar(activaActual);

        // Creamos la nueva suscripción ACTIVA con el nuevo código de plan conservando fechaHasta original
        Suscripcion nuevaSuscripcion = new Suscripcion(planDestino, usuario, ahora, fechaHastaOriginal);
        nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
        nuevaSuscripcion.setTipoPlanSiguiente(null);
        nuevaSuscripcion.setCocheraFija(cocheraNueva);
        nuevaSuscripcion.setLugarFijo(lugarNuevo);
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

        String sufijoBox = (cocheraNueva != null && lugarNuevo != null)
                ? " Box fijo asignado: #" + lugarNuevo.getCodigo() + " en " + cocheraNueva.getNombre() + "."
                : "";

        if (comparacionPrecio == 0) {
            return new ResultadoCambioPlanDTO(
                TipoOperacionPlan.CAMBIO_LATERAL,
                planDestino.getNombre(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                diasRestantes,
                hoy,
                "Cambio al plan " + planDestino.getNombre() + " aplicado de inmediato sin cargo adicional (misma tarifa mensual)." + sufijoBox
            );
        }

        String mensajeUpgrade = (montoProrrateado.compareTo(BigDecimal.ZERO) > 0)
                ? "¡Upgrade al plan " + planDestino.getNombre() + " aplicado!" + sufijoBox
                    + " Se generó un comprobante prorrateado de $"
                    + montoProrrateado + " por los " + diasRestantes + " día(s) restantes del ciclo."
                : "¡Upgrade al plan " + planDestino.getNombre() + " aplicado de inmediato!" + sufijoBox
                    + " Sin cargo prorrateado en el cierre del ciclo actual.";

        return new ResultadoCambioPlanDTO(
            TipoOperacionPlan.UPGRADE_INMEDIATO,
            planDestino.getNombre(),
            montoProrrateado,
            diasRestantes,
            hoy,
            mensajeUpgrade
        );
    }

    private Object[] resolverCocheraYLugarMensualista(
            Suscripcion activaActual,
            Integer codigoCocheraFija,
            Integer codigoLugarFijoOpcional) {
        if (cocheraRepository == null || lugarRepository == null) {
            throw new IllegalStateException("No se encuentran configurados los repositorios de cochera/lugar para planes mensualistas.");
        }

        // Si ya tenía plan mensualista activo y no especificó cochera nueva, conservamos su cochera y box
        if (codigoCocheraFija == null
                && activaActual != null
                && activaActual.getCocheraFija() != null
                && activaActual.getLugarFijo() != null) {
            return new Object[] { activaActual.getCocheraFija(), activaActual.getLugarFijo() };
        }

        if (codigoCocheraFija == null || codigoCocheraFija <= 0) {
            throw new IllegalArgumentException(
                "Para contratar un plan mensualista con box garantizado debés seleccionar una cochera."
            );
        }

        Cochera cochera = cocheraRepository.buscarPorClave(codigoCocheraFija);
        if (cochera == null || cochera.getFechaBaja() != null) {
            throw new IllegalArgumentException("La cochera seleccionada no existe o se encuentra inactiva.");
        }

        // Si mantiene la misma cochera y su propio box ya asignado, lo transferimos directamente
        if (activaActual != null
                && activaActual.getCocheraFija() != null
                && activaActual.getCocheraFija().getCodigo().equals(codigoCocheraFija)
                && activaActual.getLugarFijo() != null
                && (codigoLugarFijoOpcional == null
                        || codigoLugarFijoOpcional.equals(activaActual.getLugarFijo().getCodigo()))) {
            return new Object[] { cochera, activaActual.getLugarFijo() };
        }

        // Si el cliente aún no ocupa un cupo mensualista en esta cochera, validamos el tope configurado
        boolean yaEsMensualistaEnEstaCochera = activaActual != null
                && activaActual.getCocheraFija() != null
                && activaActual.getCocheraFija().getCodigo().equals(codigoCocheraFija)
                && activaActual.getLugarFijo() != null;

        if (!yaEsMensualistaEnEstaCochera) {
            int cupoMensualistas = cochera.getCupoMensualistas();
            List<Suscripcion> mensualistasActivos = suscripcionRepository.obtenerMensualistasActivosPorCochera(codigoCocheraFija);
            int cantidadActual = (mensualistasActivos != null) ? mensualistasActivos.size() : 0;
            if (cupoMensualistas <= 0 || cantidadActual >= cupoMensualistas) {
                throw new IllegalArgumentException(
                    "La cochera " + cochera.getNombre() + " no tiene cupo disponible para nuevos mensualistas ("
                        + cantidadActual + "/" + cupoMensualistas + "). Ampliá el cupo de mensualistas en Configurar Cupos."
                );
            }
        }

        Lugar lugarAsignado;
        if (codigoLugarFijoOpcional != null && codigoLugarFijoOpcional > 0) {
            lugarAsignado = lugarRepository.buscarPorClave(codigoLugarFijoOpcional);
            if (lugarAsignado == null || lugarAsignado.getFechaBaja() != null) {
                throw new IllegalArgumentException("El lugar físico seleccionado no existe o está inactivo.");
            }
            if (lugarAsignado.getCochera() == null
                    || !lugarAsignado.getCochera().getCodigo().equals(codigoCocheraFija)) {
                throw new IllegalArgumentException("El lugar físico seleccionado no pertenece a la cochera indicada.");
            }
            if (suscripcionRepository.estaLugarAsignadoAMensualistaActivo(codigoLugarFijoOpcional)) {
                throw new IllegalArgumentException(
                    "El Box #" + codigoLugarFijoOpcional + " ya se encuentra asignado a otro mensualista activo."
                );
            }
            if (lugarRepository.tieneReservasActivasPorLugar(codigoLugarFijoOpcional)) {
                throw new IllegalArgumentException(
                    "El Box #" + codigoLugarFijoOpcional + " tiene reservas eventuales activas y no puede asignarse como box fijo."
                );
            }
        } else {
            lugarAsignado = lugarRepository.obtenerPrimerLugarDisponibleParaMensualista(codigoCocheraFija);
            if (lugarAsignado == null) {
                throw new IllegalArgumentException(
                    "No hay lugares físicos disponibles en la cochera " + cochera.getNombre()
                        + " para asignar un box mensual."
                );
            }
        }

        return new Object[] { cochera, lugarAsignado };
    }

    /**
     * Valida en tiempo real el acceso de un mensualista en cabina atendida por encargado.
     * Soporta pase QR firmado ("SUSC|ID_USUARIO|CODIGO_PLAN|PATENTE|HMAC16") o patente directa.
     */
    public AccesoMensualistaDTO validarAccesoBarreraMensualista(
            String codigoQRoPatente,
            String operacion,
            Integer codigoCocheraOpcional) {
        return validarAccesoBarreraMensualista(codigoQRoPatente, operacion, codigoCocheraOpcional, false);
    }

    /**
     * Valida en tiempo real el acceso de un mensualista en barrera (tótem desatendido o cabina).
     * Cuando {@code exigirQrFirmado} es {@code true} (tótem nocturno /api/control-barrera),
     * exige exclusivamente Pase QR mensualista firmado con HMAC-SHA256 y bloquea patentes manuales (SEC-08).
     */
    public AccesoMensualistaDTO validarAccesoBarreraMensualista(
            String codigoQRoPatente,
            String operacion,
            Integer codigoCocheraOpcional,
            boolean exigirQrFirmado) {
        if (codigoQRoPatente == null || codigoQRoPatente.trim().isEmpty()) {
            throw new IllegalArgumentException(
                exigirQrFirmado
                    ? "Debe escanear un Pase QR mensualista firmado válido."
                    : "Debe escanear el pase QR de suscripción o ingresar una patente válida."
            );
        }
        if (vehiculoRepository == null) {
            throw new IllegalStateException("Repositorio de vehículos no disponible para validar acceso mensualista.");
        }

        String entrada = codigoQRoPatente.trim();
        Integer idUsuarioQr = null;
        Integer codigoPlanQr = null;
        String patente;

        if (entrada.toUpperCase().startsWith("SUSC|")) {
            QrSignatureUtil.QrMensualistaPayload payload = QrSignatureUtil.validarYParsearQrMensualista(entrada);
            idUsuarioQr = payload.getIdUsuario();
            codigoPlanQr = payload.getCodigoPlan();
            patente = payload.getPatente();
        } else {
            if (exigirQrFirmado) {
                throw new IllegalArgumentException(
                    "El tótem automático nocturno exige un Pase QR mensualista firmado. El ingreso por patente manual solo está habilitado en cabina con encargado."
                );
            }
            patente = entrada.toUpperCase();
        }

        Vehiculo vehiculo = vehiculoRepository.buscarPorPatente(patente);
        if (vehiculo == null || vehiculo.getUsuario() == null) {
            throw new IllegalArgumentException("La patente " + patente + " no se encuentra registrada en el sistema.");
        }

        Integer idUsuario = vehiculo.getUsuario().getNumero();
        if (idUsuarioQr != null && !idUsuarioQr.equals(idUsuario)) {
            throw new IllegalArgumentException("La patente " + patente + " no corresponde al titular del Pase QR.");
        }

        Suscripcion activa = suscripcionRepository.buscarActivaPorUsuario(idUsuario);
        if (activa == null) {
            Suscripcion ultima = suscripcionRepository.buscarUltimaPorUsuario(idUsuario);
            if (ultima != null
                    && ultima.getEstado() == EstadoSuscripcion.VENCIDA
                    && ultima.getTipoPlan() != null
                    && ultima.getTipoPlan().isIncluyeBoxMensual()) {
                throw new IllegalArgumentException(
                    "Acceso denegado: la suscripción mensualista de " + patente
                        + " se encuentra VENCIDA por falta de pago. Regularizá tu deuda para habilitar el acceso."
                );
            }
            throw new IllegalArgumentException("El vehículo " + patente + " no posee una suscripción mensualista activa.");
        }

        if (codigoPlanQr != null && activa.getTipoPlan() != null
                && !codigoPlanQr.equals(activa.getTipoPlan().getCodigo())) {
            throw new IllegalArgumentException(
                "El Pase QR mensualista no corresponde al plan activo vigente del cliente."
            );
        }

        if (activa.getTipoPlan() == null || !activa.getTipoPlan().isIncluyeBoxMensual()) {
            throw new IllegalArgumentException(
                "Tu plan actual (" + (activa.getTipoPlan() != null ? activa.getTipoPlan().getNombre() : "Sin plan")
                    + ") no incluye acceso libre mensualista sin reserva."
            );
        }

        if (codigoCocheraOpcional != null
                && activa.getCocheraFija() != null
                && !activa.getCocheraFija().getCodigo().equals(codigoCocheraOpcional)) {
            throw new IllegalArgumentException(
                "Acceso denegado: tu box mensualista corresponde a la cochera " + activa.getCocheraFija().getNombre() + "."
            );
        }

        // Control de morosidad en tiempo real (comprobantes VENCIDO o PENDIENTE > 5 días corridos)
        List<PagoSuscripcion> vencidos = pagoRepository.buscarPorSuscripcionYEstado(
            activa.getId(), EstadoPago.VENCIDO
        );
        if (vencidos != null && !vencidos.isEmpty()) {
            throw new IllegalArgumentException(
                "Acceso denegado: registrás un comprobante mensual vencido impago. Regularizá el pago para levantar la barrera."
            );
        }

        LocalDate hoy = LocalDateTime.now(clock).toLocalDate();
        List<PagoSuscripcion> pendientes = pagoRepository.buscarPorSuscripcionYEstado(
            activa.getId(), EstadoPago.PENDIENTE
        );
        boolean enPeriodoDeGracia = false;
        if (pendientes != null && !pendientes.isEmpty()) {
            for (PagoSuscripcion p : pendientes) {
                if (p.getFechaHoraEmision() != null
                        && hoy.isAfter(p.getFechaHoraEmision().toLocalDate().plusDays(DIAS_GRACIA_MORA))) {
                    throw new IllegalArgumentException(
                        "Acceso denegado: tu cuota mensual superó el período de gracia de " + DIAS_GRACIA_MORA
                            + " días corridos sin abonar."
                    );
                }
            }
            enPeriodoDeGracia = true;
        }

        String opNorm = (operacion != null && "SALIDA".equalsIgnoreCase(operacion.trim())) ? "SALIDA" : "INGRESO";
        String nombreCliente = activa.getUsuario().getNombre() + " " + activa.getUsuario().getApellido();
        String nombrePlan = activa.getTipoPlan().getNombre();
        String nombreCochera = (activa.getCocheraFija() != null) ? activa.getCocheraFija().getNombre() : "Red Municipal";
        Integer codigoBox = (activa.getLugarFijo() != null) ? activa.getLugarFijo().getCodigo() : null;

        String infoBox = (codigoBox != null) ? " (Box #" + codigoBox + ")" : "";
        String avisoGracia = enPeriodoDeGracia ? " [Aviso: tenés una cuota pendiente dentro del período de gracia]" : "";
        String mensaje = ("SALIDA".equals(opNorm)
                ? "Salida libre autorizada para mensualista " + patente + infoBox + ". ¡Buen viaje!"
                : "Ingreso libre autorizado para mensualista " + patente + infoBox + ". ¡Bienvenido!") + avisoGracia;

        return new AccesoMensualistaDTO(
            true,
            enPeriodoDeGracia,
            patente,
            nombreCliente,
            nombrePlan,
            nombreCochera,
            codigoBox,
            mensaje
        );
    }

    public List<Suscripcion> obtenerMensualistasActivosPorCochera(int codigoCochera) {
        return suscripcionRepository.obtenerMensualistasActivosPorCochera(codigoCochera);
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
        suscripcion.setTipoPlanSiguiente(null);
        suscripcion.setLugarFijo(null); // Libera automáticamente el box mensual si tenía uno asignado
        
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
                    // Liberación automática del box mensual al pasar a VENCIDA por mora
                    suscripcion.setLugarFijo(null);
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

                    Cochera cocheraPrevia = suscripcion.getCocheraFija();
                    Lugar lugarPrevio = suscripcion.getLugarFijo();

                    // Cerramos la suscripción del ciclo terminado limpiando tipoPlanSiguiente y liberando referencia de box
                    suscripcion.setEstado(EstadoSuscripcion.CANCELADA);
                    suscripcion.setTipoPlanSiguiente(null);
                    suscripcion.setLugarFijo(null);
                    suscripcionRepository.actualizar(suscripcion);

                    // Creamos la nueva suscripción ACTIVA con el plan de downgrade por 30 días
                    Suscripcion nuevaSuscripcion = new Suscripcion(
                        planSiguiente, suscripcion.getUsuario(), ahora, nuevaFechaHasta
                    );
                    nuevaSuscripcion.setEstado(EstadoSuscripcion.ACTIVA);
                    nuevaSuscripcion.setTipoPlanSiguiente(null);
                    if (planSiguiente.isIncluyeBoxMensual() && cocheraPrevia != null && lugarPrevio != null) {
                        nuevaSuscripcion.setCocheraFija(cocheraPrevia);
                        nuevaSuscripcion.setLugarFijo(lugarPrevio);
                    }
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