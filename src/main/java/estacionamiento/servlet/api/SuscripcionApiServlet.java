package estacionamiento.servlet.api;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Vehiculo;
import estacionamiento.dto.PoliticaReservaPlanDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO.TipoOperacionPlan;
import estacionamiento.dto.api.ApiRequests;
import estacionamiento.dto.api.MiPlanApiDTO;
import estacionamiento.dto.api.TipoPlanApiDTO;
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
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.service.TipoPlanService;
import estacionamiento.service.VehiculoService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/suscripciones/*")
public class SuscripcionApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private SuscripcionService suscripcionService;
    private TipoPlanService tipoPlanService;
    private ReservaService reservaService;
    private PagoSuscripcionService pagoSuscripcionService;
    private VehiculoService vehiculoService;

    @Override
    public void init() throws ServletException {
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoSuscRepo = new PagoSuscripcionRepositoryMySQL();
        VehiculoRepositoryMySQL vehiculoRepo = new VehiculoRepositoryMySQL();
        TipoPlanRepositoryMySQL tipoPlanRepo = new TipoPlanRepositoryMySQL();

        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            usuarioRepo,
            tipoPlanRepo,
            new PrecioHistoricoTPRepositoryMySQL(),
            pagoSuscRepo
        );
        this.tipoPlanService = new TipoPlanService(tipoPlanRepo);
        this.reservaService = new ReservaService(
            new ReservaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            vehiculoRepo,
            usuarioRepo,
            new TipoEstadiaRepositoryMySQL(),
            new PrecioHistoricoTVRepositoryMySQL(),
            this.suscripcionService,
            new PagoRepositoryMySQL(),
            new NotificacionService(),
            new CocheraTipoEstadiaRepositoryMySQL()
        );
        this.pagoSuscripcionService = new PagoSuscripcionService(pagoSuscRepo);
        this.vehiculoService = new VehiculoService(vehiculoRepo);
    }

    private String normalizarPathInfo(String pathInfo) {
        if (pathInfo == null) {
            return "";
        }
        String limpio = pathInfo.trim();
        while (limpio.length() > 1 && limpio.endsWith("/")) {
            limpio = limpio.substring(0, limpio.length() - 1);
        }
        return limpio;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = normalizarPathInfo(request.getPathInfo());

        if ("/mi-plan".equals(pathInfo)) {
            manejarMiPlan(request, response);
        } else if ("/planes".equals(pathInfo)) {
            manejarListarPlanes(response);
        } else {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = normalizarPathInfo(request.getPathInfo());

        if ("/cambiar-plan".equals(pathInfo)) {
            manejarCambiarPlan(request, response);
        } else if ("/cancelar-downgrade".equals(pathInfo)) {
            manejarCancelarDowngrade(request, response);
        } else if ("/pagar-pendiente".equals(pathInfo)) {
            manejarPagarPendiente(request, response);
        } else {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        }
    }

    private void manejarMiPlan(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            Suscripcion activa = suscripcionService.obtenerActivaPorUsuario(userId);
            PoliticaReservaPlanDTO politica = reservaService.obtenerPoliticaReservaParaUsuario(userId);
            List<PagoSuscripcion> pendientes = pagoSuscripcionService.obtenerPendientesPorUsuario(userId);
            List<Vehiculo> vehiculos = vehiculoService.obtenerVehiculosPorUsuario(userId);

            MiPlanApiDTO dto = MiPlanApiDTO.construir(activa, politica, pendientes, vehiculos);
            JsonResponseUtil.enviarOk(response, dto);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/suscripciones/mi-plan", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener la información de tu suscripción.");
        }
    }

    private void manejarListarPlanes(HttpServletResponse response) throws IOException {
        try {
            List<TipoPlan> todos = tipoPlanService.obtenerTodosLosTiposDePlan();
            Map<Integer, BigDecimal> preciosVigentes = suscripcionService.obtenerPreciosVigentesPorPlan();

            List<TipoPlanApiDTO> resultado = new ArrayList<>();
            if (todos != null) {
                for (TipoPlan plan : todos) {
                    if (plan != null && plan.getFechaBaja() == null) {
                        BigDecimal precio = (preciosVigentes != null) ? preciosVigentes.get(plan.getCodigo()) : null;
                        resultado.add(TipoPlanApiDTO.fromEntity(plan, precio));
                    }
                }
            }
            resultado.sort(Comparator.comparing(
                p -> p.getPrecioVigente() != null ? p.getPrecioVigente() : BigDecimal.valueOf(Double.MAX_VALUE)
            ));

            JsonResponseUtil.enviarOk(response, resultado);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/suscripciones/planes", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudieron obtener los planes disponibles.");
        }
    }

    private void manejarCambiarPlan(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.CambiarPlanRequest body = JsonResponseUtil.leerBody(
                request, ApiRequests.CambiarPlanRequest.class
            );

            if (body.getCodigoPlan() == null || body.getCodigoPlan() <= 0) {
                throw new IllegalArgumentException("Debe seleccionar un plan válido.");
            }

            ResultadoCambioPlanDTO resultado = suscripcionService.contratarOCambiarPlanCliente(
                userId, body.getCodigoPlan()
            );

            Integer idPagoGenerado = null;
            String urlCheckout = null;
            boolean generaCobro =
                    (resultado.getTipoOperacion() == TipoOperacionPlan.ALTA_NUEVA
                        || resultado.getTipoOperacion() == TipoOperacionPlan.UPGRADE_INMEDIATO)
                    && resultado.getMontoCobrado() != null
                    && resultado.getMontoCobrado().compareTo(BigDecimal.ZERO) > 0;

            if (generaCobro) {
                List<PagoSuscripcion> pendientes = pagoSuscripcionService.obtenerPendientesPorUsuario(userId);
                PagoSuscripcion ultimoPendiente = pendientes.stream()
                        .max(Comparator.comparing(
                            p -> p.getId() != null ? p.getId() : 0
                        ))
                        .orElse(null);

                if (ultimoPendiente != null) {
                    idPagoGenerado = ultimoPendiente.getId();
                    try {
                        MercadoPagoService mpService = new MercadoPagoService();
                        urlCheckout = mpService.crearPreferenciaSuscripcion(ultimoPendiente);
                    } catch (Exception mpEx) {
                        AppLogger.error(
                            "No se pudo generar el enlace de Mercado Pago tras cambio de plan para comprobante #" + idPagoGenerado,
                            mpEx
                        );
                    }
                }
            }

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("resultado", resultado);
            data.put("idPagoSuscripcion", idPagoGenerado);
            data.put("urlCheckout", urlCheckout);

            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/suscripciones/cambiar-plan", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la contratación o cambio de plan.");
        }
    }

    private void manejarCancelarDowngrade(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            suscripcionService.cancelarDowngradeProgramado(userId);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("mensaje", "El cambio de plan programado fue cancelado. Mantendrás tu plan actual en el próximo ciclo.");
            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/suscripciones/cancelar-downgrade", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo cancelar el cambio de plan programado.");
        }
    }

    private void manejarPagarPendiente(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.PagarSuscripcionPendienteRequest body = JsonResponseUtil.leerBody(
                request, ApiRequests.PagarSuscripcionPendienteRequest.class
            );

            if (body.getIdPagoSuscripcion() == null || body.getIdPagoSuscripcion() <= 0) {
                throw new IllegalArgumentException("Debe indicar un idPagoSuscripcion válido.");
            }

            // Anti-IDOR + validación de estado PENDIENTE en PagoSuscripcionService
            PagoSuscripcion pagoPendiente = pagoSuscripcionService.obtenerPendienteDeUsuario(
                body.getIdPagoSuscripcion(), userId
            );

            MercadoPagoService mpService = new MercadoPagoService();
            String urlCheckout = mpService.crearPreferenciaSuscripcion(pagoPendiente);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("idPagoSuscripcion", pagoPendiente.getId());
            data.put("urlCheckout", urlCheckout);

            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/suscripciones/pagar-pendiente", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo generar el enlace de pago en Mercado Pago.");
        }
    }
}
