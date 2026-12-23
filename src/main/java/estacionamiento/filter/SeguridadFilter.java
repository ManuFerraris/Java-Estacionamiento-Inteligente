package estacionamiento.filter;

import java.io.IOException;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.util.CsrfTokenUtil;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;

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

    private static final String CSP_POLICY =
        "default-src 'self'; "
        + "script-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net https://cdnjs.cloudflare.com https://sdk.mercadopago.com; "
        + "style-src 'self' 'unsafe-inline' https://cdn.jsdelivr.net; "
        + "font-src 'self' https://cdn.jsdelivr.net data:; "
        + "img-src 'self' data: https:; "
        + "connect-src 'self' https://api.mercadopago.com https://cdn.jsdelivr.net https://apis.datos.gob.ar https://nominatim.openstreetmap.org; "
        + "frame-ancestors 'none'; "
        + "base-uri 'self'; "
        + "form-action 'self' https://www.mercadopago.com.ar https://sandbox.mercadopago.com.ar;";

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Inicialización del filtro si fuera necesaria
    }

    private void aplicarHeadersSeguridad(HttpServletRequest req, HttpServletResponse res, String path, boolean esAutenticado) {
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Permissions-Policy", "geolocation=(), microphone=(), camera=()");
        res.setHeader("Content-Security-Policy", CSP_POLICY);

        if ("/restablecer-clave".equals(path)) {
            res.setHeader("Referrer-Policy", "no-referrer");
        } else {
            res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        }

        if (esAutenticado || "/restablecer-clave".equals(path)) {
            res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            res.setHeader("Pragma", "no-cache");
        }

        String forwardedProto = req.getHeader("X-Forwarded-Proto");
        boolean esHttps = req.isSecure()
                || (forwardedProto != null && "https".equalsIgnoreCase(forwardedProto.split(",")[0].trim()));
        if (esHttps) {
            res.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
    }

    private boolean esMetodoMutacion(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method);
    }

    private void responderCsrfInvalido(HttpServletResponse res, String path) throws IOException {
        if (path.startsWith("/api/")) {
            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
            res.setContentType("application/json");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().write("{\"error\": \"Token CSRF inválido o ausente.\"}");
        } else {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Token CSRF inválido o sesión expirada. Recargá la página e intentá nuevamente.");
        }
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String uri = req.getRequestURI();
        String contextPath = req.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;

        // Recursos estáticos sin validación de sesión ni CSRF
        if (path.startsWith("/assets") || path.startsWith("/css") || path.startsWith("/js")
                || path.endsWith(".css") || path.endsWith(".js") || path.endsWith(".png") || path.endsWith(".ico")) {
            aplicarHeadersSeguridad(req, res, path, false);
            chain.doFilter(request, response);
            return;
        }

        // Excepción explícita para Webhook de Mercado Pago (autenticado vía HMAC-SHA256)
        if ("/api/webhook-mp".equals(path)) {
            aplicarHeadersSeguridad(req, res, path, false);
            chain.doFilter(request, response);
            return;
        }

        // API REST v1 stateless: sin cookie JSESSIONID ni token CSRF; autenticación vía JWT Bearer
        if (path.startsWith("/api/v1/")) {
            manejarApiV1Stateless(req, res, chain, path);
            return;
        }

        HttpSession sessionExistente = req.getSession(false);
        Usuario usuarioLogueado = (sessionExistente != null)
                ? (Usuario) sessionExistente.getAttribute("usuarioLogueado")
                : null;

        aplicarHeadersSeguridad(req, res, path, usuarioLogueado != null);

        // Validación CSRF en tiempo constante para toda petición que muta estado (POST/PUT/DELETE)
        if (esMetodoMutacion(req.getMethod())) {
            if (!CsrfTokenUtil.validarPeticion(req)) {
                responderCsrfInvalido(res, path);
                return;
            }
        }

        // Rutas públicas (Auth, Recuperación de clave y Logout POST)
        boolean esRutaPublica = path.equals("/login")
                || path.equals("/registro")
                || path.equals("/recuperar-clave")
                || path.equals("/restablecer-clave")
                || path.equals("/")
                || path.isEmpty()
                || path.equals("/logout");

        if (esRutaPublica) {
            // Garantizamos token CSRF disponible para formularios públicos en GET
            if ("GET".equalsIgnoreCase(req.getMethod()) && !"/logout".equals(path)) {
                HttpSession sesionPublica = req.getSession(true);
                req.setAttribute(CsrfTokenUtil.SESSION_ATTR, CsrfTokenUtil.obtenerOCrearToken(sesionPublica));
            }
            chain.doFilter(request, response);
            return;
        }

        boolean esRetornoPagoMP = path.equals("/api/pago-exito")
                || path.equals("/api/pago-pendiente")
                || path.equals("/api/pago-fallo");

        // Validación de sesión para rutas privadas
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

        // Aseguramos token CSRF en toda sesión autenticada
        req.setAttribute(CsrfTokenUtil.SESSION_ATTR, CsrfTokenUtil.obtenerOCrearToken(sessionExistente));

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

    private String normalizarPathApiV1(String path) {
        if (path == null) {
            return "";
        }
        int semicolon = path.indexOf(';');
        String limpio = (semicolon >= 0) ? path.substring(0, semicolon) : path;
        limpio = limpio.replaceAll("/{2,}", "/");
        while (limpio.length() > 1 && limpio.endsWith("/")) {
            limpio = limpio.substring(0, limpio.length() - 1);
        }
        return limpio;
    }

    private void manejarApiV1Stateless(HttpServletRequest req, HttpServletResponse res, FilterChain chain, String pathBruto)
            throws IOException, ServletException {
        String path = normalizarPathApiV1(pathBruto);
        aplicarHeadersSeguridad(req, res, path, true);

        String method = req.getMethod();
        // Preflight CORS delegado a ApiCorsFilter
        if ("OPTIONS".equalsIgnoreCase(method)) {
            chain.doFilter(req, res);
            return;
        }

        // Rutas públicas explícitas de la API REST v1
        boolean esPublicaApiV1 =
                ("POST".equalsIgnoreCase(method) && ("/api/v1/auth/login".equals(path) || "/api/v1/auth/registro".equals(path)))
                || ("GET".equalsIgnoreCase(method) && "/api/v1/cocheras".equals(path));

        if (esPublicaApiV1) {
            chain.doFilter(req, res);
            return;
        }

        // Rutas privadas: exigir Authorization: Bearer <jwt>
        String token = JwtUtil.extraerBearerToken(req);
        if (token == null) {
            JsonResponseUtil.enviarError(res, HttpServletResponse.SC_UNAUTHORIZED,
                "Autenticación requerida. Enviá el header Authorization: Bearer <token>.");
            return;
        }

        JwtUtil.JwtClaims claims;
        try {
            claims = JwtUtil.validarToken(token);
        } catch (SecurityException e) {
            JsonResponseUtil.enviarError(res, HttpServletResponse.SC_UNAUTHORIZED, e.getMessage());
            return;
        } catch (Exception e) {
            JsonResponseUtil.enviarError(res, HttpServletResponse.SC_UNAUTHORIZED, "Token de autenticación inválido.");
            return;
        }

        // Inyectamos identidad confiable desde el JWT (anti-IDOR)
        req.setAttribute(JwtUtil.ATTR_USER_ID, claims.getUserId());
        req.setAttribute(JwtUtil.ATTR_USERNAME, claims.getUsername());
        req.setAttribute(JwtUtil.ATTR_ROL, claims.getRol());

        // Whitelist fail-closed de rutas privadas v1 y control de rol
        if ("/api/v1/auth/me".equals(path) && "GET".equalsIgnoreCase(method)) {
            chain.doFilter(req, res);
            return;
        }

        if (esRutaClienteApiV1(path, method)) {
            if (claims.getRol() == RolesUsuario.CLIENTE) {
                chain.doFilter(req, res);
            } else {
                JsonResponseUtil.enviarError(res, HttpServletResponse.SC_FORBIDDEN,
                    "Este endpoint está reservado para cuentas con rol CLIENTE.");
            }
            return;
        }

        if (esRutaOficinaApiV1(path, method)) {
            if (claims.getRol() == RolesUsuario.ADMIN || claims.getRol() == RolesUsuario.TRABAJADOR) {
                chain.doFilter(req, res);
            } else {
                JsonResponseUtil.enviarError(res, HttpServletResponse.SC_FORBIDDEN,
                    "Este endpoint está reservado para personal de oficina (ADMIN o TRABAJADOR).");
            }
            return;
        }

        if (esRutaEncargadoApiV1(path, method)) {
            if (claims.getRol() == RolesUsuario.ADMIN || claims.getRol() == RolesUsuario.ENCARGADO) {
                chain.doFilter(req, res);
            } else {
                JsonResponseUtil.enviarError(res, HttpServletResponse.SC_FORBIDDEN,
                    "Este endpoint está reservado para encargados de cochera o administradores.");
            }
            return;
        }

        if (esRutaAdminApiV1(path, method)) {
            if (claims.getRol() == RolesUsuario.ADMIN) {
                chain.doFilter(req, res);
            } else {
                JsonResponseUtil.enviarError(res, HttpServletResponse.SC_FORBIDDEN,
                    "Este endpoint es exclusivo para cuentas con rol ADMIN.");
            }
            return;
        }

        JsonResponseUtil.enviarError(res, HttpServletResponse.SC_FORBIDDEN, "Acceso denegado.");
    }

    private boolean esRutaClienteApiV1(String path, String method) {
        return ("/api/v1/auth/perfil".equals(path) && "PUT".equalsIgnoreCase(method))
                || ("/api/v1/auth/password".equals(path) && "PUT".equalsIgnoreCase(method))
                || ("/api/v1/vehiculos".equals(path) && ("GET".equalsIgnoreCase(method) || "POST".equalsIgnoreCase(method)))
                || (path.startsWith("/api/v1/vehiculos/") && "DELETE".equalsIgnoreCase(method))
                || ("/api/v1/reservas".equals(path) && ("GET".equalsIgnoreCase(method) || "POST".equalsIgnoreCase(method)))
                || ("/api/v1/reservas/cancelar".equals(path) && "POST".equalsIgnoreCase(method))
                || ("/api/v1/reservas/pagar-pendiente".equals(path) && "POST".equalsIgnoreCase(method))
                || ("/api/v1/suscripciones/mi-plan".equals(path) && "GET".equalsIgnoreCase(method))
                || ("/api/v1/suscripciones/planes".equals(path) && "GET".equalsIgnoreCase(method))
                || ("/api/v1/suscripciones/cambiar-plan".equals(path) && "POST".equalsIgnoreCase(method))
                || ("/api/v1/suscripciones/cancelar-downgrade".equals(path) && "POST".equalsIgnoreCase(method))
                || ("/api/v1/suscripciones/pagar-pendiente".equals(path) && "POST".equalsIgnoreCase(method));
    }

    private boolean esRutaOficinaApiV1(String path, String method) {
        boolean isGet = "GET".equalsIgnoreCase(method);
        boolean isPost = "POST".equalsIgnoreCase(method);
        boolean isPut = "PUT".equalsIgnoreCase(method);
        boolean isDelete = "DELETE".equalsIgnoreCase(method);

        // Usuarios y asignaciones de encargado
        if ("/api/v1/oficina/usuarios".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/usuarios/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/oficina/usuarios/\\d+/(baja|alta)$") && isPost) return true;
        if (("/api/v1/oficina/usuarios/asignaciones".equals(path)
                || "/api/v1/oficina/usuarios/asignaciones/finalizar".equals(path)) && isPost) return true;

        // Cocheras
        if ("/api/v1/oficina/cocheras".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/cocheras/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/oficina/cocheras/\\d+/(baja|alta)$") && isPost) return true;

        // Lugares
        if ("/api/v1/oficina/lugares".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/lugares/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/oficina/lugares/\\d+/(baja|alta)$") && isPost) return true;

        // Catálogos: tipos-estadia, tipos-vehiculo, tipos-plan, beneficios
        if ("/api/v1/oficina/tipos-estadia".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/tipos-estadia/\\d+$") && (isPut || isDelete)) return true;

        if ("/api/v1/oficina/tipos-vehiculo".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/tipos-vehiculo/\\d+$") && (isPut || isDelete)) return true;

        if ("/api/v1/oficina/tipos-plan".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/tipos-plan/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/oficina/tipos-plan/\\d+/(baja|alta)$") && isPost) return true;

        if ("/api/v1/oficina/beneficios".equals(path) && (isGet || isPost)) return true;
        if (path.matches("^/api/v1/oficina/beneficios/\\d+/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/oficina/beneficios/\\d+/\\d+/(baja|alta)$") && isPost) return true;

        // Precios históricos (por plan y por tipo de vehículo)
        if ("/api/v1/oficina/precios-historicos".equals(path) && isGet) return true;
        if (("/api/v1/oficina/precios-historicos/planes".equals(path)
                || "/api/v1/oficina/precios-historicos/vehiculos".equals(path))
                && (isGet || isPost || isPut || isDelete)) return true;

        // Suscripciones y pagos de suscripciones
        if ("/api/v1/oficina/suscripciones".equals(path) && (isGet || isPost)) return true;
        if (("/api/v1/oficina/suscripciones/cancelar".equals(path)
                || "/api/v1/oficina/suscripciones/cancelar-downgrade".equals(path)) && isPost) return true;

        if ("/api/v1/oficina/pagos-suscripciones".equals(path) && isGet) return true;
        if (path.matches("^/api/v1/oficina/pagos-suscripciones/\\d+/(cobrar|anular)$") && isPost) return true;

        return false;
    }

    private boolean esRutaEncargadoApiV1(String path, String method) {
        boolean isGet = "GET".equalsIgnoreCase(method);
        boolean isPost = "POST".equalsIgnoreCase(method);
        boolean isPut = "PUT".equalsIgnoreCase(method);

        if ("/api/v1/encargado/panel".equals(path) && isGet) return true;
        if ("/api/v1/encargado/cupos".equals(path) && isPost) return true;
        if ("/api/v1/encargado/mensualistas".equals(path) && isPost) return true;
        if ("/api/v1/encargado/lugares".equals(path) && isPost) return true;
        if (path.matches("^/api/v1/encargado/lugares/\\d+$") && isPut) return true;
        if (path.matches("^/api/v1/encargado/lugares/\\d+/baja$") && isPost) return true;
        if (("/api/v1/encargado/reservas/ingreso".equals(path)
                || "/api/v1/encargado/reservas/salida".equals(path)
                || "/api/v1/encargado/reservas/cobrar-manual".equals(path)
                || "/api/v1/encargado/reservas/qr-mp".equals(path)
                || "/api/v1/encargado/reservas/liberar-mp".equals(path)) && isPost) return true;
        if (path.matches("^/api/v1/encargado/pagos/\\d+/estado$") && isGet) return true;
        if ("/api/v1/encargado/barrera".equals(path) && isPost) return true;
        if ("/api/v1/encargado/barrera/verificar-pago".equals(path) && isGet) return true;

        return false;
    }

    private boolean esRutaAdminApiV1(String path, String method) {
        if (!"GET".equalsIgnoreCase(method)) {
            return false;
        }
        return "/api/v1/admin/reportes".equals(path)
                || "/api/v1/admin/reportes/demanda".equals(path)
                || "/api/v1/admin/reportes/financiero".equals(path)
                || "/api/v1/admin/padron-morosidad".equals(path);
    }
}
