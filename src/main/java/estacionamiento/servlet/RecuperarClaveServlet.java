package estacionamiento.servlet;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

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

    private String appBaseUrl;

    @Override
    public void init() throws ServletException {
        this.usuarioService = new UsuarioService(new UsuarioRepositoryMySQL());
        this.appBaseUrl = cargarUrlBaseConfigurada();
    }

    private String cargarUrlBaseConfigurada() {
        String envVal = System.getenv("APP_BASE_URL");
        if (envVal != null && !envVal.trim().isEmpty()) {
            return limpiarBarraFinal(envVal.trim());
        }
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                Properties props = new Properties();
                props.load(input);
                String propVal = props.getProperty("app.base.url");
                if (propVal != null && !propVal.trim().isEmpty()) {
                    return limpiarBarraFinal(propVal.trim());
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error leyendo app.base.url en config.properties para RecuperarClaveServlet", e);
        }
        return "http://localhost:8080/backend-estacionamiento";
    }

    private String limpiarBarraFinal(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/recuperarClave.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String mail = request.getParameter("mail");

        try {
            String urlBase = construirUrlBase();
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

    /**
     * Devuelve la URL base confiable definida en configuración del servidor (APP_BASE_URL / app.base.url),
     * evitando Host Header Injection / Password Reset Poisoning (SEC-06).
     */
    private String construirUrlBase() {
        return this.appBaseUrl;
    }
}
