package estacionamiento.servlet.api;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.TipoPago;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.api.OficinaApiDTOs.PagoSuscripcionOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.SuscripcionOficinaDTO;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet({
    "/api/v1/oficina/suscripciones/*",
    "/api/v1/oficina/pagos-suscripciones/*"
})
public class OficinaSuscripcionesApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private SuscripcionService suscripcionService;
    private PagoSuscripcionService pagoSuscripcionService;

    private static class AltaSuscripcionRequest {
        Integer numeroUsuario;
        Integer codigoPlan;
        Integer codigoCochera;
        Integer codigoLugar;
    }

    private static class CancelarSuscripcionRequest {
        Integer numeroUsuario;
        Integer codigoPlan;
        LocalDateTime fechaDesde;
    }

    private static class CancelarDowngradeRequest {
        Integer numeroUsuario;
    }

    private static class CobrarPagoRequest {
        String tipoPago;
    }

    @Override
    public void init() throws ServletException {
        PagoSuscripcionRepositoryMySQL pagoRepo = new PagoSuscripcionRepositoryMySQL();
        this.pagoSuscripcionService = new PagoSuscripcionService(pagoRepo);
        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            new UsuarioRepositoryMySQL(),
            new TipoPlanRepositoryMySQL(),
            new PrecioHistoricoTPRepositoryMySQL(),
            pagoRepo
        );
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        try {
            if ("/api/v1/oficina/suscripciones".equals(recurso)) {
                List<SuscripcionOficinaDTO> lista = suscripcionService.obtenerTodas().stream()
                    .map(SuscripcionOficinaDTO::fromEntity)
                    .toList();
                JsonResponseUtil.enviarOk(response, lista);
                return;
            }
            if ("/api/v1/oficina/pagos-suscripciones".equals(recurso)) {
                List<PagoSuscripcionOficinaDTO> pagos = pagoSuscripcionService.obtenerTodos().stream()
                    .map(PagoSuscripcionOficinaDTO::fromEntity)
                    .toList();
                JsonResponseUtil.enviarOk(response, pagos);
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Recurso no encontrado.");
        } catch (Exception e) {
            AppLogger.error("Error en GET " + recurso, e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudieron consultar los datos solicitados.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        String path = request.getPathInfo();
        try {
            if ("/api/v1/oficina/suscripciones".equals(recurso)) {
                if (path == null || "/".equals(path)) {
                    AltaSuscripcionRequest body = JsonResponseUtil.leerBody(request, AltaSuscripcionRequest.class);
                    if (body.numeroUsuario == null || body.codigoPlan == null) {
                        throw new IllegalArgumentException("numeroUsuario y codigoPlan son obligatorios.");
                    }
                    RolesUsuario rolOperador = (RolesUsuario) request.getAttribute(JwtUtil.ATTR_ROL);
                    ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlanPorOperador(
                        body.numeroUsuario,
                        body.codigoPlan,
                        body.codigoCochera,
                        body.codigoLugar,
                        rolOperador
                    );
                    JsonResponseUtil.enviarCreado(response, resultado);
                    return;
                }
                if ("/cancelar".equals(path)) {
                    CancelarSuscripcionRequest body = JsonResponseUtil.leerBody(request, CancelarSuscripcionRequest.class);
                    if (body.numeroUsuario == null || body.codigoPlan == null || body.fechaDesde == null) {
                        throw new IllegalArgumentException("numeroUsuario, codigoPlan y fechaDesde son obligatorios.");
                    }
                    suscripcionService.cancelarSuscripcionManual(body.numeroUsuario, body.codigoPlan, body.fechaDesde);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Suscripción cancelada correctamente."));
                    return;
                }
                if ("/cancelar-downgrade".equals(path)) {
                    CancelarDowngradeRequest body = JsonResponseUtil.leerBody(request, CancelarDowngradeRequest.class);
                    if (body.numeroUsuario == null) {
                        throw new IllegalArgumentException("numeroUsuario es obligatorio.");
                    }
                    suscripcionService.cancelarDowngradeProgramado(body.numeroUsuario);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Cambio de plan programado cancelado."));
                    return;
                }
            }

            if ("/api/v1/oficina/pagos-suscripciones".equals(recurso) && path != null) {
                String[] partes = path.substring(1).split("/");
                if (partes.length == 2) {
                    int idPago = Integer.parseInt(partes[0]);
                    if ("cobrar".equals(partes[1])) {
                        CobrarPagoRequest body = JsonResponseUtil.leerBody(request, CobrarPagoRequest.class);
                        if (body.tipoPago == null || body.tipoPago.trim().isEmpty()) {
                            throw new IllegalArgumentException("El tipoPago es obligatorio.");
                        }
                        TipoPago tipoPago = TipoPago.valueOf(body.tipoPago.trim().toUpperCase());
                        pagoSuscripcionService.registrarCobro(idPago, tipoPago);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Pago registrado exitosamente."));
                        return;
                    }
                    if ("anular".equals(partes[1])) {
                        pagoSuscripcionService.anularComprobante(idPago);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Comprobante anulado correctamente."));
                        return;
                    }
                }
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (SecurityException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST " + recurso + (path != null ? path : ""), e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la operación de suscripciones/pagos.");
        }
    }
}
