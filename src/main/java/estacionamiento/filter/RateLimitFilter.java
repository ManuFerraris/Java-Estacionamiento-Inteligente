package estacionamiento.filter;

import java.io.IOException;
import java.io.PrintWriter;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import estacionamiento.util.JsonResponseUtil;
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

/**
 * Filtro de Rate Limiting en memoria para endpoints sensibles de autenticación
 * y recuperación de contraseña (SEC-07):
 * - POST /login: máx. 5 intentos fallidos cada 15 minutos por IP y por IP+usuario.
 * - POST /recuperar-clave: máx. 3 solicitudes por hora por IP y por IP+correo.
 * - POST /restablecer-clave: máx. 5 intentos cada 15 minutos por IP.
 */
@WebFilter(urlPatterns = { "/login", "/recuperar-clave", "/restablecer-clave", "/api/v1/auth/login" })
public class RateLimitFilter implements Filter {

    public static final int HTTP_TOO_MANY_REQUESTS = 429;

    public static final int MAX_LOGIN_FALLIDOS = 5;
    public static final Duration VENTANA_LOGIN = Duration.ofMinutes(15);

    public static final int MAX_RECUPERAR_CLAVE = 3;
    public static final Duration VENTANA_RECUPERAR = Duration.ofHours(1);

    public static final int MAX_RESTABLECER_CLAVE = 5;
    public static final Duration VENTANA_RESTABLECER = Duration.ofMinutes(15);

    private static final int LIMPIEZA_CADA_N_PETICIONES = 100;

    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Long>> historialIntentos = new ConcurrentHashMap<>();
    private final AtomicInteger contadorPeticiones = new AtomicInteger(0);

    public RateLimitFilter() {
        this(Clock.systemUTC());
    }

