package estacionamiento.filter;

import java.io.IOException;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebFilter("/*")
public class SeguridadFilter implements Filter {

	@Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Inicialización del filtro si fuera necesaria
    }
	
	@Override
	public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
	        throws IOException, ServletException {

	    HttpServletRequest req = (HttpServletRequest) request;
	    HttpServletResponse res = (HttpServletResponse) response;

	    String uri = req.getRequestURI();
	    String contextPath = req.getContextPath();
	    String path = uri.substring(contextPath.length());

	    // Recursos estáticos sin validación
	    if (path.startsWith("/assets") || path.startsWith("/css") || path.startsWith("/js")
	            || path.endsWith(".css") || path.endsWith(".js") || path.endsWith(".png") || path.endsWith(".ico")) {
	        chain.doFilter(request, response);
	        return;
	    }

	    // Rutas públicas (Webhook MP, Auth y Recuperación de clave)
	    if (path.equals("/api/webhook-mp")
	            || path.equals("/login")
	            || path.equals("/registro")
	            || path.equals("/recuperar-clave")
	            || path.equals("/restablecer-clave")
	            || path.equals("/")
	            || path.isEmpty()
	            || path.equals("/logout")) {
	        chain.doFilter(request, response);
	        return;
	    }

	    boolean esRetornoPagoMP = path.equals("/api/pago-exito")
	            || path.equals("/api/pago-pendiente")
	            || path.equals("/api/pago-fallo");

	    // Validación de sesión para rutas privadas
	    HttpSession session = req.getSession(false);
	    Usuario usuarioLogueado = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

	    if (usuarioLogueado == null) {
	        if (path.startsWith("/api/") && !esRetornoPagoMP) {
	            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
	            res.setContentType("application/json");
	            res.setCharacterEncoding("UTF-8");
	            res.getWriter().write("{\"error\": \"Sesión expirada o no autorizada.\"}");
	        } else {
	            res.sendRedirect(contextPath + "/login");
	        }
	        return;
	    }

	    // Control de permisos por rol (política fail-closed: toda ruta no listada es denegada)
	    RolesUsuario rolUsuario = usuarioLogueado.getRol();

	    if (esRetornoPagoMP) {
	        if (rolUsuario == RolesUsuario.CLIENTE) {
	            chain.doFilter(request, response);
	        } else {
	            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Retorno de pago exclusivo para clientes.");
	        }
	        return;
	    }

	    boolean esRutaSoloAdmin = path.equals("/padron-morosidad-oficina")
	            || path.equals("/reporte-demanda-oficina")
	            || path.equals("/reporte-financiero-oficina");

	    if (esRutaSoloAdmin) {
	        if (rolUsuario == RolesUsuario.ADMIN) {
	            chain.doFilter(request, response);
	        } else {
	            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso exclusivo para administradores.");
	        }
	        return;
	    }

	    boolean esRutaOficina = path.equals("/dashboard-oficina")
	            || path.equals("/beneficios-oficina")
	            || path.equals("/cocheras-oficina")
	            || path.equals("/pagos-suscripciones-oficina")
	            || path.equals("/preciosHistoricos-oficina")
	            || path.equals("/preciosHistoricosTV-oficina")
	            || path.equals("/reportes-oficina")
	            || path.equals("/suscripciones-oficina")
	            || path.equals("/tipoPlanes-oficina")
	            || path.equals("/tiposVehiculo-oficina")
	            || path.equals("/usuarios")
	            || path.equals("/tipoEstadia")
	            || path.equals("/LugarServlet");

	    if (esRutaOficina) {
	        if (rolUsuario == RolesUsuario.ADMIN || rolUsuario == RolesUsuario.TRABAJADOR) {
	            chain.doFilter(request, response);
	        } else {
	            res.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes permisos administrativos para acceder a esta área municipal.");
	        }
	        return;
	    }

	    boolean esRutaEncargado = path.equals("/panel-encargado")
	            || path.equals("/cupos-cochera-encargado")
	            || path.equals("/terminal-barrera")
	            || path.equals("/api/control-barrera");

	    if (esRutaEncargado) {
	        if (rolUsuario == RolesUsuario.ENCARGADO || rolUsuario == RolesUsuario.ADMIN) {
	            chain.doFilter(request, response);
	        } else {
	            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Esta vista es exclusiva para los encargados operativos de cochera.");
	        }
	        return;
	    }

	    boolean esRutaCliente = path.equals("/inicio-user")
	            || path.equals("/mis-reservas-user")
	            || path.equals("/mis-suscripciones-user")
	            || path.equals("/mis-vehiculos-user")
	            || path.equals("/perfil-user");

	    if (esRutaCliente) {
	        if (rolUsuario == RolesUsuario.CLIENTE) {
	            chain.doFilter(request, response);
	        } else {
	            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Esta vista es exclusiva para la aplicación de clientes.");
	        }
	        return;
	    }

	    // Fail-closed: cualquier ruta no registrada explícitamente queda denegada
	    if (path.startsWith("/api/")) {
	        res.setStatus(HttpServletResponse.SC_FORBIDDEN);
	        res.setContentType("application/json");
	        res.setCharacterEncoding("UTF-8");
	        res.getWriter().write("{\"error\": \"Acceso denegado.\"}");
	    } else {
	        res.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso denegado.");
	    }
	}

}
