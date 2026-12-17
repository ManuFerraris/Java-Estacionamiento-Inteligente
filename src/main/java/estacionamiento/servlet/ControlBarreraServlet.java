package estacionamiento.servlet;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.SalidaDTO;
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

import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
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
        
        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(), 
            new UsuarioRepositoryMySQL(), 
            new TipoPlanRepositoryMySQL(), 
            new PrecioHistoricoTPRepositoryMySQL(), 
            new PagoSuscripcionRepositoryMySQL() 
        );
        
        this.reservaService = new ReservaService(
            this.reservaRepo, 
            new LugarRepositoryMySQL(), 
            this.vehiculoRepo, 
            new UsuarioRepositoryMySQL(), 
            this.tipoEstadiaRepo, 
            new PrecioHistoricoTVRepositoryMySQL(), 
            this.suscripcionService,
            this.pagoRepo,
            this.notiService,
            new CocheraTipoEstadiaRepositoryMySQL()
        );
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
        } catch (Exception e) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"estado\": \"ERROR\", \"error\": \"" + escaparJson(e.getMessage()) + "\"}");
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
            // Capturamos el nuevo parámetro que nos dice qué hacer
            String operacion = request.getParameter("operacion"); // "INGRESO" o "SALIDA"
            String tipoAcceso = request.getParameter("tipoAcceso");
            String codigoQRoPatente = request.getParameter("codigoQRoPatente");
            String codigoQR = request.getParameter("codigoQR");
            String patenteParam = request.getParameter("patente");
            String numeroTipoEstadiaParam = request.getParameter("numeroTipoEstadia");
            String fechaDesdeParam = request.getParameter("fechaDesde");

            // Flujo Mensualista: QR SUSC|ID_USUARIO|CODIGO_PLAN|PATENTE o patente directa (sin reserva eventual)
            boolean esFlujoMensualista = "MENSUALISTA".equalsIgnoreCase(tipoAcceso)
                    || (codigoQRoPatente != null && !codigoQRoPatente.trim().isEmpty())
                    || (codigoQR != null && codigoQR.trim().toUpperCase().startsWith("SUSC|"))
                    || (patenteParam != null && !patenteParam.trim().isEmpty()
                        && (numeroTipoEstadiaParam == null || numeroTipoEstadiaParam.trim().isEmpty())
                        && (fechaDesdeParam == null || fechaDesdeParam.trim().isEmpty()));

            if (esFlujoMensualista) {
                String entradaMensualista = (codigoQRoPatente != null && !codigoQRoPatente.trim().isEmpty())
                        ? codigoQRoPatente
                        : ((codigoQR != null && !codigoQR.trim().isEmpty()) ? codigoQR : patenteParam);

                Integer codigoCocheraOpcional = null;
                String codigoCocheraParam = request.getParameter("codigoCochera");
                if (codigoCocheraParam != null && !codigoCocheraParam.trim().isEmpty()) {
                    codigoCocheraOpcional = Integer.parseInt(codigoCocheraParam.trim());
                }

                AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
                    entradaMensualista, operacion, codigoCocheraOpcional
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
            
            String patente = patenteParam.trim();
            Integer numeroUsuario = Integer.parseInt(request.getParameter("numeroUsuario").trim());
            Integer numeroTipoEstadia = Integer.parseInt(numeroTipoEstadiaParam.trim());
            LocalDateTime fechaDesde = LocalDateTime.parse(fechaDesdeParam.trim());
            
            // Mi DEBUG
            System.out.println("==== MI DEBUG DE DATOS PARA BUSCAR EN MYSQL ====");
            System.out.println("Patente: [" + patente + "]");
            System.out.println("Usuario: [" + numeroUsuario + "]");
            System.out.println("Tipo Estadia: [" + numeroTipoEstadia + "]");
            System.out.println("Fecha Desde: [" + fechaDesde + "]");
            
            ReservaId idReserva = new ReservaId(patente, numeroUsuario, numeroTipoEstadia, fechaDesde);
            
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

        } catch (IllegalArgumentException e) {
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
