package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.ResultadoCancelacionDTO;
import estacionamiento.dto.api.ApiRequests;
import estacionamiento.dto.api.ReservaApiDTO;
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
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet(urlPatterns = { "/api/v1/reservas", "/api/v1/reservas/*" })
public class ReservaApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private ReservaService reservaService;
    private PagoService pagoService;
    private UsuarioService usuarioService;

    @Override
    public void init() throws ServletException {
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        PagoRepositoryMySQL pagoRepo = new PagoRepositoryMySQL();

        SuscripcionService suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            usuarioRepo,
            new TipoPlanRepositoryMySQL(),
            new PrecioHistoricoTPRepositoryMySQL(),
            new PagoSuscripcionRepositoryMySQL()
        );

        this.reservaService = new ReservaService(
            new ReservaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            new VehiculoRepositoryMySQL(),
            usuarioRepo,
            new TipoEstadiaRepositoryMySQL(),
            new PrecioHistoricoTVRepositoryMySQL(),
            suscripcionService,
            pagoRepo,
            new NotificacionService(),
            new CocheraTipoEstadiaRepositoryMySQL()
        );
        this.pagoService = new PagoService(pagoRepo);
        this.usuarioService = new UsuarioService(usuarioRepo);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            List<Reserva> reservas = reservaService.obtenerReservasPorUsuario(userId);
            List<ReservaApiDTO> dtos = new ArrayList<>();
            if (reservas != null) {
                for (Reserva r : reservas) {
                    dtos.add(ReservaApiDTO.fromEntity(r));
                }
            }
            JsonResponseUtil.enviarOk(response, dtos);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/reservas", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudieron obtener tus reservas.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = request.getPathInfo();
        if (pathInfo != null && pathInfo.length() > 1 && pathInfo.endsWith("/")) {
            pathInfo = pathInfo.substring(0, pathInfo.length() - 1);
        }
        if ("/cancelar".equals(pathInfo)) {
            manejarCancelacion(request, response);
            return;
        }
        if ("/pagar-pendiente".equals(pathInfo)) {
            manejarPagarPendiente(request, response);
            return;
        }
        if (pathInfo != null && !"/".equals(pathInfo)) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
            return;
        }

        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.CrearReservaRequest body = JsonResponseUtil.leerBody(request, ApiRequests.CrearReservaRequest.class);

            if (body.getIdCochera() == null || body.getIdTipoEstadia() == null
                    || body.getFechaDesde() == null || body.getFechaHasta() == null) {
                throw new IllegalArgumentException("patente, idCochera, idTipoEstadia, fechaDesde y fechaHasta son obligatorios.");
            }

            Reserva reserva = reservaService.generarReserva(
                body.getPatente(),
                userId,
                body.getIdCochera(),
                body.getIdTipoEstadia(),
                body.getFechaDesde(),
                body.getFechaHasta()
            );

            boolean bonificada = pagoService.esBonificado(reserva.getPagoSenia());
            String urlCheckout = null;
            if (!bonificada) {
                Usuario cliente = usuarioService.buscarPorNumero(userId);
                MercadoPagoService mpService = new MercadoPagoService();
                urlCheckout = mpService.crearPreferencia(
                    "Seña Reserva Cochera - " + reserva.getVehiculo().getPatente(),
                    reserva.getPagoSenia().getMonto(),
                    reserva.getPagoSenia().getNumero(),
                    cliente.getMail()
                );
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("reserva", ReservaApiDTO.fromEntity(reserva));
            data.put("bonificada", bonificada);
            data.put("urlCheckout", urlCheckout);

            JsonResponseUtil.enviarCreado(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/reservas", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la reserva.");
        }
    }

    private void manejarCancelacion(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.CancelarReservaRequest body = JsonResponseUtil.leerBody(request, ApiRequests.CancelarReservaRequest.class);

            if (body.getPatente() == null || body.getIdTipoEstadia() == null || body.getFechaDesde() == null) {
                throw new IllegalArgumentException("patente, idTipoEstadia y fechaDesde son obligatorios para cancelar.");
            }

            ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente(
                body.getPatente(),
                userId,
                body.getIdTipoEstadia(),
                body.getFechaDesde()
            );

            JsonResponseUtil.enviarOk(response, resultado);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/reservas/cancelar", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo cancelar la reserva.");
        }
    }

    private void manejarPagarPendiente(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.PagarPendienteRequest body = JsonResponseUtil.leerBody(
                request, ApiRequests.PagarPendienteRequest.class
            );

            if (body.getIdPago() == null || body.getIdPago() <= 0) {
                throw new IllegalArgumentException("Debe indicar un idPago válido.");
            }

            // Anti-IDOR + validación de estado PENDIENTE en PagoService
            Pago pagoPendiente = pagoService.obtenerPagoPendienteDeUsuario(body.getIdPago(), userId);
            Usuario cliente = usuarioService.buscarPorNumero(userId);

            // SEC-17: concepto construido exclusivamente server-side
            String conceptoServer = "Pago Reserva #" + pagoPendiente.getNumero();

            MercadoPagoService mpService = new MercadoPagoService();
            String urlCheckout = mpService.crearPreferencia(
                conceptoServer,
                pagoPendiente.getMonto(),
                pagoPendiente.getNumero(),
                cliente.getMail()
            );

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("idPago", pagoPendiente.getNumero());
            data.put("urlCheckout", urlCheckout);

            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/reservas/pagar-pendiente", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo iniciar el pago pendiente en Mercado Pago.");
        }
    }
}
