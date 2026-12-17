package estacionamiento.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.api.ApiResponse;
import estacionamiento.filter.ApiCorsFilter;
import estacionamiento.filter.SeguridadFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
class JwtUtilTest {

    private static final String TEST_SECRET = "clave-secreta-jwt-testing-2026-minimo-32-bytes!";

    private Usuario crearUsuarioEjemplo() {
        Usuario u = new Usuario();
        u.setNumero(77);
        u.setNombreUsuario("mrodriguez");
        u.setNombre("Manuel");
        u.setApellido("Rodríguez");
        u.setRol(RolesUsuario.CLIENTE);
        return u;
    }

    // 1. Emisión y validación correcta extrae sub, userId y rol
    @Test
    void jwt_generarYValidar_extraeCorrectamenteSubUserIdYRol() {
        Usuario u = crearUsuarioEjemplo();
        Clock ahora = Clock.systemUTC();

        String token = JwtUtil.generarToken(u, ahora, TEST_SECRET, 30);
        assertNotNull(token);
        assertEquals(3, token.split("\\.").length);

        JwtUtil.JwtClaims claims = JwtUtil.validarToken(token, ahora, TEST_SECRET);
        assertEquals(77, claims.getUserId());
        assertEquals("mrodriguez", claims.getUsername());
        assertEquals(RolesUsuario.CLIENTE, claims.getRol());
        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiresAt());
        assertTrue(claims.getExpiresAt().isAfter(claims.getIssuedAt()));
    }

    // 2. Firma alterada -> rechaza token
    @Test
    void jwt_firmaAlterada_rechazaToken() {
        String token = JwtUtil.generarToken(crearUsuarioEjemplo(), Clock.systemUTC(), TEST_SECRET, 30);
        char ultimo = token.charAt(token.length() - 1);
        char alterado = (ultimo == 'a') ? 'b' : 'a';
        String tokenAdulterado = token.substring(0, token.length() - 1) + alterado;

        assertThrows(SecurityException.class, () ->
            JwtUtil.validarToken(tokenAdulterado, Clock.systemUTC(), TEST_SECRET)
        );
    }

    // 3. Token expirado -> rechaza token
    @Test
    void jwt_tokenExpirado_rechazaToken() {
        Clock pasado = Clock.fixed(Instant.now().minusSeconds(7200), ZoneOffset.UTC);
        String tokenVencido = JwtUtil.generarToken(crearUsuarioEjemplo(), pasado, TEST_SECRET, 30);

        SecurityException ex = assertThrows(SecurityException.class, () ->
            JwtUtil.validarToken(tokenVencido, Clock.systemUTC(), TEST_SECRET)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("expirado"));
    }

    // 4. Secreto distinto -> rechaza token
    @Test
    void jwt_secretoDistinto_rechazaToken() {
        String token = JwtUtil.generarToken(crearUsuarioEjemplo(), Clock.systemUTC(), TEST_SECRET, 30);

        assertThrows(SecurityException.class, () ->
            JwtUtil.validarToken(token, Clock.systemUTC(), "otro-secreto-completamente-diferente-2026!")
        );
    }

    // 5. Token malformado o vacío -> rechaza token
    @Test
    void jwt_tokenMalformadoOVacio_rechazaToken() {
        assertThrows(SecurityException.class, () -> JwtUtil.validarToken(null, Clock.systemUTC(), TEST_SECRET));
        assertThrows(SecurityException.class, () -> JwtUtil.validarToken("   ", Clock.systemUTC(), TEST_SECRET));
        assertThrows(SecurityException.class, () -> JwtUtil.validarToken("no.es.jwt", Clock.systemUTC(), TEST_SECRET));
    }

    // 6. SeguridadFilter: /api/v1/* privada sin Bearer -> 401 JSON sin redirigir a /login
    @Test
    void seguridadFilter_apiV1PrivadaSinBearer_responde401JsonSinRedirigirALogin() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        StringWriter bodyWriter = new StringWriter();

        when(req.getRequestURI()).thenReturn("/app/api/v1/reservas");
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn("GET");
        when(req.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(req.getHeader("Authorization")).thenReturn(null);
        when(res.getWriter()).thenReturn(new PrintWriter(bodyWriter));

        filtro.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(res, never()).sendRedirect(anyString());
        verify(chain, never()).doFilter(req, res);
        String json = bodyWriter.toString();
        assertTrue(json.contains("\"ok\":false"));
        assertTrue(json.contains("Authorization"));
    }

    // 7. SeguridadFilter: /api/v1/* privada con Bearer válido -> inyecta atributos y no exige CSRF ni HttpSession
    @Test
    void seguridadFilter_apiV1PrivadaConBearerValido_inyectaAtributosYNoExigeCsrfNiSesion() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        String token = JwtUtil.generarToken(crearUsuarioEjemplo());

        when(req.getRequestURI()).thenReturn("/app/api/v1/reservas");
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn("POST");
        when(req.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(req.getHeader("Authorization")).thenReturn("Bearer " + token);

        filtro.doFilter(req, res, chain);

        verify(req).setAttribute(JwtUtil.ATTR_USER_ID, 77);
        verify(req).setAttribute(JwtUtil.ATTR_USERNAME, "mrodriguez");
        verify(req).setAttribute(JwtUtil.ATTR_ROL, RolesUsuario.CLIENTE);
        verify(req, never()).getSession(false);
        verify(req, never()).getSession(true);
        verify(chain).doFilter(req, res);
    }

    // 8. SeguridadFilter: POST /api/v1/auth/login público permite paso sin CSRF ni Bearer
    @Test
    void seguridadFilter_apiV1LoginPublicoPost_permitePasoSinCsrfNiBearer() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/app/api/v1/auth/login");
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn("POST");

        filtro.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
        verify(res, never()).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(res, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    // 9. ApiCorsFilter: origen permitido y preflight OPTIONS devuelve headers CORS y 204 sin continuar cadena
    @Test
    void apiCorsFilter_origenPermitidoYPreflightOptions_devuelveHeadersY204() throws Exception {
        ApiCorsFilter corsFilter = new ApiCorsFilter(Set.of("http://localhost:5173"));
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getHeader("Origin")).thenReturn("http://localhost:5173");
        when(req.getMethod()).thenReturn("OPTIONS");

        corsFilter.doFilter(req, res, chain);

        verify(res).setHeader("Access-Control-Allow-Origin", "http://localhost:5173");
        verify(res).setHeader("Vary", "Origin");
        verify(res).setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
        verify(res).setStatus(HttpServletResponse.SC_NO_CONTENT);
        verify(chain, never()).doFilter(req, res);
        assertFalse(corsFilter.esOrigenPermitido("https://sitio-malicioso.evil"));
    }

    // 10. JsonResponseUtil: serializa LocalDateTime, LocalDate, BigDecimal y envoltorio {ok, data, error}
    @Test
    void jsonResponseUtil_serializaLocalDateTimeYEnvoltorioOkErrorCorrectamente() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("fechaHora", LocalDateTime.of(2026, 12, 25, 14, 30, 0));
        payload.put("fecha", LocalDate.of(2026, 12, 25));
        payload.put("monto", new BigDecimal("1500.50"));

        String jsonOk = JsonResponseUtil.toJson(ApiResponse.ok(payload));
        assertTrue(jsonOk.contains("\"ok\":true"));
        assertTrue(jsonOk.contains("\"error\":null"));
        assertTrue(jsonOk.contains("2026-12-25T14:30:00"));
        assertTrue(jsonOk.contains("2026-12-25"));
        assertTrue(jsonOk.contains("1500.50"));

        String jsonErr = JsonResponseUtil.toJson(ApiResponse.error("Credenciales inválidas"));
        assertTrue(jsonErr.contains("\"ok\":false"));
        assertTrue(jsonErr.contains("\"data\":null"));
        assertTrue(jsonErr.contains("Credenciales inválidas"));
    }
}