    public RateLimitFilter(Clock clock) {
        this.clock = (clock != null) ? clock : Clock.systemUTC();
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Sin estado externo requerido
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        if (!"POST".equalsIgnoreCase(req.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        if (contadorPeticiones.incrementAndGet() % LIMPIEZA_CADA_N_PETICIONES == 0) {
            limpiarEntradasExpiradas();
        }

        String path = resolverPathRelativo(req);
        String ip = extraerIpCliente(req);

        if ("/login".equals(path)) {
            manejarRateLimitLogin(req, res, chain, ip);
            return;
        }

        if ("/api/v1/auth/login".equals(path)) {
            manejarRateLimitLoginApi(req, res, chain, ip);
            return;
        }

        if ("/recuperar-clave".equals(path)) {
            String mail = normalizarClave(req.getParameter("mail"));
            String claveIp = "rec:ip:" + ip;
            String claveMail = !mail.isEmpty() ? "rec:mail:" + ip + ":" + mail : null;

            long retrySec = Math.max(
                segundosBloqueoSiExcede(claveIp, MAX_RECUPERAR_CLAVE, VENTANA_RECUPERAR),
                claveMail != null ? segundosBloqueoSiExcede(claveMail, MAX_RECUPERAR_CLAVE, VENTANA_RECUPERAR) : 0L
            );
            if (retrySec > 0) {
                responderDemasiadosIntentos(res, req.getContextPath(), retrySec,
                    "Alcanzaste el límite de solicitudes de recuperación de contraseña. Intentá nuevamente más tarde.");
                return;
            }
            registrarIntento(claveIp, VENTANA_RECUPERAR);
            if (claveMail != null) {
                registrarIntento(claveMail, VENTANA_RECUPERAR);
            }
            chain.doFilter(request, response);
            return;
        }

        if ("/restablecer-clave".equals(path)) {
            String claveIp = "reset:ip:" + ip;
            long retrySec = segundosBloqueoSiExcede(claveIp, MAX_RESTABLECER_CLAVE, VENTANA_RESTABLECER);
            if (retrySec > 0) {
                responderDemasiadosIntentos(res, req.getContextPath(), retrySec,
                    "Demasiados intentos para restablecer la contraseña. Esperá unos minutos antes de reintentar.");
                return;
            }
            registrarIntento(claveIp, VENTANA_RESTABLECER);
            chain.doFilter(request, response);
            return;
        }

        chain.doFilter(request, response);
    }

    private void manejarRateLimitLogin(HttpServletRequest req, HttpServletResponse res, FilterChain chain, String ip)
            throws IOException, ServletException {
        String usuario = normalizarClave(req.getParameter("nombreUsuario"));
        String claveIp = "login:ip:" + ip;
        String claveUsuario = !usuario.isEmpty() ? "login:user:" + ip + ":" + usuario : null;

        long retrySec = Math.max(
            segundosBloqueoSiExcede(claveIp, MAX_LOGIN_FALLIDOS, VENTANA_LOGIN),
            claveUsuario != null ? segundosBloqueoSiExcede(claveUsuario, MAX_LOGIN_FALLIDOS, VENTANA_LOGIN) : 0L
        );

        if (retrySec > 0) {
            responderDemasiadosIntentos(res, req.getContextPath(), retrySec,
                "Demasiados intentos fallidos de inicio de sesión. Por seguridad, esperá antes de volver a intentarlo.");
            return;
        }

        chain.doFilter(req, res);

        HttpSession session = req.getSession(false);
        boolean autenticado = (session != null && session.getAttribute("usuarioLogueado") != null);

        if (autenticado) {
            if (claveUsuario != null) {
                historialIntentos.remove(claveUsuario);
            }
        } else {
            registrarIntento(claveIp, VENTANA_LOGIN);
            if (claveUsuario != null) {
                registrarIntento(claveUsuario, VENTANA_LOGIN);
            }
        }
    }

    private void manejarRateLimitLoginApi(HttpServletRequest req, HttpServletResponse res, FilterChain chain, String ip)
            throws IOException, ServletException {
        String claveIp = "login:api:ip:" + ip;
        long retrySec = segundosBloqueoSiExcede(claveIp, MAX_LOGIN_FALLIDOS, VENTANA_LOGIN);
        if (retrySec > 0) {
            res.setHeader("Retry-After", String.valueOf(retrySec));
            JsonResponseUtil.enviarError(res, HTTP_TOO_MANY_REQUESTS,
                "Demasiados intentos fallidos de inicio de sesión. Esperá unos minutos antes de reintentar.");
            return;
        }

        chain.doFilter(req, res);

        if (res.getStatus() >= 400) {
            registrarIntento(claveIp, VENTANA_LOGIN);
        } else if (res.getStatus() == HttpServletResponse.SC_OK) {
            historialIntentos.remove(claveIp);
        }
    }

    public long segundosBloqueoSiExcede(String clave, int maxIntentos, Duration ventana) {
        long ahoraMs = clock.millis();
        long ventanaMs = ventana.toMillis();
        Deque<Long> tiempos = historialIntentos.get(clave);
        if (tiempos == null) {
            return 0L;
        }
        synchronized (tiempos) {
            depurarCola(tiempos, ahoraMs, ventanaMs);
            if (tiempos.size() >= maxIntentos) {
                Long masAntiguo = tiempos.peekFirst();
                long restanteMs = (masAntiguo != null) ? (masAntiguo + ventanaMs) - ahoraMs : ventanaMs;
                return Math.max(1L, (restanteMs + 999L) / 1000L);
            }
        }
        return 0L;
    }

    public void registrarIntento(String clave, Duration ventana) {
        long ahoraMs = clock.millis();
        long ventanaMs = ventana.toMillis();
        Deque<Long> tiempos = historialIntentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (tiempos) {
            depurarCola(tiempos, ahoraMs, ventanaMs);
            tiempos.addLast(ahoraMs);
        }
    }

    private void depurarCola(Deque<Long> tiempos, long ahoraMs, long ventanaMs) {
        long limite = ahoraMs - ventanaMs;
        while (!tiempos.isEmpty() && tiempos.peekFirst() <= limite) {
            tiempos.pollFirst();
        }
    }

    public void limpiarEntradasExpiradas() {
        long ahoraMs = clock.millis();
        long maxVentanaMs = Math.max(VENTANA_RECUPERAR.toMillis(), VENTANA_LOGIN.toMillis());
        Iterator<Map.Entry<String, Deque<Long>>> it = historialIntentos.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Deque<Long>> entry = it.next();
            Deque<Long> deque = entry.getValue();
            synchronized (deque) {
                depurarCola(deque, ahoraMs, maxVentanaMs);
                if (deque.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    private String resolverPathRelativo(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String ctx = req.getContextPath();
        if (uri == null) return "";
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            return uri.substring(ctx.length());
        }
        return uri;
    }

    private String extraerIpCliente(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.trim().isEmpty()) {
            return xff.split(",")[0].trim();
        }
        String remote = req.getRemoteAddr();
        return (remote != null && !remote.trim().isEmpty()) ? remote.trim() : "unknown";
    }

    private String normalizarClave(String valor) {
        return (valor == null) ? "" : valor.trim().toLowerCase();
    }

    private void responderDemasiadosIntentos(HttpServletResponse res, String contextPath, long retrySec, String mensaje)
            throws IOException {
        res.setStatus(HTTP_TOO_MANY_REQUESTS);
        res.setHeader("Retry-After", String.valueOf(retrySec));
        res.setContentType("text/html; charset=UTF-8");
        PrintWriter out = res.getWriter();
        if (out != null) {
            long minutos = Math.max(1L, (retrySec + 59L) / 60L);
            String ctx = (contextPath != null) ? contextPath : "";
            out.write("<!DOCTYPE html><html lang='es'><head><meta charset='UTF-8'>"
                    + "<title>Demasiados intentos</title>"
                    + "<link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css' rel='stylesheet'>"
                    + "</head><body class='bg-light d-flex align-items-center justify-content-center' style='min-height:100vh;'>"
                    + "<div class='card shadow-sm border-0 rounded-4 p-4 text-center' style='max-width:460px;'>"
                    + "<h3 class='text-danger fw-bold mb-3'>Demasiados intentos (429)</h3>"
                    + "<p class='text-muted mb-3'>" + estacionamiento.util.HtmlEscapeUtil.escapeHtml(mensaje) + "</p>"
                    + "<p class='small text-secondary mb-4'>Intentá nuevamente en aproximadamente <strong>" + minutos + " minuto(s)</strong>.</p>"
                    + "<a href='" + ctx + "/login' class='btn btn-primary'>Volver al inicio de sesión</a>"
                    + "</div></body></html>");
            out.flush();
        }
    }

    @Override
    public void destroy() {
        historialIntentos.clear();
    }
}
