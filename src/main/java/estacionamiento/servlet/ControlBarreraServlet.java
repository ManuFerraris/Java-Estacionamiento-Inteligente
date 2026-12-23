package estacionamiento.servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.SalidaDTO;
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
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.QrTokenUtil;
import estacionamiento.service.MercadoPagoService;
import estacionamiento.service.NotificacionService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/api/control-barrera")
public class ControlBarreraServlet extends HttpServlet {
    
	private static final long serialVersionUID = 1L;

    private ReservaService reservaService;
    private SuscripcionService suscripcionService;
    private AsignacionCocheraService asignacionService;
    private CocheraService cocheraService;
    private VehiculoRepositoryMySQL vehiculoRepo;
    private TipoEstadiaRepositoryMySQL tipoEstadiaRepo;
    private ReservaRepositoryMySQL reservaRepo;
    private PagoRepositoryMySQL pagoRepo;
    private NotificacionService notiService;

    @Override
    public void init() throws ServletException {
    	this.vehiculoRepo = new VehiculoRepositoryMySQL();
        this.tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        this.reservaRepo = new ReservaRepositoryMySQL();
        this.pagoRepo = new PagoRepositoryMySQL();
        this.notiService = new NotificacionService();
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        CocheraTipoEstadiaRepositoryMySQL cocheraTipoEstadiaRepo = new CocheraTipoEstadiaRepositoryMySQL();

        this.asignacionService = new AsignacionCocheraService(
            new AsignacionCocheraRepositoryMySQL(),
            usuarioRepo,
            cocheraRepo
        );
        this.cocheraService = new CocheraService(
            cocheraRepo,
            cocheraTipoEstadiaRepo,
            lugarRepo,
            this.tipoEstadiaRepo
        );
        
        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(), 
            usuarioRepo, 
            new TipoPlanRepositoryMySQL(), 
            new PrecioHistoricoTPRepositoryMySQL(), 
            new PagoSuscripcionRepositoryMySQL() 
        );
        
