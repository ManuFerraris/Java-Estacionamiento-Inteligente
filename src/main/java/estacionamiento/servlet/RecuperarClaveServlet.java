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

@WebServlet("/recuperar-clave")
public class RecuperarClaveServlet extends HttpServlet {
	
    private static final long serialVersionUID = 1L;
    private UsuarioService usuarioService;

    @Override
    public void init() throws ServletException {
        this.usuarioService = new UsuarioService(new UsuarioRepositoryMySQL());
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/recuperarClave.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String mail = request.getParameter("mail");

        try {
            String urlBase = construirUrlBase(request);
            usuarioService.solicitarRecuperacionContrasenia(mail, urlBase);

            request.getSession().setAttribute("exito",
                "Si el correo ingresado corresponde a una cuenta activa, te enviamos un enlace válido por 15 minutos para restablecer tu contraseña.");
            response.sendRedirect(request.getContextPath() + "/recuperar-clave");

        } catch (IllegalArgumentException e) {
            request.setAttribute("error", e.getMessage());
            request.setAttribute("mailIngresado", mail);
            request.getRequestDispatcher("/WEB-INF/views/recuperarClave.jsp").forward(request, response);
        } catch (Exception e) {
            AppLogger.error("Error al procesar solicitud de recuperación de contraseña", e);
            request.setAttribute("error", "Ocurrió un error interno. Intentá nuevamente en unos minutos.");
            request.getRequestDispatcher("/WEB-INF/views/recuperarClave.jsp").forward(request, response);
        }
    }

    private String construirUrlBase(HttpServletRequest request) {
        String forwardedProto = request.getHeader("X-Forwarded-Proto");
        String scheme = (forwardedProto != null && !forwardedProto.isEmpty())
                ? forwardedProto.split(",")[0].trim()
                : request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();

        boolean puertoEstandar = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443)
                || (forwardedProto != null && !forwardedProto.isEmpty());

        String puertoStr = puertoEstandar ? "" : ":" + port;
        return scheme + "://" + host + puertoStr + request.getContextPath();
    }
}
