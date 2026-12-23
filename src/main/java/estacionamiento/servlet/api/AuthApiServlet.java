package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import estacionamiento.domain.Usuario;
import estacionamiento.dto.api.ApiRequests;
import estacionamiento.dto.api.UsuarioApiDTO;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/auth/*")
public class AuthApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private UsuarioService usuarioService;

    @Override
    public void init() throws ServletException {
        this.usuarioService = new UsuarioService(new UsuarioRepositoryMySQL());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = request.getPathInfo();
        if (!"/me".equals(pathInfo)) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
            return;
        }

        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            if (userId == null) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_UNAUTHORIZED, "Autenticación requerida.");
                return;
            }
            Usuario usuario = usuarioService.buscarPorNumero(userId);
            JsonResponseUtil.enviarOk(response, UsuarioApiDTO.fromEntity(usuario));
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/auth/me", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener el perfil del usuario.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = request.getPathInfo();

        if ("/login".equals(pathInfo)) {
            manejarLogin(request, response);
        } else if ("/registro".equals(pathInfo)) {
            manejarRegistro(request, response);
        } else {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = request.getPathInfo();

        if ("/perfil".equals(pathInfo)) {
            manejarActualizarPerfil(request, response);
        } else if ("/password".equals(pathInfo)) {
            manejarCambiarContrasenia(request, response);
        } else {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        }
    }

    private void manejarActualizarPerfil(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            if (userId == null) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_UNAUTHORIZED, "Autenticación requerida.");
                return;
            }
            ApiRequests.ActualizarPerfilRequest body =
                JsonResponseUtil.leerBody(request, ApiRequests.ActualizarPerfilRequest.class);

            Usuario actualizado = usuarioService.actualizarDatosPerfilPropio(
                userId,
                body.getNombre(),
                body.getApellido(),
                body.getNumeroTelefono(),
                body.getDireccion(),
                body.getMail(),
                body.getMailRecuperacion(),
                body.getContraseniaActual()
            );

            JsonResponseUtil.enviarOk(response, UsuarioApiDTO.fromEntity(actualizado));
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en PUT /api/v1/auth/perfil", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el perfil del usuario.");
        }
    }

    private void manejarCambiarContrasenia(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            if (userId == null) {
                JsonResponseUtil.enviarError(response, HttpServletResponse.SC_UNAUTHORIZED, "Autenticación requerida.");
                return;
            }
            ApiRequests.CambiarContraseniaRequest body =
                JsonResponseUtil.leerBody(request, ApiRequests.CambiarContraseniaRequest.class);

            usuarioService.cambiarContraseniaPropia(
                userId,
                body.getContraseniaActual(),
                body.getNuevaContrasenia(),
                body.getConfirmarContrasenia()
            );

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("mensaje", "Contraseña actualizada correctamente.");
            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en PUT /api/v1/auth/password", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar la contraseña.");
        }
    }

    private void manejarLogin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            ApiRequests.LoginRequest body = JsonResponseUtil.leerBody(request, ApiRequests.LoginRequest.class);
            Usuario usuario = usuarioService.autenticar(body.getNombreUsuario(), body.getContrasenia());
            String token = JwtUtil.generarToken(usuario);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("token", token);
            data.put("tokenType", "Bearer");
            data.put("expiresInSeconds", JwtUtil.getExpirationSeconds());
            data.put("usuario", UsuarioApiDTO.fromEntity(usuario));

            JsonResponseUtil.enviarOk(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_UNAUTHORIZED, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/auth/login", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo completar el inicio de sesión.");
        }
    }

    private void manejarRegistro(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            ApiRequests.RegistroRequest body = JsonResponseUtil.leerBody(request, ApiRequests.RegistroRequest.class);

            Usuario nuevo = new Usuario();
            nuevo.setNombre(body.getNombre());
            nuevo.setApellido(body.getApellido());
            nuevo.setNombreUsuario(body.getNombreUsuario());
            nuevo.setContrasenia(body.getContrasenia());
            nuevo.setMail(body.getMail());
            nuevo.setMailRecuperacion(body.getMailRecuperacion());
            nuevo.setDireccion(body.getDireccion());
            nuevo.setNumeroTelefono(body.getNumeroTelefono());

            // Regla de negocio: todo registro público es CLIENTE con política de contraseña >= 8 caracteres
            usuarioService.registrarCliente(nuevo);
            String token = JwtUtil.generarToken(nuevo);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("token", token);
            data.put("tokenType", "Bearer");
            data.put("expiresInSeconds", JwtUtil.getExpirationSeconds());
            data.put("usuario", UsuarioApiDTO.fromEntity(nuevo));

            JsonResponseUtil.enviarCreado(response, data);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en POST /api/v1/auth/registro", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo completar el registro.");
        }
    }
}
