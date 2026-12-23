package estacionamiento.servlet;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.PoliticaReservaPlanDTO;
import estacionamiento.dto.ResultadoCancelacionDTO;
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
import estacionamiento.service.MercadoPagoService;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.PagoService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.QrTokenUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/mis-reservas-user")
public class MisReservasServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;
    
    private ReservaService reservaService;
    private VehiculoRepositoryMySQL vehiculoRepo;
    private TipoEstadiaRepositoryMySQL tipoEstadiaRepo;
    private ReservaRepositoryMySQL reservaRepo;
    private CocheraRepositoryMySQL cocheraRepo;
    private PagoRepositoryMySQL pagoRepo;
    private PagoService pagoService;
    private NotificacionService notiService;

    @Override
    public void init() throws ServletException {
        this.vehiculoRepo = new VehiculoRepositoryMySQL();
        this.tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        this.reservaRepo = new ReservaRepositoryMySQL();
        this.cocheraRepo = new CocheraRepositoryMySQL();
        this.pagoRepo = new PagoRepositoryMySQL();
        
        SuscripcionService suscripcionService = new SuscripcionService(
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
            suscripcionService,
            this.pagoRepo,
            this.notiService,
            new CocheraTipoEstadiaRepositoryMySQL()
        );
        
        this.pagoService = new PagoService(this.pagoRepo);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");
        if (cliente == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        
        // Primera carga
        String accion = request.getParameter("accion");
        if ("verificarCupo".equals(accion)) {
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            try {
                int idCochera = Integer.parseInt(request.getParameter("idCochera"));
                int idTipoEstadia = Integer.parseInt(request.getParameter("idTipoEstadia"));
                LocalDateTime desde = LocalDateTime.parse(request.getParameter("fechaDesde"));
                LocalDateTime hasta = LocalDateTime.parse(request.getParameter("fechaHasta"));

                // Validamos ventana de anticipación según la suscripción del cliente en sesión (anti-IDOR)
                reservaService.validarVentanaAnticipacion(cliente.getNumero(), desde);

                boolean habilitado = reservaService.esModalidadHabilitadaEnCochera(idCochera, idTipoEstadia);
                long libres = habilitado
                        ? reservaService.consultarDisponibilidad(idCochera, idTipoEstadia, desde, hasta)
                        : 0L;
                response.getWriter().write("{\"disponibles\": " + libres + ", \"habilitado\": " + habilitado + "}");

            } catch (IllegalArgumentException e) {
                String msg = (e.getMessage() != null) ? e.getMessage().replace("\"", "'") : "Parámetros inválidos";
                response.getWriter().write("{\"disponibles\": -1, \"habilitado\": true, \"mensaje\": \"" + msg + "\"}");
            } catch (Exception e) {
            	AppLogger.error("Error al verificar cupo de cochera", e);
                response.getWriter().write("{\"disponibles\": 0, \"habilitado\": true, \"error\": \"Datos incompletos\"}");
            }
            return;
        }
        
        // carga de la vista
        try {
            List<Cochera> cocheras = cocheraRepo.obtenerTodos();
            request.setAttribute("cocheras", cocheras);

            List<TipoEstadia> tiposEstadia = tipoEstadiaRepo.obtenerTodos();
            request.setAttribute("tiposEstadia", tiposEstadia);

            List<Reserva> misReservas = reservaService.obtenerReservasPorUsuario(cliente.getNumero());
            request.setAttribute("misReservas", misReservas);

            // Firmamos los Pases QR server-side con token compacto HMAC-SHA256 (QrTokenUtil)
            Map<ReservaId, String> qrsFirmadosPorReserva = new HashMap<>();
            if (misReservas != null) {
                for (Reserva r : misReservas) {
                    if (r.getId() != null) {
                        qrsFirmadosPorReserva.put(r.getId(), QrTokenUtil.generarToken(r.getId()));
                    }
                }
            }
            request.setAttribute("qrsFirmadosPorReserva", qrsFirmadosPorReserva);

            List<Vehiculo> misVehiculos = vehiculoRepo.buscarPorUsuario(cliente.getNumero());
            request.setAttribute("misVehiculos", misVehiculos);

            PoliticaReservaPlanDTO politicaReserva = reservaService.obtenerPoliticaReservaParaUsuario(cliente.getNumero());
            request.setAttribute("politicaReserva", politicaReserva);

            request.getRequestDispatcher("/WEB-INF/views/misReservas.jsp").forward(request, response);
            
        } catch (Exception e) {
        	AppLogger.error("Fallo crítico al intentar cargar el panel de reservas del usuario " + cliente.getNombre(), e);
            request.setAttribute("error", "Error al cargar la información del módulo de reservas.");
            request.getRequestDispatcher("/WEB-INF/views/misReservas.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");
        if (cliente == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        
        try {
        	String accion = request.getParameter("accion");

            // Flujo de pago pendiente (SEC-17: concepto construido exclusivamente server-side)
            if ("pagarPendiente".equals(accion)) {
                Integer idPago = Integer.parseInt(request.getParameter("idPago"));

                Pago pagoPendiente = pagoService.obtenerPagoPendienteDeUsuario(idPago, cliente.getNumero());
                String conceptoServer = "Pago Reserva #" + pagoPendiente.getNumero();

                MercadoPagoService mpService = new MercadoPagoService();
                String urlCheckout = mpService.crearPreferencia(
                        conceptoServer,
                        pagoPendiente.getMonto(),
                        pagoPendiente.getNumero(),
                        cliente.getMail()
                );

                response.sendRedirect(urlCheckout);
                return;
            }

            if ("cancelar".equals(accion)) {
                String patente = request.getParameter("patente");
                Integer idTipoEstadia = Integer.parseInt(request.getParameter("idTipoEstadia"));
                LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));

                ResultadoCancelacionDTO resultadoCancelacion = reservaService.cancelarReservaCliente(
                    patente, cliente.getNumero(), idTipoEstadia, fechaDesde
                );
                request.getSession().setAttribute("exito", resultadoCancelacion.getMensaje());
                response.sendRedirect(request.getContextPath() + "/mis-reservas-user");
                return;
            }

            // Flujo de la nueva reserva
            String patente = request.getParameter("patente");
            Integer idCochera = Integer.parseInt(request.getParameter("idCochera"));
            Integer idTipoEstadia = Integer.parseInt(request.getParameter("idTipoEstadia"));
            LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));
            LocalDateTime fechaHasta = LocalDateTime.parse(request.getParameter("fechaHasta"));

            Reserva reserva = reservaService.generarReserva(
                    patente, cliente.getNumero(), idCochera, idTipoEstadia, fechaDesde, fechaHasta
            );

            if (pagoService.esBonificado(reserva.getPagoSenia())) {
                request.getSession().setAttribute("exito", "¡Reserva confirmada! (Beneficio Premium aplicado 100% Bonificado).");
                response.sendRedirect(request.getContextPath() + "/mis-reservas-user");
                return;
            }

            MercadoPagoService mpService = new MercadoPagoService();
            String urlCheckout = mpService.crearPreferencia(
                    "Seña Reserva Cochera - " + reserva.getVehiculo().getPatente(),
                    reserva.getPagoSenia().getMonto(),
                    reserva.getPagoSenia().getNumero(),
                    cliente.getMail()
            );

            response.sendRedirect(urlCheckout);
            return;
            
        } catch (IllegalArgumentException e) {
            // Mostramos al usuario el mensaje exacto de nuestras validaciones de negocio
            request.getSession().setAttribute("error", e.getMessage());
            response.sendRedirect(request.getContextPath() + "/mis-reservas-user");
            return;
        } catch (com.mercadopago.exceptions.MPApiException mpEx) {
            AppLogger.error("Error de API de Mercado Pago (HTTP " + mpEx.getApiResponse().getStatusCode() + ") al generar preferencia para usuario " + cliente.getNumero(), mpEx);
            
            request.getSession().setAttribute("error", "Error en la pasarela de pagos. Contacte al administrador.");
            response.sendRedirect(request.getContextPath() + "/mis-reservas-user");
            return;
        } catch (Exception e) {
            request.getSession().setAttribute("error", "Ocurrió un error inesperado al procesar la reserva.");
            AppLogger.error("Fallo crítico al intentar cargar el panel de reservas del usuario " + cliente.getNombre(), e);
            response.sendRedirect(request.getContextPath() + "/mis-reservas-user");
            return;
        }
    }
}
