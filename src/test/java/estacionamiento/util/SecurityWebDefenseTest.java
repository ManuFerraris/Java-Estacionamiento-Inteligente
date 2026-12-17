package estacionamiento.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.filter.SeguridadFilter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@ExtendWith(MockitoExtension.class)
class SecurityWebDefenseTest {

    private SeguridadFilter filtro;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private HttpSession session;

    @Mock
    private FilterChain chain;

    @BeforeEach
    void setUp() {
        filtro = new SeguridadFilter();
    }

    // 1. HtmlEscapeUtil: escapa etiquetas script, comillas y ampersand
    @Test
    void htmlEscape_escapaEtiquetasScriptComillasYAmpersand() {
        String payload = "<script>alert('xss' & \"test\")</script>";
        String escapado = HtmlEscapeUtil.escapeHtml(payload);

        assertEquals(
            "&lt;script&gt;alert(&#x27;xss&#x27; &amp; &quot;test&quot;)&lt;&#x2F;script&gt;",
            escapado
        );
        assertFalse(escapado.contains("<"));
        assertFalse(escapado.contains(">"));
        assertFalse(escapado.contains("\""));
        assertFalse(escapado.contains("'"));
    }

    // 2. HtmlEscapeUtil: maneja null, vacío y texto normal con tildes
    @Test
    void htmlEscape_manejaNullVacioYTextoNormalConTildes() {
        assertEquals("", HtmlEscapeUtil.escapeHtml(null));
        assertEquals("", HtmlEscapeUtil.escapeHtml(""));
        assertEquals("Cochera San Martín 1234 - Ñandú", HtmlEscapeUtil.escapeHtml("Cochera San Martín 1234 - Ñandú"));
        assertEquals("42", HtmlEscapeUtil.escapeHtml(42));
    }

    // 3. CsrfTokenUtil: generarToken produce valores únicos Base64 URL-safe
    @Test
    void csrfToken_generarToken_produceValoresUnicosBase64Url() {
        String token1 = CsrfTokenUtil.generarToken();
        String token2 = CsrfTokenUtil.generarToken();

        assertNotNull(token1);
        assertNotNull(token2);
        assertEquals(43, token1.length()); // 32 bytes Base64URL sin padding = 43 caracteres
        assertTrue(token1.matches("^[A-Za-z0-9_-]{43}$"));
        assertNotEquals(token1, token2);
    }

    // 4. CsrfTokenUtil: obtenerOCrearToken crea en primera llamada y reutiliza en sesión
    @Test
    void csrfToken_obtenerOCrearToken_creaYReutilizaEnSesion() {
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(null);
        String creado = CsrfTokenUtil.obtenerOCrearToken(session);

        assertNotNull(creado);
        assertFalse(creado.isEmpty());
        verify(session).setAttribute(CsrfTokenUtil.SESSION_ATTR, creado);

        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(creado);
        String reutilizado = CsrfTokenUtil.obtenerOCrearToken(session);

        assertEquals(creado, reutilizado);
    }

    // 5. CsrfTokenUtil: validarPeticion acepta parámetro _csrf válido
    @Test
    void csrfToken_validarPeticion_aceptaParametroCsrfValido() {
        String token = CsrfTokenUtil.generarToken();
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(token);
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn(token);

        assertTrue(CsrfTokenUtil.validarPeticion(request));
    }

    // 6. CsrfTokenUtil: validarPeticion acepta header X-CSRF-Token válido
    @Test
    void csrfToken_validarPeticion_aceptaHeaderXCsrfTokenValido() {
        String token = CsrfTokenUtil.generarToken();
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(token);
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn(null);
        when(request.getHeader(CsrfTokenUtil.HEADER_NAME)).thenReturn(token);

        assertTrue(CsrfTokenUtil.validarPeticion(request));
    }

    // 7. CsrfTokenUtil: validarPeticion rechaza ausente, vacío, alterado o sin sesión
    @Test
    void csrfToken_validarPeticion_rechazaAusenteVacioAlteradoOSinSesion() {
        // Sin sesión
        HttpServletRequest reqSinSesion = mock(HttpServletRequest.class);
        when(reqSinSesion.getSession(false)).thenReturn(null);
        assertFalse(CsrfTokenUtil.validarPeticion(reqSinSesion));

        // Token ausente / vacío
        String token = CsrfTokenUtil.generarToken();
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(token);
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn("   ");
        when(request.getHeader(CsrfTokenUtil.HEADER_NAME)).thenReturn(null);
        assertFalse(CsrfTokenUtil.validarPeticion(request));

        // Token alterado
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn(token + "X");
        assertFalse(CsrfTokenUtil.validarPeticion(request));
    }

