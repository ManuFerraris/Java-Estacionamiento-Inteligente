package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.dto.api.OficinaApiDTOs.CocheraOficinaDTO;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.service.CocheraService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/oficina/cocheras/*")
public class OficinaCocherasApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private CocheraService cocheraService;

    private static class CocheraRequest {
        String nombre;
        String descripcion;
        String direccion;
        Double latitud;
        Double longitud;
    }

    @Override
    public void init() throws ServletException {
        this.cocheraService = new CocheraService(new CocheraRepositoryMySQL());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path != null && !"/".equals(path)) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
            return;
        }
        try {
            List<CocheraOficinaDTO> lista = cocheraService.obtenerTodas().stream()
                .map(CocheraOficinaDTO::fromEntity)
                .toList();
            JsonResponseUtil.enviarOk(response, lista);
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/oficina/cocheras", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener el listado de cocheras.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path)) {
                CocheraRequest body = JsonResponseUtil.leerBody(request, CocheraRequest.class);
                Cochera nueva = new Cochera();
                nueva.setNombre(body.nombre);
                nueva.setDescripcion(body.descripcion);
                nueva.setDireccion(body.direccion);
                nueva.setLatitud(body.latitud);
                nueva.setLongitud(body.longitud);

                cocheraService.guardar(nueva);
                JsonResponseUtil.enviarCreado(response, CocheraOficinaDTO.fromEntity(nueva));
                return;
            }

            String[] partes = path.substring(1).split("/");
            if (partes.length == 2) {
                int codigo = Integer.parseInt(partes[0]);
                if ("baja".equals(partes[1])) {
                    cocheraService.darDeBaja(codigo);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Cochera dada de baja correctamente."));
                    return;
                }
                if ("alta".equals(partes[1])) {
                    cocheraService.darDeAltaPostBaja(codigo);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Cochera reactivada correctamente."));
                    return;
                }
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST /api/v1/oficina/cocheras", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la operación sobre cocheras.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || !path.matches("^/\\d+$")) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
                return;
            }
            int codigo = Integer.parseInt(path.substring(1));
            CocheraRequest body = JsonResponseUtil.leerBody(request, CocheraRequest.class);

            Cochera editada = new Cochera();
            editada.setNombre(body.nombre);
            editada.setDescripcion(body.descripcion);
            editada.setDireccion(body.direccion);
            editada.setLatitud(body.latitud);
            editada.setLongitud(body.longitud);

            cocheraService.actualizar(codigo, editada);
            Cochera actualizada = cocheraService.buscarPorCodigo(codigo);
            JsonResponseUtil.enviarOk(response, CocheraOficinaDTO.fromEntity(actualizada));
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT /api/v1/oficina/cocheras", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar la cochera.");
        }
    }
}
