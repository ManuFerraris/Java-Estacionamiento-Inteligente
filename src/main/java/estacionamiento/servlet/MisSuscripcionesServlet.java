package estacionamiento.servlet;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Usuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Vehiculo;
import estacionamiento.dto.ResultadoCambioPlanDTO;

import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;

import estacionamiento.service.SuscripcionService;
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.service.TipoPlanService;
import estacionamiento.service.VehiculoService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.QrSignatureUtil;
import estacionamiento.service.MercadoPagoService;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/mis-suscripciones-user")
public class MisSuscripcionesServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;
    
    private SuscripcionService suscripcionService;
    private TipoPlanService tipoPlanService;
    private PagoSuscripcionService pagoService;
    private VehiculoService vehiculoService;
    private MercadoPagoService mpService;

    @Override
    public void init() throws ServletException {
        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(), 
            new UsuarioRepositoryMySQL(), 
            new TipoPlanRepositoryMySQL(), 
            new PrecioHistoricoTPRepositoryMySQL(), 
            new PagoSuscripcionRepositoryMySQL()
        );
        this.tipoPlanService = new TipoPlanService(new TipoPlanRepositoryMySQL());
        this.pagoService = new PagoSuscripcionService(new PagoSuscripcionRepositoryMySQL());
        this.vehiculoService = new VehiculoService(new VehiculoRepositoryMySQL());
        this.mpService = new MercadoPagoService();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");
        if (cliente == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        try {
            Suscripcion activa = suscripcionService.obtenerActivaPorUsuario(cliente.getNumero());
            request.setAttribute("suscripcionActiva", activa);

            List<PagoSuscripcion> pendientes = pagoService.obtenerPendientesPorUsuario(cliente.getNumero());
            request.setAttribute("pagosPendientes", pendientes);

            List<TipoPlan> planes = tipoPlanService.obtenerTodosLosTiposDePlan();
            request.setAttribute("listaPlanes", planes);

            Map<Integer, BigDecimal> preciosVigentes = suscripcionService.obtenerPreciosVigentesPorPlan();
            request.setAttribute("preciosVigentesPorPlan", preciosVigentes);

            List<Vehiculo> misVehiculos = vehiculoService.obtenerVehiculosPorUsuario(cliente.getNumero());
            request.setAttribute("misVehiculos", misVehiculos);

            // Emitimos los Pases QR mensualistas firmados server-side con HMAC-SHA256 (SEC-08)
            Map<String, String> qrsMensualistaPorPatente = new LinkedHashMap<>();
            if (activa != null && activa.getId() != null
                    && activa.getCocheraFija() != null && activa.getLugarFijo() != null
                    && misVehiculos != null) {
                for (Vehiculo v : misVehiculos) {
                    if (v != null && v.getPatente() != null && !v.getPatente().trim().isEmpty()) {
                        String qrFirmado = QrSignatureUtil.firmarQrMensualista(
                            activa.getId().getNumero(),
                            activa.getId().getCodigo(),
                            v.getPatente()
                        );
                        qrsMensualistaPorPatente.put(v.getPatente(), qrFirmado);
                    }
                }
            }
            request.setAttribute("qrsMensualistaPorPatente", qrsMensualistaPorPatente);

            request.getRequestDispatcher("/WEB-INF/views/misSuscripciones.jsp").forward(request, response);
            
        } catch (Exception e) {
        	AppLogger.error("Error crítico al cargar la información de suscripciones para el usuario: " + (cliente != null ? cliente.getNombre() : "Desconocido"), e);
            request.setAttribute("error", "Ocurrió un error al cargar la información de tus suscripciones.");
            request.getRequestDispatcher("/WEB-INF/views/misSuscripciones.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");
        if (cliente == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        String accion = request.getParameter("accion");

        try {
            if ("contratar".equals(accion)) {
                int codigoPlan = Integer.parseInt(request.getParameter("codigoPlan"));
                ResultadoCambioPlanDTO resultado = suscripcionService.contratarOCambiarPlanCliente(
                    cliente.getNumero(), codigoPlan
                );
                request.getSession().setAttribute("exito", resultado.getMensaje());

            } else if ("cancelarDowngrade".equals(accion)) {
                suscripcionService.cancelarDowngradeProgramado(cliente.getNumero());
                request.getSession().setAttribute(
                    "exito",
                    "El cambio de plan programado fue cancelado. Mantendrás tu plan actual en el próximo ciclo."
                );

            } else if ("pagar".equals(accion)) {
            	Integer idPagoSuscripcion = Integer.parseInt(request.getParameter("idPagoSuscripcion"));
                PagoSuscripcion pago = pagoService.buscarComprobanteValidado(idPagoSuscripcion);
                if (pago.getSuscripcion() == null
                        || pago.getSuscripcion().getUsuario() == null
                        || !pago.getSuscripcion().getUsuario().getNumero().equals(cliente.getNumero())) {
                    throw new IllegalArgumentException("No tenés permisos para abonar el comprobante solicitado.");
                }
                
                String linkMercadoPago = mpService.crearPreferenciaSuscripcion(pago);
                response.sendRedirect(linkMercadoPago);
                return;
            }

        } catch (IllegalArgumentException e) {
            request.getSession().setAttribute("error", e.getMessage());
        } catch (Exception e) {
        	AppLogger.error("Error inesperado procesando la operación de suscripción (acción: " + accion + ")", e);
            request.getSession().setAttribute("error", "Error inesperado procesando la operación.");
        }
        
        // Redireccion para evitar el reenvío de formulario (Patrón PRG)
        response.sendRedirect(request.getContextPath() + "/mis-suscripciones-user");
    }
}