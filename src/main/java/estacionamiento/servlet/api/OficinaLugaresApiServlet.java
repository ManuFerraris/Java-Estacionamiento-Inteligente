package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.Lugar;
import estacionamiento.dto.api.OficinaApiDTOs.LugarOficinaDTO;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.service.CocheraService;
import estacionamiento.service.LugarService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/oficina/lugares/*")
public class OficinaLugaresApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private LugarService lugarService;
    private CocheraService cocheraService;

    private static class LugarRequest {
        Integer numeroPiso;
        String descripcion;
        Integer codigoCochera;
    }

    @Override
    public void init() throws ServletException {
        this.lugarService = new LugarService(new LugarRepositoryMySQL());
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
            String cocheraParam = request.getParameter("codigoCochera");
            String pisoParam = request.getParameter("numeroPiso");

            Integer filtroCochera = (cocheraParam != null && !cocheraParam.trim().isEmpty())
                ? Integer.parseInt(cocheraParam.trim())
                : null;
            Integer filtroPiso = (pisoParam != null && !pisoParam.trim().isEmpty())
                ? Integer.parseInt(pisoParam.trim())
                : null;

            List<Lugar> base = (filtroCochera != null)
                ? lugarService.obtenerLugaresPorCochera(filtroCochera)
                : lugarService.obtenerTodosLosLugares();

            List<LugarOficinaDTO> resultado = base.stream()
                .filter(l -> filtroPiso == null || l.getNumeroPiso() == filtroPiso)
                .map(LugarOficinaDTO::fromEntity)
                .toList();

            JsonResponseUtil.enviarOk(response, resultado);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/oficina/lugares", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener el listado de lugares.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path)) {
                LugarRequest body = JsonResponseUtil.leerBody(request, LugarRequest.class);
                if (body.codigoCochera == null || body.numeroPiso == null) {
                    throw new IllegalArgumentException("codigoCochera y numeroPiso son obligatorios.");
                }
                Cochera cochera = cocheraService.buscarPorCodigo(body.codigoCochera);
                Lugar nuevo = new Lugar(null, body.descripcion, body.numeroPiso, cochera);
                lugarService.registrarLugar(nuevo);
                JsonResponseUtil.enviarCreado(response, LugarOficinaDTO.fromEntity(nuevo));
                return;
            }

            String[] partes = path.substring(1).split("/");
            if (partes.length == 2) {
                int codigo = Integer.parseInt(partes[0]);
                if ("baja".equals(partes[1])) {
                    lugarService.darDeBajaLugar(codigo);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Lugar desactivado correctamente."));
                    return;
                }
                if ("alta".equals(partes[1])) {
                    lugarService.reactivarLugar(codigo);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Lugar reactivado correctamente."));
                    return;
                }
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST /api/v1/oficina/lugares", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la operación de lugar.");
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
            LugarRequest body = JsonResponseUtil.leerBody(request, LugarRequest.class);
            if (body.codigoCochera == null || body.numeroPiso == null) {
                throw new IllegalArgumentException("codigoCochera y numeroPiso son obligatorios.");
            }
            Cochera cochera = cocheraService.buscarPorCodigo(body.codigoCochera);
            Lugar actualizado = new Lugar(codigo, body.descripcion, body.numeroPiso, cochera);
            lugarService.actualizarLugar(codigo, actualizado);

            Lugar guardado = lugarService.buscarLugarPorCodigo(codigo);
            JsonResponseUtil.enviarOk(response, LugarOficinaDTO.fromEntity(guardado));
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT /api/v1/oficina/lugares", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el lugar.");
        }
    }
}
