package estacionamiento.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.util.JwtUtil;
import estacionamiento.util.RateLimiter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class SecurityPerimeterTest {

    private static Clock relojControlado(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    // 1. RateLimiter: permite hasta el límite, bloquea excedente, libera al vencer ventana y limpia memoria
    @Test
    void rateLimiter_permiteHastaLimiteBloqueaExcedenteYLiberaAlVencerVentana() {
        AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-12-23T18:00:00Z"));
        RateLimiter limiter = new RateLimiter(relojControlado(ahora));

        for (int i = 1; i <= 5; i++) {
            RateLimiter.Resultado r = limiter.intentarConsumir("ip:1.2.3.4", 5, Duration.ofMinutes(1));
            assertTrue(r.isPermitido());
            assertEquals(5 - i, r.getRestantes());
            assertEquals(0L, r.getRetryAfterSegundos());
        }

        // 6to intento bloqueado con Retry-After positivo
        RateLimiter.Resultado bloqueado = limiter.intentarConsumir("ip:1.2.3.4", 5, Duration.ofMinutes(1));
        assertFalse(bloqueado.isPermitido());
        assertTrue(bloqueado.getRetryAfterSegundos() > 0 && bloqueado.getRetryAfterSegundos() <= 60);

        // Otra IP sigue permitida
        assertTrue(limiter.intentarConsumir("ip:9.9.9.9", 5, Duration.ofMinutes(1)).isPermitido());

        // Avanzamos 61 segundos -> ventana vencida, se libera y limpieza borra entradas vencidas
        ahora.set(ahora.get().plusSeconds(61));
        limiter.limpiarExpiradas();
        assertEquals(0, limiter.cantidadClavesActivas());

        RateLimiter.Resultado liberado = limiter.intentarConsumir("ip:1.2.3.4", 5, Duration.ofMinutes(1));
        assertTrue(liberado.isPermitido());
        assertEquals(4, liberado.getRestantes());
    }

    // 2. Security Headers: nosniff, DENY, Referrer-Policy, HSTS solo en HTTPS y Cache-Control: no-store en /api/v1/* privada
    @Test
    void seguridadFilter_inyectaHeadersSeguridadYNoStoreEnApiPrivada() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter(new RateLimiter(), Set.of("http://localhost:5173"));
        Usuario cliente = new Usuario();
        cliente.setNumero(50);
        cliente.setNombreUsuario("cli");
        cliente.setRol(RolesUsuario.CLIENTE);
        String token = JwtUtil.generarToken(cliente);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/app/api/v1/reservas");
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn("GET");
        when(req.isSecure()).thenReturn(true);
        when(req.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(req.getHeader("Origin")).thenReturn(null);
        when(req.getHeader("Authorization")).thenReturn("Bearer " + token);

        filtro.doFilter(req, res, chain);

        verify(res).setHeader("X-Content-Type-Options", "nosniff");
        verify(res).setHeader("X-Frame-Options", "DENY");
        verify(res).setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        verify(res).setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        verify(res).setHeader(eq("Cache-Control"), contains("no-store"));
        verify(chain).doFilter(req, res);

        // En recurso estático HTTP local -> sin HSTS ni Cache-Control: no-store
        HttpServletRequest reqStatic = mock(HttpServletRequest.class);
        HttpServletResponse resStatic = mock(HttpServletResponse.class);
        FilterChain chainStatic = mock(FilterChain.class);
        when(reqStatic.getRequestURI()).thenReturn("/app/css/app.css");
        when(reqStatic.getContextPath()).thenReturn("/app");
        when(reqStatic.isSecure()).thenReturn(false);
        when(reqStatic.getHeader("X-Forwarded-Proto")).thenReturn(null);

        filtro.doFilter(reqStatic, resStatic, chainStatic);
        verify(resStatic).setHeader("X-Content-Type-Options", "nosniff");
        verify(resStatic, never()).setHeader(eq("Strict-Transport-Security"), anyString());
        verify(resStatic, never()).setHeader(eq("Cache-Control"), anyString());
        verify(chainStatic).doFilter(reqStatic, resStatic);
    }

    // 3. CORS estricto: origen permitido refleja Origin exacto + Vary; origen no autorizado omite header y devuelve 403 en OPTIONS
    @Test
    void seguridadFilterYApiCorsFilter_corsEstrictoWhitelistY403EnOptionsNoAutorizado() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter(new RateLimiter(), Set.of("http://localhost:5173"));

        // 3a) Preflight OPTIONS desde origen permitido -> 204 + Access-Control-Allow-Origin exacto
        HttpServletRequest reqOk = mock(HttpServletRequest.class);
        HttpServletResponse resOk = mock(HttpServletResponse.class);
        FilterChain chainOk = mock(FilterChain.class);
        when(reqOk.getRequestURI()).thenReturn("/app/api/v1/cocheras");
        when(reqOk.getContextPath()).thenReturn("/app");
        when(reqOk.getMethod()).thenReturn("OPTIONS");
        when(reqOk.getHeader("Origin")).thenReturn("http://localhost:5173");

        filtro.doFilter(reqOk, resOk, chainOk);
        verify(resOk).setHeader("Access-Control-Allow-Origin", "http://localhost:5173");
        verify(resOk).setHeader("Vary", "Origin");
        verify(resOk).setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        verify(resOk).setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
        verify(resOk).setStatus(HttpServletResponse.SC_NO_CONTENT);
        verify(chainOk, never()).doFilter(reqOk, resOk);

        // 3b) Preflight OPTIONS desde origen NO permitido -> sin Access-Control-Allow-Origin y 403 Forbidden
        HttpServletRequest reqBad = mock(HttpServletRequest.class);
        HttpServletResponse resBad = mock(HttpServletResponse.class);
        FilterChain chainBad = mock(FilterChain.class);
        StringWriter swBad = new StringWriter();
        when(reqBad.getRequestURI()).thenReturn("/app/api/v1/cocheras");
        when(reqBad.getContextPath()).thenReturn("/app");
        when(reqBad.getMethod()).thenReturn("OPTIONS");
        when(reqBad.getHeader("Origin")).thenReturn("https://malicioso.evil");
        when(resBad.getWriter()).thenReturn(new PrintWriter(swBad));

        filtro.doFilter(reqBad, resBad, chainBad);
        verify(resBad, never()).setHeader(eq("Access-Control-Allow-Origin"), anyString());
        verify(resBad).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chainBad, never()).doFilter(reqBad, resBad);

        // 3c) ApiCorsFilter también responde 403 en OPTIONS no autorizado
        ApiCorsFilter corsFilter = new ApiCorsFilter(Set.of("http://localhost:5173"));
        HttpServletRequest reqCorsBad = mock(HttpServletRequest.class);
        HttpServletResponse resCorsBad = mock(HttpServletResponse.class);
        FilterChain chainCorsBad = mock(FilterChain.class);
        when(reqCorsBad.getMethod()).thenReturn("OPTIONS");
        when(reqCorsBad.getHeader("Origin")).thenReturn("https://malicioso.evil");
        when(resCorsBad.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        corsFilter.doFilter(reqCorsBad, resCorsBad, chainCorsBad);
        verify(resCorsBad, never()).setHeader(eq("Access-Control-Allow-Origin"), anyString());
        verify(resCorsBad).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chainCorsBad, never()).doFilter(reqCorsBad, resCorsBad);
    }

    // 4. Rate limit en POST /api/v1/auth/login: 10/min por primer IP de X-Forwarded-For, 11vo -> 429 JSON + Retry-After
    @Test
    void seguridadFilter_rateLimitLoginApi_10PorMinutoY429JsonConRetryAfter() throws Exception {
        AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-12-23T19:00:00Z"));
        SeguridadFilter filtro = new SeguridadFilter(new RateLimiter(relojControlado(ahora)), Set.of("http://localhost:5173"));
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 10; i++) {
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getRequestURI()).thenReturn("/app/api/v1/auth/login");
            when(req.getContextPath()).thenReturn("/app");
            when(req.getMethod()).thenReturn("POST");
            when(req.getHeader("X-Forwarded-For")).thenReturn("200.10.20.30, 10.0.0.1");

            filtro.doFilter(req, res, chain);
            verify(res, never()).setStatus(429);
        }
        verify(chain, times(10)).doFilter(any(), any());

        // 11vo intento dentro del minuto -> 429 JSON + Retry-After
        HttpServletRequest req11 = mock(HttpServletRequest.class);
        HttpServletResponse res11 = mock(HttpServletResponse.class);
        StringWriter body11 = new StringWriter();
        when(req11.getRequestURI()).thenReturn("/app/api/v1/auth/login");
        when(req11.getContextPath()).thenReturn("/app");
        when(req11.getMethod()).thenReturn("POST");
        when(req11.getHeader("X-Forwarded-For")).thenReturn("200.10.20.30, 10.0.0.9");
        when(res11.getWriter()).thenReturn(new PrintWriter(body11));

        filtro.doFilter(req11, res11, chain);

        verify(res11).setStatus(429);
        verify(res11).setHeader(eq("Retry-After"), anyString());
        assertTrue(body11.toString().contains("\"ok\":false"));
        assertTrue(body11.toString().contains("Demasiados intentos"));
        verify(chain, times(10)).doFilter(any(), any());
    }

    // 5. Rate limit 5/min en PUT /api/v1/auth/password y POST /api/v1/auth/registro, y exención en /api/webhook-mp
    @Test
    void seguridadFilter_rateLimit5PorMinutoEnRegistroYPasswordYExencionEnWebhookMp() throws Exception {
        Clock relojFijo = Clock.fixed(Instant.parse("2026-12-23T20:00:00Z"), ZoneOffset.UTC);
        SeguridadFilter filtro = new SeguridadFilter(new RateLimiter(relojFijo), Set.of("http://localhost:5173"));
        FilterChain chain = mock(FilterChain.class);

        // 5 intentos en POST /api/v1/auth/registro -> pasan; 6to -> 429
        for (int i = 0; i < 5; i++) {
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getRequestURI()).thenReturn("/app/api/v1/auth/registro");
            when(req.getContextPath()).thenReturn("/app");
            when(req.getMethod()).thenReturn("POST");
            when(req.getRemoteAddr()).thenReturn("181.50.60.70");

            filtro.doFilter(req, res, chain);
            verify(res, never()).setStatus(429);
        }
        HttpServletRequest req6 = mock(HttpServletRequest.class);
        HttpServletResponse res6 = mock(HttpServletResponse.class);
        when(req6.getRequestURI()).thenReturn("/app/api/v1/auth/registro");
        when(req6.getContextPath()).thenReturn("/app");
        when(req6.getMethod()).thenReturn("POST");
        when(req6.getRemoteAddr()).thenReturn("181.50.60.70");
        when(res6.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        filtro.doFilter(req6, res6, chain);
        verify(res6).setStatus(429);
        verify(res6).setHeader(eq("Retry-After"), anyString());

        // 5 intentos en PUT /api/v1/auth/password -> 6to devuelve 429
        Usuario cli = new Usuario();
        cli.setNumero(55);
        cli.setNombreUsuario("cli55");
        cli.setRol(RolesUsuario.CLIENTE);
        String token = JwtUtil.generarToken(cli);

        for (int i = 0; i < 5; i++) {
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getRequestURI()).thenReturn("/app/api/v1/auth/password");
            when(req.getContextPath()).thenReturn("/app");
            when(req.getMethod()).thenReturn("PUT");
            when(req.getRemoteAddr()).thenReturn("181.50.60.70");
            when(req.getHeader("Authorization")).thenReturn("Bearer " + token);

            filtro.doFilter(req, res, chain);
            verify(res, never()).setStatus(429);
        }
        HttpServletRequest reqPass6 = mock(HttpServletRequest.class);
        HttpServletResponse resPass6 = mock(HttpServletResponse.class);
        when(reqPass6.getRequestURI()).thenReturn("/app/api/v1/auth/password");
        when(reqPass6.getContextPath()).thenReturn("/app");
        when(reqPass6.getMethod()).thenReturn("PUT");
        when(reqPass6.getRemoteAddr()).thenReturn("181.50.60.70");
        when(resPass6.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        filtro.doFilter(reqPass6, resPass6, chain);
        verify(resPass6).setStatus(429);

        // /api/webhook-mp NO tiene rate limit perimetral (20 llamadas pasan sin 429)
        FilterChain chainWebhook = mock(FilterChain.class);
        for (int i = 0; i < 20; i++) {
            HttpServletRequest reqWh = mock(HttpServletRequest.class);
            HttpServletResponse resWh = mock(HttpServletResponse.class);
            when(reqWh.getRequestURI()).thenReturn("/app/api/webhook-mp");
            when(reqWh.getContextPath()).thenReturn("/app");
            filtro.doFilter(reqWh, resWh, chainWebhook);
            verify(resWh, never()).setStatus(429);
        }
        verify(chainWebhook, times(20)).doFilter(any(), any());
    }
}