    // 8. SeguridadFilter: POST autenticado sin token CSRF responde 403 y bloquea cadena
    @Test
    void seguridadFilter_postAutenticadoSinCsrf_responde403() throws Exception {
        Usuario cliente = new Usuario();
        cliente.setNumero(10);
        cliente.setRol(RolesUsuario.CLIENTE);

        when(request.getRequestURI()).thenReturn("/app/mis-reservas-user");
        when(request.getContextPath()).thenReturn("/app");
        when(request.getMethod()).thenReturn("POST");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("usuarioLogueado")).thenReturn(cliente);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn("token-valido-123");
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn(null);
        when(request.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(request.getHeader(CsrfTokenUtil.HEADER_NAME)).thenReturn(null);

        filtro.doFilter(request, response, chain);

        verify(response).sendError(eq(HttpServletResponse.SC_FORBIDDEN), anyString());
        verify(chain, never()).doFilter(request, response);
    }

    // 9. SeguridadFilter: POST autenticado con token CSRF válido permite paso
    @Test
    void seguridadFilter_postAutenticadoConCsrfValido_permitePaso() throws Exception {
        Usuario cliente = new Usuario();
        cliente.setNumero(10);
        cliente.setRol(RolesUsuario.CLIENTE);
        String token = CsrfTokenUtil.generarToken();

        when(request.getRequestURI()).thenReturn("/app/mis-reservas-user");
        when(request.getContextPath()).thenReturn("/app");
        when(request.getMethod()).thenReturn("POST");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("usuarioLogueado")).thenReturn(cliente);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn(token);
        when(request.getParameter(CsrfTokenUtil.PARAM_NAME)).thenReturn(token);

        filtro.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(eq(HttpServletResponse.SC_FORBIDDEN), anyString());
    }

    // 10. SeguridadFilter: POST a /api/webhook-mp sin CSRF pasa por excepción explícita (HMAC)
    @Test
    void seguridadFilter_postWebhookMercadoPagoSinCsrf_excepcionPermitida() throws Exception {
        when(request.getRequestURI()).thenReturn("/app/api/webhook-mp");
        when(request.getContextPath()).thenReturn("/app");

        filtro.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(response, never()).sendError(eq(HttpServletResponse.SC_FORBIDDEN), anyString());
    }

    // 11. SeguridadFilter: inyecta headers de seguridad y Referrer-Policy: no-referrer en /restablecer-clave
    @Test
    void seguridadFilter_inyectaHeadersSeguridadYReferrerNoReferrerEnRestablecerClave() throws Exception {
        when(request.getRequestURI()).thenReturn("/app/restablecer-clave");
        when(request.getContextPath()).thenReturn("/app");
        when(request.getMethod()).thenReturn("GET");
        when(request.getSession(false)).thenReturn(null);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn("csrf-public-token");

        filtro.doFilter(request, response, chain);

        verify(response).setHeader("X-Content-Type-Options", "nosniff");
        verify(response).setHeader("X-Frame-Options", "DENY");
        verify(response).setHeader("Referrer-Policy", "no-referrer");
        verify(response).setHeader("Permissions-Policy", "geolocation=(), microphone=(), camera=()");
        verify(response).setHeader(eq("Content-Security-Policy"), contains("frame-ancestors 'none'"));
        verify(response).setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        verify(chain).doFilter(request, response);
    }

    // 12. SeguridadFilter: HSTS solo se emite bajo HTTPS (isSecure o X-Forwarded-Proto: https), nunca en HTTP local
    @Test
    void seguridadFilter_hstsSoloBajoHttpsNoEnHttpLocal() throws Exception {
        // Caso 1: HTTP local -> NO emite HSTS
        when(request.getRequestURI()).thenReturn("/app/login");
        when(request.getContextPath()).thenReturn("/app");
        when(request.getMethod()).thenReturn("GET");
        when(request.isSecure()).thenReturn(false);
        when(request.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(request.getSession(false)).thenReturn(null);
        when(request.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn("csrf-login");

        filtro.doFilter(request, response, chain);

        verify(response, never()).setHeader(eq("Strict-Transport-Security"), anyString());

        // Caso 2: Detrás de reverse proxy HTTPS (X-Forwarded-Proto: https) -> SÍ emite HSTS
        HttpServletRequest reqHttps = mock(HttpServletRequest.class);
        HttpServletResponse resHttps = mock(HttpServletResponse.class);
        HttpSession sesHttps = mock(HttpSession.class);
        FilterChain chainHttps = mock(FilterChain.class);

        when(reqHttps.getRequestURI()).thenReturn("/app/login");
        when(reqHttps.getContextPath()).thenReturn("/app");
        when(reqHttps.getMethod()).thenReturn("GET");
        when(reqHttps.isSecure()).thenReturn(false);
        when(reqHttps.getHeader("X-Forwarded-Proto")).thenReturn("https");
        when(reqHttps.getSession(false)).thenReturn(null);
        when(reqHttps.getSession(true)).thenReturn(sesHttps);
        when(sesHttps.getAttribute(CsrfTokenUtil.SESSION_ATTR)).thenReturn("csrf-https");

        filtro.doFilter(reqHttps, resHttps, chainHttps);

        verify(resHttps).setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        verify(chainHttps).doFilter(reqHttps, resHttps);
    }
}
