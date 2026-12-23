package estacionamiento.servlet.api;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.dto.api.OficinaApiDTOs.PrecioPlanDTO;
import estacionamiento.dto.api.OficinaApiDTOs.PrecioVehiculoDTO;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTVRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.TipoVehiculoRepositoryMySQL;
import estacionamiento.service.PrecioHistoricoTPService;
import estacionamiento.service.PrecioHistoricoTVService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/oficina/precios-historicos/*")
public class OficinaPreciosApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private PrecioHistoricoTPService precioPlanService;
    private PrecioHistoricoTVService precioVehiculoService;

    private static class PrecioPlanRequest {
        Integer codigoPlan;
        LocalDateTime fechaDesde;
        BigDecimal precio;
    }

    private static class PrecioVehiculoRequest {
        Integer numeroTipoVehiculo;
        LocalDateTime fechaDesde;
        BigDecimal precio;
    }

    @Override
    public void init() throws ServletException {
        this.precioPlanService = new PrecioHistoricoTPService(
            new PrecioHistoricoTPRepositoryMySQL(), new TipoPlanRepositoryMySQL()
        );
        this.precioVehiculoService = new PrecioHistoricoTVService(
            new PrecioHistoricoTVRepositoryMySQL(), new TipoVehiculoRepositoryMySQL()
        );
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path)) {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("planes", precioPlanService.obtenerTodos().stream().map(PrecioPlanDTO::fromEntity).toList());
                data.put("vehiculos", precioVehiculoService.obtenerTodosOrdenadosPorFechaDesc().stream()
                    .map(PrecioVehiculoDTO::fromEntity).toList());
                JsonResponseUtil.enviarOk(response, data);
                return;
            }
            if ("/planes".equals(path)) {
                List<PrecioPlanDTO> lista = precioPlanService.obtenerTodos().stream()
                    .map(PrecioPlanDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
                return;
            }
            if ("/vehiculos".equals(path)) {
                List<PrecioVehiculoDTO> lista = precioVehiculoService.obtenerTodosOrdenadosPorFechaDesc().stream()
                    .map(PrecioVehiculoDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/oficina/precios-historicos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudieron consultar los precios históricos.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/planes".equals(path)) {
                PrecioPlanRequest body = JsonResponseUtil.leerBody(request, PrecioPlanRequest.class);
                if (body.codigoPlan == null || body.precio == null) {
                    throw new IllegalArgumentException("codigoPlan y precio son obligatorios.");
                }
                precioPlanService.registrarPrecio(body.codigoPlan, body.precio);
                JsonResponseUtil.enviarCreado(response, Map.of("mensaje", "Nuevo precio histórico de plan registrado."));
                return;
            }
            if ("/vehiculos".equals(path)) {
                PrecioVehiculoRequest body = JsonResponseUtil.leerBody(request, PrecioVehiculoRequest.class);
                if (body.numeroTipoVehiculo == null || body.precio == null) {
                    throw new IllegalArgumentException("numeroTipoVehiculo y precio son obligatorios.");
                }
                precioVehiculoService.registrarNuevoPrecio(body.numeroTipoVehiculo, body.precio);
                JsonResponseUtil.enviarCreado(response, Map.of("mensaje", "Nuevo precio histórico de vehículo registrado."));
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST /api/v1/oficina/precios-historicos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo registrar el precio histórico.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/planes".equals(path)) {
                PrecioPlanRequest body = JsonResponseUtil.leerBody(request, PrecioPlanRequest.class);
                if (body.codigoPlan == null || body.fechaDesde == null || body.precio == null) {
                    throw new IllegalArgumentException("codigoPlan, fechaDesde y precio son obligatorios.");
                }
                precioPlanService.actualizar(body.codigoPlan, body.fechaDesde, body.precio);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Precio histórico de plan actualizado."));
                return;
            }
            if ("/vehiculos".equals(path)) {
                PrecioVehiculoRequest body = JsonResponseUtil.leerBody(request, PrecioVehiculoRequest.class);
                if (body.numeroTipoVehiculo == null || body.fechaDesde == null || body.precio == null) {
                    throw new IllegalArgumentException("numeroTipoVehiculo, fechaDesde y precio son obligatorios.");
                }
                precioVehiculoService.actualizarPrecio(body.numeroTipoVehiculo, body.fechaDesde, body.precio);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Precio histórico de vehículo actualizado."));
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT /api/v1/oficina/precios-historicos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el precio histórico.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/planes".equals(path)) {
                int codigoPlan = Integer.parseInt(request.getParameter("codigoPlan"));
                LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));
                precioPlanService.eliminar(codigoPlan, fechaDesde);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Precio histórico de plan eliminado."));
                return;
            }
            if ("/vehiculos".equals(path)) {
                int numeroTipo = Integer.parseInt(request.getParameter("numeroTipoVehiculo"));
                LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));
                precioVehiculoService.eliminarPrecioFisico(numeroTipo, fechaDesde);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Precio histórico de vehículo eliminado."));
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en DELETE /api/v1/oficina/precios-historicos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo eliminar el precio histórico.");
        }
    }
}
