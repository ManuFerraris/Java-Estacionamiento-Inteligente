package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.dto.api.ApiRequests;
import estacionamiento.dto.api.VehiculoApiDTO;
import estacionamiento.repository.mysql.TipoVehiculoRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.service.UsuarioService;
import estacionamiento.service.VehiculoService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet(urlPatterns = { "/api/v1/vehiculos", "/api/v1/vehiculos/*" })
public class VehiculoApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private VehiculoService vehiculoService;
    private UsuarioService usuarioService;

    @Override
    public void init() throws ServletException {
        this.vehiculoService = new VehiculoService(
            new VehiculoRepositoryMySQL(),
            new TipoVehiculoRepositoryMySQL()
        );
        this.usuarioService = new UsuarioService(new UsuarioRepositoryMySQL());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            List<Vehiculo> vehiculos = vehiculoService.obtenerVehiculosPorUsuario(userId);
            List<VehiculoApiDTO> dtos = new ArrayList<>();
            if (vehiculos != null) {
                for (Vehiculo v : vehiculos) {
                    dtos.add(VehiculoApiDTO.fromEntity(v));
                }
            }

            if ("true".equalsIgnoreCase(request.getParameter("incluirTipos"))) {
                List<TipoVehiculo> tipos = vehiculoService.obtenerTiposVehiculoDisponibles();
                List<Map<String, Object>> tiposDto = new ArrayList<>();
                if (tipos != null) {
                    for (TipoVehiculo tv : tipos) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("numero", tv.getNumero());
                        item.put("nombre", tv.getNombre());
                        tiposDto.add(item);
                    }
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("vehiculos", dtos);
                data.put("tiposVehiculo", tiposDto);
                JsonResponseUtil.enviarOk(response, data);
                return;
            }

            JsonResponseUtil.enviarOk(response, dtos);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/vehiculos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener la lista de vehículos.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            ApiRequests.VehiculoRequest body = JsonResponseUtil.leerBody(request, ApiRequests.VehiculoRequest.class);

            Usuario cliente = usuarioService.buscarPorNumero(userId);
            vehiculoService.registrarVehiculoCliente(
                cliente,
                body.getPatente(),
                body.getDescripcion(),
                body.getIdTipoVehiculo()
            );

            String patenteNormalizada = VehiculoService.normalizarYValidarPatente(body.getPatente());
            Vehiculo creado = vehiculoService.buscarVehiculoPorPatente(patenteNormalizada);
            JsonResponseUtil.enviarCreado(response, VehiculoApiDTO.fromEntity(creado));
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/vehiculos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo registrar el vehículo.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            String pathInfo = request.getPathInfo();
            if (pathInfo == null || pathInfo.trim().length() <= 1) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Debe indicar la patente en la URL (/api/v1/vehiculos/{patente}).");
                return;
            }

            String patente = pathInfo.substring(1).trim();
            if (patente.contains("/")) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, "Formato de ruta inválido.");
                return;
            }

            Usuario cliente = usuarioService.buscarPorNumero(userId);
            vehiculoService.eliminarVehiculoCliente(cliente, patente);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("patente", patente.toUpperCase());
            data.put("eliminado", true);
            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en DELETE /api/v1/vehiculos", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo eliminar el vehículo. Verificá si posee reservas asociadas.");
        }
    }
}