        this.reservaService = new ReservaService(
            this.reservaRepo, 
            lugarRepo, 
            this.vehiculoRepo, 
            usuarioRepo, 
            this.tipoEstadiaRepo, 
            new PrecioHistoricoTVRepositoryMySQL(), 
            this.suscripcionService,
            this.pagoRepo,
            this.notiService,
            cocheraTipoEstadiaRepo
        );
    }

    private Integer resolverCocheraAutorizadaTerminal(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;
        if (usuario == null) {
            throw new SecurityException("Terminal no autorizada.");
        }

        List<Cochera> autorizadas = (usuario.getRol() == RolesUsuario.ADMIN)
                ? cocheraService.obtenerTodasActivas()
                : asignacionService.obtenerCocherasDeEncargado(usuario.getNumero()).stream()
                        .filter(c -> c.getFechaBaja() == null)
                        .toList();

        if (autorizadas.isEmpty()) {
            throw new SecurityException("No tenés ninguna cochera activa asignada para operar la barrera.");
        }

        Integer cocheraTerminalId = (Integer) session.getAttribute("cocheraTerminalId");
        if (cocheraTerminalId != null) {
            for (Cochera c : autorizadas) {
                if (c.getCodigo() != null && c.getCodigo().equals(cocheraTerminalId)) {
                    return cocheraTerminalId;
                }
            }
            throw new SecurityException("La terminal ya no cuenta con autorización vigente sobre la cochera configurada.");
        }

        // Si el encargado no pasó previamente por /terminal-barrera, fijamos su primera cochera autorizada en sesión
        Integer primeraAutorizada = autorizadas.get(0).getCodigo();
        session.setAttribute("cocheraTerminalId", primeraAutorizada);
        return primeraAutorizada;
    }
    
    private boolean tienePermisoTerminal(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;
        return usuario != null && (usuario.getRol() == RolesUsuario.ADMIN || usuario.getRol() == RolesUsuario.ENCARGADO);
    }
    
    private String escaparJson(String texto) {
        if (texto == null) return "";
        return texto.replace("\\", "\\\\").replace("\"", "'").replace("\n", " ").replace("\r", "");
    }
    
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        if (!tienePermisoTerminal(request)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"error\": \"Terminal no autorizada. Inicie sesión con una cuenta de Encargado o Administrador.\"}");
            out.flush();
            return;
        }

        try {
            if ("verificarPago".equals(request.getParameter("accion"))) {
                int idPago = Integer.parseInt(request.getParameter("idPago"));
                EstadoPago estado = reservaService.consultarEstadoPago(idPago);
                response.setStatus(HttpServletResponse.SC_OK);
                out.print("{\"estado\": \"" + estado.name() + "\"}");
            } else {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                out.print("{\"error\": \"Acción GET no reconocida.\"}");
            }
        } catch (IllegalArgumentException e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"estado\": \"ERROR\", \"error\": \"" + escaparJson(e.getMessage()) + "\"}");
        } catch (Exception e) {
            AppLogger.error("Error al consultar estado de pago en terminal de barrera", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"estado\": \"ERROR\", \"error\": \"No se pudo consultar el estado del pago.\"}");
        } finally {
            out.flush();
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        
        if (!tienePermisoTerminal(request)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"error\": \"Terminal no autorizada. Inicie sesión con una cuenta de Encargado o Administrador.\"}");
            out.flush();
            return;
        }
        
        try {
            // Asociamos la operación a la cochera autorizada de la terminal en HttpSession (anti-IDOR SEC-05)
            Integer codigoCocheraTerminal = resolverCocheraAutorizadaTerminal(request);

            // Capturamos parámetros de la terminal automática nocturna (exige Pase QR firmado HMAC-SHA256, SEC-08)
            String operacion = request.getParameter("operacion"); // "INGRESO", "SALIDA" o "LIBERAR_POR_MP"
            String tipoAcceso = request.getParameter("tipoAcceso");
            String codigoQRoPatente = request.getParameter("codigoQRoPatente");
            String codigoQR = request.getParameter("codigoQR");

            String qrBruto = (codigoQR != null && !codigoQR.trim().isEmpty())
                    ? codigoQR.trim()
                    : ((codigoQRoPatente != null && !codigoQRoPatente.trim().isEmpty()) ? codigoQRoPatente.trim() : null);

            if (qrBruto == null) {
                throw new IllegalArgumentException(
                    "El tótem nocturno exige escanear un Pase QR firmado válido (Reserva o Mensualista)."
                );
            }

            // Flujo Mensualista: si es token compacto de reserva (payload.hmac), nunca pasa por mensualista
            boolean esTokenReserva = QrTokenUtil.pareceTokenReserva(qrBruto);
            boolean esFlujoMensualista = !esTokenReserva && (
                    "MENSUALISTA".equalsIgnoreCase(tipoAcceso)
                    || qrBruto.toUpperCase().startsWith("SUSC|")
                    || !qrBruto.contains("|"));

            if (esFlujoMensualista) {
                AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
                    qrBruto, operacion, codigoCocheraTerminal, true
                );

                response.setStatus(HttpServletResponse.SC_OK);
                out.print("{\"accion\": \"ABRIR_BARRERA\""
                        + ", \"mensualista\": true"
                        + ", \"enPeriodoDeGracia\": " + acceso.isEnPeriodoDeGracia()
                        + ", \"patente\": \"" + escaparJson(acceso.getPatente()) + "\""
                        + ", \"codigoLugarFijo\": " + (acceso.getCodigoLugarFijo() != null ? acceso.getCodigoLugarFijo() : "null")
                        + ", \"mensaje\": \"" + escaparJson(acceso.getMensaje()) + "\"}");
                return;
            }

            String paramDefinitiva = request.getParameter("esDefinitiva"); // Si es una salida temporal o definitiva
            boolean esDefinitiva = paramDefinitiva == null || Boolean.parseBoolean(paramDefinitiva);

            // Validamos firma HMAC-SHA256 en tiempo constante del token QR compacto antes de operar
            ReservaId idReserva = QrTokenUtil.validarYDecodificar(qrBruto);
            String patente = idReserva.getPatenteVehiculo();
            reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraTerminal);
            
            if ("INGRESO".equals(operacion)) {
                reservaService.registrarIngreso(idReserva);
                response.setStatus(HttpServletResponse.SC_OK);
                out.print("{\"accion\": \"ABRIR_BARRERA\", \"mensaje\": \"Ingreso autorizado para " + escaparJson(patente) + ". ¡Bienvenido!\"}");

            } else if ("SALIDA".equals(operacion)) {
                SalidaDTO resultado = reservaService.procesarIntentoSalida(idReserva, esDefinitiva);

                if (!resultado.isBarreraAbierta()) {
                    // Obtenemos la deuda recién generada/pendiente y creamos el QR de Mercado Pago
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

                        response.setStatus(HttpServletResponse.SC_PAYMENT_REQUIRED); // HTTP 402
                        out.print("{\"accion\": \"COBRAR\""
                                + ", \"monto\": " + pagoPendiente.getMonto()
                                + ", \"idPago\": " + pagoPendiente.getNumero()
                                + ", \"urlCheckout\": \"" + escaparJson(urlCheckout) + "\""
                                + ", \"mensaje\": \"" + escaparJson(resultado.getMensaje()) + "\"}");
                    } catch (Exception mpEx) {
                        AppLogger.error("No se pudo generar el QR de Mercado Pago en tótem nocturno para " + patente, mpEx);
                        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                        out.print("{\"error\": \"Excedente detectado ($" + resultado.getMontoDeuda() + "), pero no se pudo conectar con Mercado Pago. Comuniqúese con la guardia remota.\"}");
                    }
                } else {
                    response.setStatus(HttpServletResponse.SC_OK);
                    out.print("{\"accion\": \"ABRIR_BARRERA\", \"mensaje\": \"" + escaparJson(resultado.getMensaje()) + "\"}");
                }

            } else if ("LIBERAR_POR_MP".equals(operacion)) {
                // Valida en MySQL que el Webhook realmente haya acreditado el pago antes de levantar la barrera
                SalidaDTO resultado = reservaService.liberarBarreraPorPagoMP(idReserva);
                response.setStatus(HttpServletResponse.SC_OK);
                out.print("{\"accion\": \"ABRIR_BARRERA\", \"mensaje\": \"" + escaparJson(resultado.getMensaje()) + "\"}");

            } else {
                throw new IllegalArgumentException("Operación de barrera no reconocida.");
            }

        } catch (SecurityException e) {
            AppLogger.warn("[BARRERA] Acceso denegado por firma QR o autorización inválida: " + e.getMessage());
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"error\": \"" + escaparJson(e.getMessage()) + "\"}");
        } catch (IllegalArgumentException e) {
            AppLogger.warn("[BARRERA] Solicitud QR rechazada: " + e.getMessage());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"error\": \"" + escaparJson(e.getMessage()) + "\"}");
        } catch (Exception e) {
            AppLogger.error("Error interno en el servidor de cocheras durante la operación del tótem nocturno", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"error\": \"Error interno en el servidor de cocheras.\"}");
        } finally {
            out.flush();
        }
    }
    
}
