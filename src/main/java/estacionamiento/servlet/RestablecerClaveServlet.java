package estacionamiento.servlet;

import java.io.IOException;

import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/restablecer-clave")
public class RestablecerClaveServlet extends HttpServlet {
	
    private static final long serialVersionUID = 1L;
    private UsuarioService usuarioService;

    @Override
    public void init() throws ServletException {
        this.usuarioService = new UsuarioService(new UsuarioRepositoryMySQL());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String token = request.getParameter("token");

        try {
            boolean valido = usuarioService.esTokenRecuperacionValido(token);
            request.setAttribute("tokenValido", valido);
            request.setAttribute("token", token);
            if (!valido) {
                request.setAttribute("error", "El enlace de recuperación es inválido o ya expiró. Solicitá uno nuevo.");
            }
            request.getRequestDispatcher("/WEB-INF/views/restablecerClave.jsp").forward(request, response);
        } catch (Exception e) {
            AppLogger.error("Error al validar token de recuperación de contraseña", e);
            request.setAttribute("tokenValido", false);
            request.setAttribute("error", "No se pudo validar el enlace en este momento.");
            request.getRequestDispatcher("/WEB-INF/views/restablecerClave.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String token = request.getParameter("token");
        String nuevaContrasenia = request.getParameter("nuevaContrasenia");
        String confirmarContrasenia = request.getParameter("confirmarContrasenia");

        try {
            usuarioService.restablecerContrasenia(token, nuevaContrasenia, confirmarContrasenia);
            request.getSession().setAttribute("exito", "¡Contraseña actualizada con éxito! Ya podés iniciar sesión.");
            response.sendRedirect(request.getContextPath() + "/login");

        } catch (IllegalArgumentException e) {
            request.setAttribute("error", e.getMessage());
            request.setAttribute("token", token);
            request.setAttribute("tokenValido", usuarioService.esTokenRecuperacionValido(token));
            request.getRequestDispatcher("/WEB-INF/views/restablecerClave.jsp").forward(request, response);
        } catch (Exception e) {
            AppLogger.error("Error al restablecer contraseña", e);
            request.setAttribute("error", "Error interno al actualizar la contraseña.");
            request.setAttribute("token", token);
            request.setAttribute("tokenValido", usuarioService.esTokenRecuperacionValido(token));
            request.getRequestDispatcher("/WEB-INF/views/restablecerClave.jsp").forward(request, response);
        }
    }
}
