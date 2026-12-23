package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.api.OficinaApiDTOs.AsignacionOficinaDTO;
import estacionamiento.dto.api.OficinaApiDTOs.UsuarioOficinaDTO;
import estacionamiento.repository.mysql.AsignacionCocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.AsignacionCocheraService;
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/oficina/usuarios/*")
public class OficinaUsuariosApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private UsuarioService usuarioService;
    private AsignacionCocheraService asignacionService;

    private static class UsuarioOficinaRequest {
        String nombre;
        String apellido;
        String numeroTelefono;
        String direccion;
        String mail;
        String mailRecuperacion;
        String nombreUsuario;
        String rol;
        String contrasenia;
        String confirmarContrasenia;
        Integer codigoCocheraInicial;
    }

    private static class AsignacionRequest {
        Integer numeroUsuario;
        Integer codigoCochera;
    }

    @Override
    public void init() throws ServletException {
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        this.usuarioService = new UsuarioService(usuarioRepo);
        this.asignacionService = new AsignacionCocheraService(
            new AsignacionCocheraRepositoryMySQL(), usuarioRepo, cocheraRepo
        );
    }

    private Usuario obtenerActor(HttpServletRequest req) {
        Integer actorId = (Integer) req.getAttribute(JwtUtil.ATTR_USER_ID);
        if (actorId == null) {
            throw new SecurityException("Autenticación requerida.");
        }
        return usuarioService.buscarPorNumero(actorId);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path != null && !"/".equals(path)) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
            return;
        }

        try {
            List<UsuarioOficinaDTO> usuarios = usuarioService.obtenerTodos().stream()
                .map(UsuarioOficinaDTO::fromEntity)
                .toList();
            List<AsignacionOficinaDTO> asignaciones = asignacionService.listarAsignacionesActivas().stream()
                .map(AsignacionOficinaDTO::fromEntity)
                .toList();

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("usuarios", usuarios);
            data.put("asignacionesActivas", asignaciones);
            JsonResponseUtil.enviarOk(response, data);
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/oficina/usuarios", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener el listado de usuarios.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            Usuario actor = obtenerActor(request);

            if (path == null || "/".equals(path)) {
                UsuarioOficinaRequest body = JsonResponseUtil.leerBody(request, UsuarioOficinaRequest.class);
                if (body.rol == null || body.rol.trim().isEmpty()) {
                    throw new IllegalArgumentException("El rol del usuario es obligatorio.");
                }
                if (body.contrasenia == null || body.contrasenia.trim().isEmpty()) {
                    throw new IllegalArgumentException("La contraseña es obligatoria.");
                }
                if (body.confirmarContrasenia != null && !body.contrasenia.equals(body.confirmarContrasenia)) {
                    throw new IllegalArgumentException("Las contraseñas no coinciden.");
                }

                Usuario nuevo = new Usuario();
                nuevo.setNombre(body.nombre);
                nuevo.setApellido(body.apellido);
                nuevo.setNumeroTelefono(body.numeroTelefono);
                nuevo.setDireccion(body.direccion);
                nuevo.setMail(body.mail);
                nuevo.setMailRecuperacion(body.mailRecuperacion);
                nuevo.setNombreUsuario(body.nombreUsuario);
                RolesUsuario rolElegido = RolesUsuario.valueOf(body.rol.trim().toUpperCase());
                nuevo.setRol(rolElegido);
                nuevo.setContrasenia(body.contrasenia);

                usuarioService.registrarUsuario(nuevo, actor);

                if (rolElegido == RolesUsuario.ENCARGADO && body.codigoCocheraInicial != null) {
                    asignacionService.asignarEncargadoACochera(nuevo.getNumero(), body.codigoCocheraInicial);
                }

                JsonResponseUtil.enviarCreado(response, UsuarioOficinaDTO.fromEntity(nuevo));
                return;
            }

            if ("/asignaciones".equals(path)) {
                AsignacionRequest body = JsonResponseUtil.leerBody(request, AsignacionRequest.class);
                if (body.numeroUsuario == null || body.codigoCochera == null) {
                    throw new IllegalArgumentException("Debés indicar numeroUsuario y codigoCochera.");
                }
                asignacionService.asignarEncargadoACochera(body.numeroUsuario, body.codigoCochera);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Cochera asignada al encargado correctamente."));
                return;
            }

            if ("/asignaciones/finalizar".equals(path)) {
                AsignacionRequest body = JsonResponseUtil.leerBody(request, AsignacionRequest.class);
                if (body.numeroUsuario == null || body.codigoCochera == null) {
                    throw new IllegalArgumentException("Debés indicar numeroUsuario y codigoCochera.");
                }
                asignacionService.finalizarAsignacion(body.numeroUsuario, body.codigoCochera);
                JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Asignación finalizada correctamente."));
                return;
            }

            String[] partes = path.substring(1).split("/");
            if (partes.length == 2) {
                int numero = Integer.parseInt(partes[0]);
                if ("baja".equals(partes[1])) {
                    usuarioService.darDeBaja(numero, actor);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Usuario dado de baja correctamente."));
                    return;
                }
                if ("alta".equals(partes[1])) {
                    usuarioService.darDeAltaPostBaja(numero, actor);
                    JsonResponseUtil.enviarOk(response, Map.of("mensaje", "Usuario reactivado correctamente."));
                    return;
                }
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (SecurityException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en POST /api/v1/oficina/usuarios" + (path != null ? path : ""), e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo procesar la operación de usuarios.");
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
            Usuario actor = obtenerActor(request);
            int numeroEditar = Integer.parseInt(path.substring(1));
            UsuarioOficinaRequest body = JsonResponseUtil.leerBody(request, UsuarioOficinaRequest.class);

            Usuario editado = new Usuario();
            editado.setNombre(body.nombre);
            editado.setApellido(body.apellido);
            editado.setNumeroTelefono(body.numeroTelefono);
            editado.setDireccion(body.direccion);
            editado.setMail(body.mail);
            editado.setMailRecuperacion(body.mailRecuperacion);
            editado.setNombreUsuario(body.nombreUsuario);
            if (body.rol != null && !body.rol.trim().isEmpty()) {
                editado.setRol(RolesUsuario.valueOf(body.rol.trim().toUpperCase()));
            }
            if (body.contrasenia != null && !body.contrasenia.trim().isEmpty()) {
                if (body.confirmarContrasenia != null && !body.contrasenia.equals(body.confirmarContrasenia)) {
                    throw new IllegalArgumentException("Las contraseñas no coinciden.");
                }
                editado.setContrasenia(body.contrasenia);
            }

            usuarioService.actualizar(numeroEditar, editado, actor);
            Usuario actualizado = usuarioService.buscarPorNumero(numeroEditar);
            JsonResponseUtil.enviarOk(response, UsuarioOficinaDTO.fromEntity(actualizado));
        } catch (SecurityException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en PUT /api/v1/oficina/usuarios", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo actualizar el usuario.");
        }
    }
}
