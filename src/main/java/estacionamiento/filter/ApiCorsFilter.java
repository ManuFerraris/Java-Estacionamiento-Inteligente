package estacionamiento.filter;

import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;

import estacionamiento.util.AppLogger;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Filtro CORS controlado para los endpoints stateless de la API REST v1 ({@code /api/v1/*}).
 * Lee los orígenes autorizados desde {@code CORS_ALLOWED_ORIGINS} (env) con fallback a
 * {@code cors.allowed.origins} en {@code config.properties} y default local de desarrollo React.
 */
@WebFilter("/api/v1/*")
public class ApiCorsFilter implements Filter {

    private static final String DEFAULT_ALLOWED_ORIGINS = "http://localhost:5173";

    private final Set<String> origenesPermitidos;

    public ApiCorsFilter() {
        this(cargarOrigenesConfigurados());
    }

    public ApiCorsFilter(Set<String> origenesPermitidos) {
        Set<String> normalizados = new HashSet<>();
        if (origenesPermitidos != null) {
            for (String o : origenesPermitidos) {
                String norm = normalizarOrigen(o);
                if (!norm.isEmpty()) {
                    normalizados.add(norm);
                }
            }
        }
        this.origenesPermitidos = Collections.unmodifiableSet(normalizados);
    }

    public static Set<String> cargarOrigenesConfiguradosPublico() {
        return cargarOrigenesConfigurados();
    }

    private static Set<String> cargarOrigenesConfigurados() {
        String raw = System.getenv("CORS_ALLOWED_ORIGINS");
        if (raw == null || raw.trim().isEmpty()) {
            try (InputStream input = ApiCorsFilter.class.getClassLoader().getResourceAsStream("config.properties")) {
                if (input != null) {
                    Properties props = new Properties();
                    props.load(input);
                    raw = props.getProperty("cors.allowed.origins");
                }
            } catch (Exception e) {
                AppLogger.error("Error leyendo cors.allowed.origins desde config.properties", e);
            }
        }
        if (raw == null || raw.trim().isEmpty()) {
            raw = DEFAULT_ALLOWED_ORIGINS;
        }
        Set<String> set = new HashSet<>();
        for (String parte : raw.split(",")) {
            String norm = normalizarOrigen(parte);
            if (!norm.isEmpty()) {
                set.add(norm);
            }
        }
        return set;
    }

    private static String normalizarOrigen(String origen) {
        if (origen == null) {
            return "";
        }
        String limpio = origen.trim();
        while (limpio.endsWith("/")) {
            limpio = limpio.substring(0, limpio.length() - 1);
        }
        return limpio.toLowerCase();
    }

    public boolean esOrigenPermitido(String originHeader) {
        String norm = normalizarOrigen(originHeader);
        return !norm.isEmpty() && origenesPermitidos.contains(norm);
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Sin estado adicional
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        String origin = req.getHeader("Origin");
        boolean origenPresente = origin != null && !origin.trim().isEmpty();
        boolean origenPermitido = origenPresente && esOrigenPermitido(origin);

        if (origenPermitido) {
            res.setHeader("Access-Control-Allow-Origin", origin.trim());
            res.setHeader("Vary", "Origin");
            res.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
            res.setHeader("Access-Control-Max-Age", "3600");
        }

        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            if (origenPresente && !origenPermitido) {
                res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                res.setContentType("application/json");
                res.setCharacterEncoding("UTF-8");
                res.getWriter().write("{\"ok\":false,\"data\":null,\"error\":\"Origen CORS no autorizado.\"}");
                return;
            }
            res.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // Sin recursos que liberar
    }
}
