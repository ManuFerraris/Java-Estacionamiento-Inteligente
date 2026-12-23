package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Beneficio;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.dto.api.OficinaApiDTOs.BeneficioDTO;
import estacionamiento.dto.api.OficinaApiDTOs.TipoEstadiaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.TipoPlanOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.TipoVehiculoDTO;
import estacionamiento.repository.mysql.BeneficioRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.TipoVehiculoRepositoryMySQL;
import estacionamiento.service.BeneficioService;
import estacionamiento.service.TipoEstadiaService;
import estacionamiento.service.TipoPlanService;
import estacionamiento.service.TipoVehiculoService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet({
    "/api/v1/oficina/tipos-estadia/*",
    "/api/v1/oficina/tipos-vehiculo/*",
    "/api/v1/oficina/tipos-plan/*",
    "/api/v1/oficina/beneficios/*"
})
public class OficinaCatalogosApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private TipoEstadiaService tipoEstadiaService;
    private TipoVehiculoService tipoVehiculoService;
    private TipoPlanService tipoPlanService;
    private BeneficioService beneficioService;

    private static class DescripcionRequest {
        String descripcion;
    }

    private static class NombreRequest {
        String nombre;
    }

    private static class TipoPlanRequest {
        String nombre;
        String detalle;
        Integer porcentajeDescuento;
        Integer diasAnticipacionMax;
        Boolean reembolsoCancelacion24h;
        Boolean incluyeBoxMensual;
    }

    private static class BeneficioRequest {
        Integer codigoPlan;
        String descripcion;
    }

    @Override
    public void init() throws ServletException {
        TipoPlanRepositoryMySQL planRepo = new TipoPlanRepositoryMySQL();
        this.tipoEstadiaService = new TipoEstadiaService(
            new TipoEstadiaRepositoryMySQL(), new CocheraTipoEstadiaRepositoryMySQL()
        );
        this.tipoVehiculoService = new TipoVehiculoService(new TipoVehiculoRepositoryMySQL());
        this.tipoPlanService = new TipoPlanService(planRepo);
        this.beneficioService = new BeneficioService(new BeneficioRepositoryMySQL(), planRepo);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        try {
            if ("/api/v1/oficina/tipos-estadia".equals(recurso)) {
                List<TipoEstadiaDTO> lista = tipoEstadiaService.obtenerTodos().stream()
                    .map(TipoEstadiaDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
            } else if ("/api/v1/oficina/tipos-vehiculo".equals(recurso)) {
                List<TipoVehiculoDTO> lista = tipoVehiculoService.obtenerTodosLosTiposDeVehiculo().stream()
                    .map(TipoVehiculoDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
            } else if ("/api/v1/oficina/tipos-plan".equals(recurso)) {
                List<TipoPlanOficinaDTO> lista = tipoPlanService.obtenerTodosLosTiposDePlan().stream()
                    .map(TipoPlanOficinaDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
            } else if ("/api/v1/oficina/beneficios".equals(recurso)) {
                List<BeneficioDTO> lista = beneficioService.obtenerTodos().stream()
                    .map(BeneficioDTO::fromEntity).toList();
                JsonResponseUtil.enviarOk(response, lista);
            } else {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Recurso no encontrado.");
            }
        } catch (Exception e) {
            AppLogger.error("Error en GET " + recurso, e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo consultar el catálogo solicitado.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        String path = request.getPathInfo();
        try {
            if ("/api/v1/oficina/tipos-estadia".equals(recurso) && (path == null || "/".equals(path))) {
                DescripcionRequest body = JsonResponseUtil.leerBody(request, DescripcionRequest.class);
                TipoEstadia nuevo = new TipoEstadia();
                nuevo.setDescripcion(body.descripcion);
                tipoEstadiaService.registrarTipoEstadia(nuevo);
                JsonResponseUtil.enviarCreado(response, TipoEstadiaDTO.fromEntity(nuevo));
                return;
            }

            if ("/api/v1/oficina/tipos-vehiculo".equals(recurso) && (path == null || "/".equals(path))) {
                NombreRequest body = JsonResponseUtil.leerBody(request, NombreRequest.class);
                TipoVehiculo nuevo = new TipoVehiculo();
                nuevo.setNombre(body.nombre);
                tipoVehiculoService.registrarTipoVehiculo(nuevo);
                JsonResponseUtil.enviarCreado(response, TipoVehiculoDTO.fromEntity(nuevo));
                return;
            }

            if ("/api/v1/oficina/tipos-plan".equals(recurso)) {
                if (path == null || "/".equals(path)) {
                    TipoPlanRequest body = JsonResponseUtil.leerBody(request, TipoPlanRequest.class);
                    TipoPlan nuevo = mapearTipoPlan(body);
                    tipoPlanService.registrarTipoPlan(nuevo);
                    JsonResponseUtil.enviarCreado(response, TipoPlanOficinaDTO.fromEntity(nuevo));
                    return;
                }
                String[] partes = path.substring(1).split("/");
                if (partes.length == 2) {
                    int codigo = Integer.parseInt(partes[0]);
                    if ("baja".equals(partes[1])) {
                        tipoPlanService.darDeBaja(codigo);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Plan dado de baja correctamente."));
                        return;
                    }
                    if ("alta".equals(partes[1])) {
                        tipoPlanService.darDeAltaPostBaja(codigo);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Plan reactivado correctamente."));
                        return;
                    }
                }
            }

            if ("/api/v1/oficina/beneficios".equals(recurso)) {
                if (path == null || "/".equals(path)) {
                    BeneficioRequest body = JsonResponseUtil.leerBody(request, BeneficioRequest.class);
                    if (body.codigoPlan == null) {
                        throw new IllegalArgumentException("codigoPlan es obligatorio.");
                    }
                    Beneficio nuevo = new Beneficio();
                    nuevo.setDescripcion(body.descripcion);
                    beneficioService.registrarBeneficio(body.codigoPlan, nuevo);
                    JsonResponseUtil.enviarCreado(response, BeneficioDTO.fromEntity(nuevo));
                    return;
                }
                String[] partes = path.substring(1).split("/");
                if (partes.length == 3) {
                    int codigoPlan = Integer.parseInt(partes[0]);
                    int numero = Integer.parseInt(partes[1]);
                    if ("baja".equals(partes[2])) {
                        beneficioService.darDeBaja(codigoPlan, numero);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Beneficio dado de baja correctamente."));
                        return;
                    }
                    if ("alta".equals(partes[2])) {
                        beneficioService.darDeAltaPostBaja(codigoPlan, numero);
                        JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Beneficio reactivado correctamente."));
                        return;
                    }
                }
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST " + recurso, e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo completar la operación en el catálogo.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        String path = request.getPathInfo();
        try {
            if ("/api/v1/oficina/tipos-estadia".equals(recurso) && path != null && path.matches("^/\\d+$")) {
                int numero = Integer.parseInt(path.substring(1));
                DescripcionRequest body = JsonResponseUtil.leerBody(request, DescripcionRequest.class);
                TipoEstadia datos = new TipoEstadia();
                datos.setDescripcion(body.descripcion);
                tipoEstadiaService.actualizarTipoEstadia(numero, datos);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Tipo de estadía actualizado correctamente."));
                return;
            }

            if ("/api/v1/oficina/tipos-vehiculo".equals(recurso) && path != null && path.matches("^/\\d+$")) {
                int numero = Integer.parseInt(path.substring(1));
                NombreRequest body = JsonResponseUtil.leerBody(request, NombreRequest.class);
                TipoVehiculo datos = new TipoVehiculo();
                datos.setNombre(body.nombre);
                tipoVehiculoService.actualizarTipoVehiculo(numero, datos);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Tipo de vehículo actualizado correctamente."));
                return;
            }

            if ("/api/v1/oficina/tipos-plan".equals(recurso) && path != null && path.matches("^/\\d+$")) {
                int codigo = Integer.parseInt(path.substring(1));
                TipoPlanRequest body = JsonResponseUtil.leerBody(request, TipoPlanRequest.class);
                TipoPlan datos = mapearTipoPlan(body);
                tipoPlanService.actualizarTipoPlan(codigo, datos);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Tipo de plan actualizado correctamente."));
                return;
            }

            if ("/api/v1/oficina/beneficios".equals(recurso) && path != null && path.matches("^/\\d+/\\d+$")) {
                String[] partes = path.substring(1).split("/");
                int codigoPlan = Integer.parseInt(partes[0]);
                int numero = Integer.parseInt(partes[1]);
                BeneficioRequest body = JsonResponseUtil.leerBody(request, BeneficioRequest.class);
                Beneficio datos = new Beneficio();
                datos.setDescripcion(body.descripcion);
                beneficioService.actualizar(codigoPlan, numero, datos);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Beneficio actualizado correctamente."));
                return;
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT " + recurso, e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el registro del catálogo.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String recurso = request.getServletPath();
        String path = request.getPathInfo();
        try {
            if ("/api/v1/oficina/tipos-estadia".equals(recurso) && path != null && path.matches("^/\\d+$")) {
                int numero = Integer.parseInt(path.substring(1));
                tipoEstadiaService.eliminarTipoEstadia(numero);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Tipo de estadía eliminado correctamente."));
                return;
            }
            if ("/api/v1/oficina/tipos-vehiculo".equals(recurso) && path != null && path.matches("^/\\d+$")) {
                int numero = Integer.parseInt(path.substring(1));
                tipoVehiculoService.eliminarTipoVehiculo(numero);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Tipo de vehículo eliminado correctamente."));
                return;
            }
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en DELETE " + recurso, e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo eliminar el registro.");
        }
    }

    private TipoPlan mapearTipoPlan(TipoPlanRequest body) {
        TipoPlan plan = new TipoPlan();
        plan.setNombre(body.nombre);
        plan.setDetalle(body.detalle);
        plan.setPorcentajeDescuento(body.porcentajeDescuento != null ? body.porcentajeDescuento : 0);
        plan.setDiasAnticipacionMax(body.diasAnticipacionMax != null ? body.diasAnticipacionMax : 7);
        plan.setReembolsoCancelacion24h(Boolean.TRUE.equals(body.reembolsoCancelacion24h));
        plan.setIncluyeBoxMensual(Boolean.TRUE.equals(body.incluyeBoxMensual));
        return plan;
    }
}
