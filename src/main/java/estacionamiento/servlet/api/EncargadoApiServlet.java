package estacionamiento.servlet.api;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.CupoCocheraDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.SalidaDTO;
import estacionamiento.dto.api.EncargadoApiDTOs.BoxEstadoDTO;
import estacionamiento.dto.api.EncargadoApiDTOs.ReservaEncargadoDTO;
import estacionamiento.dto.api.OficinaApiDTOs.CocheraOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.LugarOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.SuscripcionOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.TipoPlanOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.UsuarioOficinaDTO;
import estacionamiento.repository.mysql.AsignacionCocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.PagoRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTVRepositoryMySQL;
import estacionamiento.repository.mysql.ReservaRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.service.AsignacionCocheraService;
import estacionamiento.service.CocheraService;
import estacionamiento.service.LugarService;
import estacionamiento.service.MercadoPagoService;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.service.TipoPlanService;
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import estacionamiento.util.QrTokenUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/encargado/*")
public class EncargadoApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private AsignacionCocheraService asignacionService;
    private CocheraService cocheraService;
    private LugarService lugarService;
    private ReservaService reservaService;
    private SuscripcionService suscripcionService;
    private UsuarioService usuarioService;
    private TipoPlanService tipoPlanService;
    private CocheraRepositoryMySQL cocheraRepo;

    public EncargadoApiServlet() {
    }

    EncargadoApiServlet(
            AsignacionCocheraService asignacionService,
            CocheraService cocheraService,
            ReservaService reservaService,
            SuscripcionService suscripcionService) {
        this.asignacionService = asignacionService;
        this.cocheraService = cocheraService;
        this.reservaService = reservaService;
        this.suscripcionService = suscripcionService;
    }

    private static class CuposRequest {
        Integer codigoCochera;
        Map<Integer, Integer> cuposPorTipoEstadia;
        Integer cupoMensualistas;
    }

    private static class MensualistaRequest {
        Integer codigoCochera;
        Integer numeroUsuario;
        Integer codigoPlan;
        Integer codigoLugar;
    }

    private static class LugarEncargadoRequest {
        Integer codigoCochera;
        Integer numeroPiso;
        String descripcion;
    }

    private static class ReservaOperacionRequest {
        Integer codigoCochera;
        String codigoQR;
        String patente;
        Integer numeroUsuario;
        Integer numeroTipoEstadia;
        LocalDateTime fechaDesde;
        Boolean esDefinitiva;
        String tipoPago;
    }

    private static class BarreraRequest {
        Integer codigoCochera;
        String operacion;
        String tipoAcceso;
        String codigoQR;
        String codigoQRoPatente;
        Boolean esDefinitiva;
    }

    @Override
    public void init() throws ServletException {
        AsignacionCocheraRepositoryMySQL asignacionRepo = new AsignacionCocheraRepositoryMySQL();
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        this.cocheraRepo = new CocheraRepositoryMySQL();
        CocheraTipoEstadiaRepositoryMySQL cocheraTipoEstadiaRepo = new CocheraTipoEstadiaRepositoryMySQL();
        ReservaRepositoryMySQL reservaRepo = new ReservaRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        VehiculoRepositoryMySQL vehiculoRepo = new VehiculoRepositoryMySQL();
        TipoEstadiaRepositoryMySQL tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        PrecioHistoricoTVRepositoryMySQL precioTvRepo = new PrecioHistoricoTVRepositoryMySQL();
        PagoRepositoryMySQL pagoRepo = new PagoRepositoryMySQL();
        SuscripcionRepositoryMySQL suscripcionRepo = new SuscripcionRepositoryMySQL();
        TipoPlanRepositoryMySQL tipoPlanRepo = new TipoPlanRepositoryMySQL();
        PrecioHistoricoTPRepositoryMySQL precioTpRepo = new PrecioHistoricoTPRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoSuscRepo = new PagoSuscripcionRepositoryMySQL();

        this.suscripcionService = new SuscripcionService(
            suscripcionRepo, usuarioRepo, tipoPlanRepo, precioTpRepo, pagoSuscRepo
        );
        this.asignacionService = new AsignacionCocheraService(asignacionRepo, usuarioRepo, this.cocheraRepo);
        this.cocheraService = new CocheraService(this.cocheraRepo, cocheraTipoEstadiaRepo, lugarRepo, tipoEstadiaRepo);
        this.lugarService = new LugarService(lugarRepo, this.cocheraRepo, cocheraTipoEstadiaRepo, suscripcionRepo);
        this.usuarioService = new UsuarioService(usuarioRepo);
        this.tipoPlanService = new TipoPlanService(tipoPlanRepo);
        this.reservaService = new ReservaService(
            reservaRepo, lugarRepo, vehiculoRepo, usuarioRepo, tipoEstadiaRepo, precioTvRepo,
            this.suscripcionService, pagoRepo, new NotificacionService(), cocheraTipoEstadiaRepo
        );
    }

    private List<Cochera> obtenerCocherasAutorizadas(HttpServletRequest req) {
        Integer userId = (Integer) req.getAttribute(JwtUtil.ATTR_USER_ID);
        RolesUsuario rol = (RolesUsuario) req.getAttribute(JwtUtil.ATTR_ROL);
        if (userId == null || rol == null) {
            throw new SecurityException("Autenticación requerida.");
        }
        if (rol == RolesUsuario.ADMIN) {
            return cocheraService.obtenerTodasActivas();
        }
        if (rol == RolesUsuario.ENCARGADO) {
            return asignacionService.obtenerCocherasDeEncargado(userId).stream()
                .filter(c -> c.getFechaBaja() == null)
                .toList();
        }
        return List.of();
    }

    private Cochera validarYAutorizarCochera(HttpServletRequest req, Integer codigoSolicitado, boolean permitirPrimeraPorDefecto) {
        List<Cochera> autorizadas = obtenerCocherasAutorizadas(req);
        if (autorizadas.isEmpty()) {
            throw new SecurityException("No tenés ninguna cochera activa asignada.");
        }
        if (codigoSolicitado == null) {
            if (permitirPrimeraPorDefecto) {
                return autorizadas.get(0);
            }
            throw new IllegalArgumentException("Debés indicar codigoCochera para operar.");
        }
        for (Cochera c : autorizadas) {
            if (c.getCodigo() != null && c.getCodigo().equals(codigoSolicitado)) {
                return c;
            }
        }
        throw new SecurityException("No tenés autorización para operar sobre esta cochera.");
    }

    private boolean esEntradaMensualista(String codigoQR) {
        if (codigoQR == null || codigoQR.trim().isEmpty()) {
            return false;
        }
        String limpio = codigoQR.trim();
        if (QrTokenUtil.pareceTokenReserva(limpio)) {
            return false;
        }
        return limpio.toUpperCase().startsWith("SUSC|") || !limpio.contains("|");
    }

    private ReservaId construirReservaId(ReservaOperacionRequest body) {
        if (body.codigoQR != null && !body.codigoQR.trim().isEmpty()) {
            return QrTokenUtil.validarYDecodificar(body.codigoQR);
        }
        if (body.patente == null || body.numeroUsuario == null || body.numeroTipoEstadia == null || body.fechaDesde == null) {
            throw new IllegalArgumentException("Debés enviar codigoQR firmado o los datos de la reserva (patente, numeroUsuario, numeroTipoEstadia, fechaDesde).");
        }
        return new ReservaId(body.patente.trim().toUpperCase(), body.numeroUsuario, body.numeroTipoEstadia, body.fechaDesde);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/panel".equals(path)) {
                manejarGetPanel(request, response);
                return;
            }
            if ("/barrera/verificar-pago".equals(path)) {
                int idPago = Integer.parseInt(request.getParameter("idPago"));
                EstadoPago estado = reservaService.consultarEstadoPago(idPago);
                JsonResponseUtil.enviarOk(response, Map.of("idPago", idPago, "estado", estado.name()));
                return;
            }
            if (path != null && path.matches("^/pagos/\\d+/estado$")) {
                String[] partes = path.substring(1).split("/");
                int idPago = Integer.parseInt(partes[1]);
                EstadoPago estado = reservaService.consultarEstadoPago(idPago);
                JsonResponseUtil.enviarOk(response, Map.of("idPago", idPago, "estado", estado.name()));
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (SecurityException e) {
            AppLogger.warn("[API_ENCARGADO] Acceso o firma QR denegada en " + (path != null ? path : "") + ": " + e.getMessage());
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            if ("/barrera".equals(path) || (path != null && path.startsWith("/reservas/"))) {
                AppLogger.warn("[API_ENCARGADO] Lectura QR o parámetro inválido en " + path + ": " + e.getMessage());
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/encargado" + (path != null ? path : ""), e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo consultar el estado operativo de la cochera.");
        }
    }

    private void manejarGetPanel(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<Cochera> autorizadas = obtenerCocherasAutorizadas(request);
        if (autorizadas.isEmpty()) {
            Map<String, Object> vacio = new LinkedHashMap<>();
            vacio.put("sinAsignacion", true);
            vacio.put("cocherasAutorizadas", List.of());
            JsonResponseUtil.enviarOk(response, vacio);
            return;
        }

        String idCocheraParam = request.getParameter("idCochera");
        Integer idSolicitado = (idCocheraParam != null && !idCocheraParam.trim().isEmpty())
            ? Integer.parseInt(idCocheraParam.trim())
            : null;
        Cochera cocheraActual = validarYAutorizarCochera(request, idSolicitado, true);

        List<Lugar> lugares = lugarService.obtenerLugaresPorCochera(cocheraActual.getCodigo());
        List<Reserva> reservasActivas = reservaService.obtenerActivasPorCochera(cocheraActual.getCodigo());
        List<CupoCocheraDTO> cupos = cocheraService.obtenerConfiguracionCupos(cocheraActual.getCodigo());
        long lugaresActivos = cocheraService.obtenerLugaresActivosPorCochera(cocheraActual.getCodigo());
        long lugaresDisponiblesCupos = cocheraService.obtenerLugaresDisponiblesParaCupos(cocheraActual.getCodigo());
        List<Suscripcion> mensualistas = suscripcionService.obtenerMensualistasActivosPorCochera(cocheraActual.getCodigo());

        Map<Integer, Suscripcion> mapaMensualistas = new HashMap<>();
        if (mensualistas != null) {
            for (Suscripcion s : mensualistas) {
                if (s.getLugarFijo() != null && s.getLugarFijo().getCodigo() != null) {
                    mapaMensualistas.put(s.getLugarFijo().getCodigo(), s);
                }
            }
        }

        Map<Integer, Reserva> mapaOcupacion = new HashMap<>();
        Map<Integer, Reserva> mapaPendientes = new HashMap<>();
        for (Reserva r : reservasActivas) {
            if (r.getLugar() != null && r.getLugar().getCodigo() != null) {
                if (r.getEstado() == EstadoReserva.EN_CURSO || r.getEstado() == EstadoReserva.SALIDA_PARCIAL) {
                    mapaOcupacion.put(r.getLugar().getCodigo(), r);
                } else if (r.getEstado() == EstadoReserva.PENDIENTE) {
                    mapaPendientes.putIfAbsent(r.getLugar().getCodigo(), r);
                }
            }
        }

        List<BoxEstadoDTO> boxes = lugares.stream()
            .map(l -> BoxEstadoDTO.from(
                l,
                mapaOcupacion.get(l.getCodigo()),
                mapaPendientes.get(l.getCodigo()),
                mapaMensualistas.get(l.getCodigo())
            ))
            .toList();

        List<LugarOficinaDTO> lugaresDisponiblesMensualista = lugares.stream()
            .filter(l -> l.getFechaBaja() == null
                && !"Inactivo".equalsIgnoreCase(l.getDescripcion())
                && !mapaMensualistas.containsKey(l.getCodigo())
                && !mapaOcupacion.containsKey(l.getCodigo()))
            .map(LugarOficinaDTO::fromEntity)
            .toList();

        List<UsuarioOficinaDTO> clientesActivos = usuarioService.obtenerTodos().stream()
            .filter(u -> u.getFechaBaja() == null && u.getRol() == RolesUsuario.CLIENTE)
            .map(UsuarioOficinaDTO::fromEntity)
            .toList();

        List<TipoPlanOficinaDTO> planesMensualistas = tipoPlanService.obtenerTodosLosTiposDePlan().stream()
            .filter(p -> p.getFechaBaja() == null && p.isIncluyeBoxMensual())
            .map(TipoPlanOficinaDTO::fromEntity)
            .toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("sinAsignacion", false);
        data.put("cocherasAutorizadas", autorizadas.stream().map(CocheraOficinaDTO::fromEntity).toList());
        data.put("cocheraActual", CocheraOficinaDTO.fromEntity(cocheraActual));
        data.put("boxes", boxes);
        data.put("reservasActivas", reservasActivas.stream().map(ReservaEncargadoDTO::fromEntity).toList());
        data.put("cuposCochera", cupos);
        data.put("lugaresActivos", lugaresActivos);
        data.put("lugaresDisponiblesCupos", lugaresDisponiblesCupos);
        data.put("mensualistasCochera", mensualistas != null ? mensualistas.stream().map(SuscripcionOficinaDTO::fromEntity).toList() : List.of());
        data.put("lugaresDisponiblesMensualista", lugaresDisponiblesMensualista);
        data.put("clientesActivos", clientesActivos);
        data.put("planesMensualistas", planesMensualistas);

        JsonResponseUtil.enviarOk(response, data);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/cupos".equals(path)) {
                CuposRequest body = JsonResponseUtil.leerBody(request, CuposRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                int cupoMens = body.cupoMensualistas != null ? body.cupoMensualistas : 0;
                cocheraService.configurarCuposPorCochera(cochera.getCodigo(), body.cuposPorTipoEstadia, cupoMens);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Cupos de cochera actualizados correctamente."));
                return;
            }

            if ("/mensualistas".equals(path)) {
                MensualistaRequest body = JsonResponseUtil.leerBody(request, MensualistaRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                if (body.numeroUsuario == null || body.codigoPlan == null || body.codigoLugar == null) {
                    throw new IllegalArgumentException("numeroUsuario, codigoPlan y codigoLugar son obligatorios.");
                }
                RolesUsuario rol = (RolesUsuario) request.getAttribute(JwtUtil.ATTR_ROL);
                ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlanPorOperador(
                    body.numeroUsuario, body.codigoPlan, cochera.getCodigo(), body.codigoLugar, rol
                );
                JsonResponseUtil.enviarCreado(response, resultado);
                return;
            }

            if ("/lugares".equals(path)) {
                LugarEncargadoRequest body = JsonResponseUtil.leerBody(request, LugarEncargadoRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                if (body.numeroPiso == null) {
                    throw new IllegalArgumentException("numeroPiso es obligatorio.");
                }
                Cochera entidadCochera = cocheraRepo.buscarPorClave(cochera.getCodigo());
                Lugar nuevo = new Lugar(null, body.descripcion, body.numeroPiso, entidadCochera);
                lugarService.registrarLugar(nuevo);
                JsonResponseUtil.enviarCreado(response, LugarOficinaDTO.fromEntity(nuevo));
                return;
            }

            if (path != null && path.matches("^/lugares/\\d+/baja$")) {
                String[] partes = path.substring(1).split("/");
                int codigoLugar = Integer.parseInt(partes[1]);
                LugarEncargadoRequest body = JsonResponseUtil.leerBody(request, LugarEncargadoRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                lugarService.darDeBajaLugarEnCochera(codigoLugar, cochera.getCodigo());
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Box #" + codigoLugar + " dado de baja correctamente."));
                return;
            }

            if ("/reservas/ingreso".equals(path)) {
                ReservaOperacionRequest body = JsonResponseUtil.leerBody(request, ReservaOperacionRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                if (esEntradaMensualista(body.codigoQR)) {
                    AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
                        body.codigoQR, "INGRESO", cochera.getCodigo()
                    );
                    JsonResponseUtil.enviarOk(response, acceso);
                } else {
                    ReservaId idReserva = construirReservaId(body);
                    reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
                    reservaService.registrarIngreso(idReserva);
                    JsonResponseUtil.enviarOk(response, Map.of(
                        "barreraAbierta", true,
                        "mensaje", "¡Ingreso registrado! Barrera abierta para la patente " + idReserva.getPatenteVehiculo()
                    ));
                }
                return;
            }

            if ("/reservas/salida".equals(path)) {
                ReservaOperacionRequest body = JsonResponseUtil.leerBody(request, ReservaOperacionRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                if (esEntradaMensualista(body.codigoQR)) {
                    AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
                        body.codigoQR, "SALIDA", cochera.getCodigo()
                    );
                    JsonResponseUtil.enviarOk(response, acceso);
                } else {
                    ReservaId idReserva = construirReservaId(body);
                    reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
                    boolean esDefinitiva = body.esDefinitiva == null || body.esDefinitiva;
                    SalidaDTO salida = reservaService.procesarIntentoSalida(idReserva, esDefinitiva);
                    JsonResponseUtil.enviarOk(response, salida);
                }
                return;
            }

            if ("/reservas/cobrar-manual".equals(path)) {
                ReservaOperacionRequest body = JsonResponseUtil.leerBody(request, ReservaOperacionRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                ReservaId idReserva = construirReservaId(body);
                reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
                TipoPago tipoPago = (body.tipoPago != null && !body.tipoPago.trim().isEmpty())
                    ? TipoPago.valueOf(body.tipoPago.trim().toUpperCase())
                    : TipoPago.EFECTIVO;
                SalidaDTO cobro = reservaService.cobrarYLiberarBarrera(idReserva, tipoPago);
                JsonResponseUtil.enviarOk(response, cobro);
                return;
            }

            if ("/reservas/qr-mp".equals(path)) {
                ReservaOperacionRequest body = JsonResponseUtil.leerBody(request, ReservaOperacionRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                ReservaId idReserva = construirReservaId(body);
                reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
                Reserva reserva = reservaService.obtenerReservaConDeudaPendiente(idReserva);
                Pago pagoPendiente = reserva.getPagoSaldo();

                MercadoPagoService mpService = new MercadoPagoService();
                String urlCheckout = mpService.crearPreferencia(
                    "Excedente Estadía - " + idReserva.getPatenteVehiculo(),
                    pagoPendiente.getMonto(),
                    pagoPendiente.getNumero(),
                    reserva.getUsuario().getMail()
                );

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("idPago", pagoPendiente.getNumero());
                data.put("monto", pagoPendiente.getMonto());
                data.put("urlCheckout", urlCheckout);
                JsonResponseUtil.enviarOk(response, data);
                return;
            }

            if ("/reservas/liberar-mp".equals(path)) {
                ReservaOperacionRequest body = JsonResponseUtil.leerBody(request, ReservaOperacionRequest.class);
                Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
                ReservaId idReserva = construirReservaId(body);
                reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
                SalidaDTO salida = reservaService.liberarBarreraPorPagoMP(idReserva);
                JsonResponseUtil.enviarOk(response, salida);
                return;
            }

            if ("/barrera".equals(path)) {
                manejarBarreraTotem(request, response);
                return;
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (SecurityException e) {
            AppLogger.warn("[API_ENCARGADO] Acceso o firma QR denegada en " + (path != null ? path : "") + ": " + e.getMessage());
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            if ("/barrera".equals(path) || (path != null && path.startsWith("/reservas/"))) {
                AppLogger.warn("[API_ENCARGADO] Lectura QR o parámetro inválido en " + path + ": " + e.getMessage());
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST /api/v1/encargado" + (path != null ? path : ""), e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Ocurrió un error al procesar la operación de cochera.");
        }
    }

    private void manejarBarreraTotem(HttpServletRequest request, HttpServletResponse response) throws IOException {
        BarreraRequest body = JsonResponseUtil.leerBody(request, BarreraRequest.class);
        Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, true);

        String qrBruto = (body.codigoQR != null && !body.codigoQR.trim().isEmpty())
            ? body.codigoQR.trim()
            : ((body.codigoQRoPatente != null && !body.codigoQRoPatente.trim().isEmpty())
                ? body.codigoQRoPatente.trim()
                : null);

        if (qrBruto == null) {
            throw new IllegalArgumentException("El tótem nocturno exige escanear un Pase QR firmado válido.");
        }

        boolean esTokenReserva = QrTokenUtil.pareceTokenReserva(qrBruto);
        boolean esMensualista = !esTokenReserva && (
            "MENSUALISTA".equalsIgnoreCase(body.tipoAcceso)
            || qrBruto.toUpperCase().startsWith("SUSC|")
            || !qrBruto.contains("|"));

        if (esMensualista) {
            // Tótem desatendido: exige firma HMAC-SHA256 estricta (exigirQrFirmado = true)
            AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
                qrBruto, body.operacion, cochera.getCodigo(), true
            );
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("accion", "ABRIR_BARRERA");
            data.put("mensualista", true);
            data.put("enPeriodoDeGracia", acceso.isEnPeriodoDeGracia());
            data.put("patente", acceso.getPatente());
            data.put("codigoLugarFijo", acceso.getCodigoLugarFijo());
            data.put("mensaje", acceso.getMensaje());
            JsonResponseUtil.enviarOk(response, data);
            return;
        }

        ReservaId idReserva = QrTokenUtil.validarYDecodificar(qrBruto);
        reservaService.validarReservaPerteneceACochera(idReserva, cochera.getCodigo());
        String patente = idReserva.getPatenteVehiculo();

        if ("INGRESO".equalsIgnoreCase(body.operacion)) {
            reservaService.registrarIngreso(idReserva);
            JsonResponseUtil.enviarOk(response, Map.of(
                "accion", "ABRIR_BARRERA",
                "mensaje", "Ingreso autorizado para " + patente + ". ¡Bienvenido!"
            ));
        } else if ("SALIDA".equalsIgnoreCase(body.operacion)) {
            boolean esDefinitiva = body.esDefinitiva == null || body.esDefinitiva;
            SalidaDTO resultado = reservaService.procesarIntentoSalida(idReserva, esDefinitiva);
            if (!resultado.isBarreraAbierta()) {
                try {
                    Reserva reserva = reservaService.obtenerReservaConDeudaPendiente(idReserva);
                    Pago pagoPendiente = reserva.getPagoSaldo();
                    MercadoPagoService mpService = new MercadoPagoService();
                    String urlCheckout = mpService.crearPreferencia(
                        "Excedente Nocturno - " + patente,
                        pagoPendiente.getMonto(),
                        pagoPendiente.getNumero(),
                        reserva.getUsuario().getMail()
                    );
                    Map<String, Object> cobro = new LinkedHashMap<>();
                    cobro.put("accion", "COBRAR");
                    cobro.put("monto", pagoPendiente.getMonto());
                    cobro.put("idPago", pagoPendiente.getNumero());
                    cobro.put("urlCheckout", urlCheckout);
                    cobro.put("mensaje", resultado.getMensaje());
                    JsonResponseUtil.enviarStatus(response, HttpServletResponse.SC_PAYMENT_REQUIRED, cobro);
                } catch (Exception mpEx) {
                    AppLogger.error("No se pudo generar el QR MP en tótem REST para " + patente, mpEx);
                    JsonResponseUtil.enviarError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "Excedente detectado, pero no se pudo conectar con Mercado Pago.");
                }
            } else {
                JsonResponseUtil.enviarOk(response, Map.of(
                    "accion", "ABRIR_BARRERA",
                    "mensaje", resultado.getMensaje()
                ));
            }
        } else if ("LIBERAR_POR_MP".equalsIgnoreCase(body.operacion)) {
            SalidaDTO resultado = reservaService.liberarBarreraPorPagoMP(idReserva);
            JsonResponseUtil.enviarOk(response, Map.of(
                "accion", "ABRIR_BARRERA",
                "mensaje", resultado.getMensaje()
            ));
        } else {
            throw new IllegalArgumentException("Operación de barrera no reconocida.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || !path.matches("^/lugares/\\d+$")) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
                return;
            }
            int codigoLugar = Integer.parseInt(path.substring("/lugares/".length()));
            LugarEncargadoRequest body = JsonResponseUtil.leerBody(request, LugarEncargadoRequest.class);
            Cochera cochera = validarYAutorizarCochera(request, body.codigoCochera, false);
            if (body.numeroPiso == null || body.descripcion == null || body.descripcion.trim().isEmpty()) {
                throw new IllegalArgumentException("numeroPiso y descripcion son obligatorios.");
            }
            Cochera entidadCochera = cocheraRepo.buscarPorClave(cochera.getCodigo());
            Lugar datos = new Lugar(codigoLugar, body.descripcion.trim(), body.numeroPiso, entidadCochera);
            lugarService.actualizarLugarEnCochera(codigoLugar, datos, cochera.getCodigo());
            JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Box #" + codigoLugar + " actualizado correctamente."));
        } catch (SecurityException e) {
            AppLogger.warn("[API_ENCARGADO] Acceso o firma QR denegada en " + (path != null ? path : "") + ": " + e.getMessage());
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            if ("/barrera".equals(path) || (path != null && path.startsWith("/reservas/"))) {
                AppLogger.warn("[API_ENCARGADO] Lectura QR o parámetro inválido en " + path + ": " + e.getMessage());
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT /api/v1/encargado", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el lugar de la cochera.");
        }
    }
}
