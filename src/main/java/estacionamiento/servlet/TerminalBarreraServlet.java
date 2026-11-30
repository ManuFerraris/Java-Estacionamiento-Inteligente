package estacionamiento.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.util.AppLogger;

@WebServlet("/terminal-barrera")
public class TerminalBarreraServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Usuario usuarioSesion = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        if (usuarioSesion == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        // Solo admin y encargados pueden acceder
        RolesUsuario rol = usuarioSesion.getRol();
        if (rol != RolesUsuario.ADMIN && rol != RolesUsuario.ENCARGADO) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso denegado. Exclusivo para Encargados y Administradores.");
            return;
        }

        // 3. Evitamos que el navegador cachee el tótem al cerrar sesión
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try {
            request.getRequestDispatcher("/WEB-INF/views/controlBarrera.jsp").forward(request, response);
        } catch (Exception e) {
            AppLogger.error("Error al cargar la terminal de control de barrera", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al cargar la terminal de barrera.");
            }
        }
    }
}