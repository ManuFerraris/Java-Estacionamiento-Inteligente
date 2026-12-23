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
import org.mindrot.jbcrypt.BCrypt;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.api.ApiResponse;
import estacionamiento.dto.api.CocheraApiDTO;
import estacionamiento.filter.ApiCorsFilter;
import estacionamiento.filter.SeguridadFilter;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.service.UsuarioService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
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

    // 11. SeguridadFilter: POST /api/v1/reservas/pagar-pendiente permitido para CLIENTE y denegado para otros roles
    @Test
    void seguridadFilter_apiV1PagarPendiente_permitidoParaClienteYDenegadoParaOtroRol() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();

        // Caso 1: CLIENTE autenticado con JWT -> pasa sin CSRF
        HttpServletRequest reqCliente = mock(HttpServletRequest.class);
        HttpServletResponse resCliente = mock(HttpServletResponse.class);
        FilterChain chainCliente = mock(FilterChain.class);
        String tokenCliente = JwtUtil.generarToken(crearUsuarioEjemplo());

        when(reqCliente.getRequestURI()).thenReturn("/app/api/v1/reservas/pagar-pendiente");
        when(reqCliente.getContextPath()).thenReturn("/app");
        when(reqCliente.getMethod()).thenReturn("POST");
        when(reqCliente.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(reqCliente.getHeader("Authorization")).thenReturn("Bearer " + tokenCliente);

        filtro.doFilter(reqCliente, resCliente, chainCliente);
        verify(chainCliente).doFilter(reqCliente, resCliente);

        // Caso 1b: CLIENTE con barra final normalizada (/api/v1/reservas/pagar-pendiente/) -> también pasa
        HttpServletRequest reqBarra = mock(HttpServletRequest.class);
        HttpServletResponse resBarra = mock(HttpServletResponse.class);
        FilterChain chainBarra = mock(FilterChain.class);
        when(reqBarra.getRequestURI()).thenReturn("/app/api/v1/reservas/pagar-pendiente/");
        when(reqBarra.getContextPath()).thenReturn("/app");
        when(reqBarra.getMethod()).thenReturn("POST");
        when(reqBarra.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(reqBarra.getHeader("Authorization")).thenReturn("Bearer " + tokenCliente);

        filtro.doFilter(reqBarra, resBarra, chainBarra);
        verify(chainBarra).doFilter(reqBarra, resBarra);

        // Caso 2: ENCARGADO -> 403 JSON
        Usuario encargado = crearUsuarioEjemplo();
        encargado.setRol(RolesUsuario.ENCARGADO);
        String tokenEncargado = JwtUtil.generarToken(encargado);

        HttpServletRequest reqEnc = mock(HttpServletRequest.class);
        HttpServletResponse resEnc = mock(HttpServletResponse.class);
        FilterChain chainEnc = mock(FilterChain.class);
        StringWriter sw = new StringWriter();

        when(reqEnc.getRequestURI()).thenReturn("/app/api/v1/reservas/pagar-pendiente");
        when(reqEnc.getContextPath()).thenReturn("/app");
        when(reqEnc.getMethod()).thenReturn("POST");
        when(reqEnc.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(reqEnc.getHeader("Authorization")).thenReturn("Bearer " + tokenEncargado);
        when(resEnc.getWriter()).thenReturn(new PrintWriter(sw));

        filtro.doFilter(reqEnc, resEnc, chainEnc);
        verify(resEnc).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chainEnc, never()).doFilter(reqEnc, resEnc);
    }

    // 12. SeguridadFilter: nuevas rutas /api/v1/suscripciones/* permitidas para CLIENTE y bloqueadas (403) para otros roles
    @Test
    void seguridadFilter_apiV1SuscripcionesRutasNuevas_permitidoParaClienteYDenegadoParaOtroRol() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();
        String tokenCliente = JwtUtil.generarToken(crearUsuarioEjemplo());

        Usuario admin = crearUsuarioEjemplo();
        admin.setRol(RolesUsuario.ADMIN);
        String tokenAdmin = JwtUtil.generarToken(admin);

        String[][] rutas = new String[][] {
            { "GET", "/app/api/v1/suscripciones/planes" },
            { "POST", "/app/api/v1/suscripciones/cambiar-plan" },
            { "POST", "/app/api/v1/suscripciones/cancelar-downgrade" },
            { "POST", "/app/api/v1/suscripciones/pagar-pendiente" }
        };

        for (String[] ruta : rutas) {
            String metodo = ruta[0];
            String uri = ruta[1];

            // CLIENTE -> pasa sin CSRF
            HttpServletRequest reqOk = mock(HttpServletRequest.class);
            HttpServletResponse resOk = mock(HttpServletResponse.class);
            FilterChain chainOk = mock(FilterChain.class);
            when(reqOk.getRequestURI()).thenReturn(uri);
            when(reqOk.getContextPath()).thenReturn("/app");
            when(reqOk.getMethod()).thenReturn(metodo);
            when(reqOk.getHeader("X-Forwarded-Proto")).thenReturn(null);
            when(reqOk.getHeader("Authorization")).thenReturn("Bearer " + tokenCliente);

            filtro.doFilter(reqOk, resOk, chainOk);
            verify(chainOk).doFilter(reqOk, resOk);

            // ADMIN -> 403 Forbidden JSON
            HttpServletRequest reqDeny = mock(HttpServletRequest.class);
            HttpServletResponse resDeny = mock(HttpServletResponse.class);
            FilterChain chainDeny = mock(FilterChain.class);
            when(reqDeny.getRequestURI()).thenReturn(uri);
            when(reqDeny.getContextPath()).thenReturn("/app");
            when(reqDeny.getMethod()).thenReturn(metodo);
            when(reqDeny.getHeader("X-Forwarded-Proto")).thenReturn(null);
            when(reqDeny.getHeader("Authorization")).thenReturn("Bearer " + tokenAdmin);
            when(resDeny.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

            filtro.doFilter(reqDeny, resDeny, chainDeny);
            verify(resDeny).setStatus(HttpServletResponse.SC_FORBIDDEN);
            verify(chainDeny, never()).doFilter(reqDeny, resDeny);
        }
    }

    // 13. PagoSuscripcionService: obtenerPendienteDeUsuario valida anti-IDOR y estado PENDIENTE
    @Test
    void pagoSuscripcionService_obtenerPendienteDeUsuario_validaPertenenciaYEstado() {
        PagoSuscripcionRepository repo = mock(PagoSuscripcionRepository.class);
        PagoSuscripcionService service = new PagoSuscripcionService(repo);

        Usuario duenio = crearUsuarioEjemplo(); // numero = 77
        Suscripcion susc = new Suscripcion();
        susc.setUsuario(duenio);

        PagoSuscripcion pagoPendiente = new PagoSuscripcion();
        pagoPendiente.setId(501);
        pagoPendiente.setSuscripcion(susc);
        pagoPendiente.setEstado(EstadoPago.PENDIENTE);
        pagoPendiente.setMonto(new BigDecimal("12000.00"));

        when(repo.buscarPorClave(501)).thenReturn(pagoPendiente);

        // Dueño correcto + PENDIENTE -> OK
        PagoSuscripcion encontrado = service.obtenerPendienteDeUsuario(501, 77);
        assertEquals(501, encontrado.getId());

        // Otro usuario (IDOR) -> rechazado
        assertThrows(IllegalArgumentException.class, () -> service.obtenerPendienteDeUsuario(501, 999));

        // Ya pagado (APROBADO) -> rechazado
        pagoPendiente.setEstado(EstadoPago.APROBADO);
        assertThrows(IllegalArgumentException.class, () -> service.obtenerPendienteDeUsuario(501, 77));
    }

    // 14. SeguridadFilter: PUT /api/v1/auth/perfil y PUT /api/v1/auth/password permitidos para CLIENTE y denegados para otros roles
    @Test
    void seguridadFilter_apiV1PerfilYPassword_permitidoParaClienteYDenegadoParaOtroRol() throws Exception {
        SeguridadFilter filtro = new SeguridadFilter();
        String tokenCliente = JwtUtil.generarToken(crearUsuarioEjemplo());

        Usuario encargado = crearUsuarioEjemplo();
        encargado.setRol(RolesUsuario.ENCARGADO);
        String tokenEncargado = JwtUtil.generarToken(encargado);

        String[] rutas = new String[] {
            "/app/api/v1/auth/perfil",
            "/app/api/v1/auth/password"
        };

        for (String uri : rutas) {
            // CLIENTE con PUT -> permitido
            HttpServletRequest reqOk = mock(HttpServletRequest.class);
            HttpServletResponse resOk = mock(HttpServletResponse.class);
            FilterChain chainOk = mock(FilterChain.class);
            when(reqOk.getRequestURI()).thenReturn(uri);
            when(reqOk.getContextPath()).thenReturn("/app");
            when(reqOk.getMethod()).thenReturn("PUT");
            when(reqOk.getHeader("X-Forwarded-Proto")).thenReturn(null);
            when(reqOk.getHeader("Authorization")).thenReturn("Bearer " + tokenCliente);

            filtro.doFilter(reqOk, resOk, chainOk);
            verify(chainOk).doFilter(reqOk, resOk);

            // ENCARGADO con PUT -> 403 Forbidden
            HttpServletRequest reqDeny = mock(HttpServletRequest.class);
            HttpServletResponse resDeny = mock(HttpServletResponse.class);
            FilterChain chainDeny = mock(FilterChain.class);
            when(reqDeny.getRequestURI()).thenReturn(uri);
            when(reqDeny.getContextPath()).thenReturn("/app");
            when(reqDeny.getMethod()).thenReturn("PUT");
            when(reqDeny.getHeader("X-Forwarded-Proto")).thenReturn(null);
            when(reqDeny.getHeader("Authorization")).thenReturn("Bearer " + tokenEncargado);
            when(resDeny.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

            filtro.doFilter(reqDeny, resDeny, chainDeny);
            verify(resDeny).setStatus(HttpServletResponse.SC_FORBIDDEN);
            verify(chainDeny, never()).doFilter(reqDeny, resDeny);

            // Sin token -> 401 Unauthorized
            HttpServletRequest reqAnon = mock(HttpServletRequest.class);
            HttpServletResponse resAnon = mock(HttpServletResponse.class);
            FilterChain chainAnon = mock(FilterChain.class);
            when(reqAnon.getRequestURI()).thenReturn(uri);
            when(reqAnon.getContextPath()).thenReturn("/app");
            when(reqAnon.getMethod()).thenReturn("PUT");
            when(reqAnon.getHeader("X-Forwarded-Proto")).thenReturn(null);
            when(reqAnon.getHeader("Authorization")).thenReturn(null);
            when(resAnon.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

            filtro.doFilter(reqAnon, resAnon, chainAnon);
            verify(resAnon).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            verify(chainAnon, never()).doFilter(reqAnon, resAnon);
        }
    }

    // 15. UsuarioService: actualizarDatosPerfilPropio y cambiarContraseniaPropia validan reglas y BCrypt actual
    @Test
    void usuarioService_perfilPropioYCambioContrasenia_validaReglasYContraseniaActual() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        UsuarioService service = new UsuarioService(repo);

        String hashInicial = BCrypt.hashpw("ClaveActual123", BCrypt.gensalt(4));
        Usuario existente = crearUsuarioEjemplo();
        existente.setMail("manuel@ejemplo.com");
        existente.setMailRecuperacion("backup@ejemplo.com");
        existente.setDireccion("Av. Pellegrini 1500");
        existente.setNumeroTelefono("3415001122");
        existente.setContrasenia(hashInicial);

        when(repo.buscarPorNumero(77)).thenReturn(existente);
        when(repo.buscarPorMail("manuel@ejemplo.com")).thenReturn(existente);
        when(repo.buscarPorNombreUsuario("mrodriguez")).thenReturn(existente);

        // 1) Actualizar datos sin cambiar mail ni clave -> no exige contraseniaActual
        service.actualizarDatosPerfilPropio(
            77, "Manuel Editado", "Rodríguez", "3416009988", "Bv. Oroño 800",
            "manuel@ejemplo.com", "recup2@ejemplo.com", null
        );
        ArgumentCaptor<Usuario> captorPerfil = ArgumentCaptor.forClass(Usuario.class);
        verify(repo).actualizar(org.mockito.ArgumentMatchers.eq(77), captorPerfil.capture());
        assertEquals("Manuel Editado", captorPerfil.getValue().getNombre());
        assertEquals("recup2@ejemplo.com", captorPerfil.getValue().getMailRecuperacion());
        assertEquals(hashInicial, captorPerfil.getValue().getContrasenia());

        // 2) Cambiar mail sin contraseniaActual -> rechazado
        assertThrows(IllegalArgumentException.class, () ->
            service.actualizarDatosPerfilPropio(
                77, "Manuel", "Rodríguez", "3415001122", "Bv. Oroño 800",
                "nuevo@ejemplo.com", null, ""
            )
        );

        // 3) Cambiar contraseña con confirmación distinta -> rechazado
        assertThrows(IllegalArgumentException.class, () ->
            service.cambiarContraseniaPropia(77, "ClaveActual123", "NuevaClave999", "OtraClave999")
        );

        // 4) Cambiar contraseña con contraseña actual errónea -> rechazado
        assertThrows(IllegalArgumentException.class, () ->
            service.cambiarContraseniaPropia(77, "ClaveIncorrecta", "NuevaClave999", "NuevaClave999")
        );

        // 5) Cambiar contraseña correctamente -> actualiza hash BCrypt
        service.cambiarContraseniaPropia(77, "ClaveActual123", "NuevaClave999", "NuevaClave999");
        ArgumentCaptor<Usuario> captorClave = ArgumentCaptor.forClass(Usuario.class);
        verify(repo, org.mockito.Mockito.times(2)).actualizar(org.mockito.ArgumentMatchers.eq(77), captorClave.capture());
        assertTrue(BCrypt.checkpw("NuevaClave999", captorClave.getValue().getContrasenia()));
    }

    // 16. CocheraApiDTO: expone latitud y longitud (tanto con valores reales como null)
    @Test
    void cocheraApiDto_exponeLatitudYLongitudInclusoSiSonNull() {
        Cochera conCoords = new Cochera(1, "Cochera Centro", "Mitre 800", "Cubierta");
        conCoords.setLatitud(-32.94682);
        conCoords.setLongitud(-60.63932);
        CocheraApiDTO dtoCon = new CocheraApiDTO(conCoords, 20L, java.util.List.of());
        assertEquals(-32.94682, dtoCon.getLatitud());
        assertEquals(-60.63932, dtoCon.getLongitud());
        String jsonCon = JsonResponseUtil.toJson(ApiResponse.ok(dtoCon));
        assertTrue(jsonCon.contains("\"latitud\":-32.94682"));
        assertTrue(jsonCon.contains("\"longitud\":-60.63932"));

        Cochera sinCoords = new Cochera(2, "Cochera Sin GPS", "Sarmiento 1553", "Descubierta");
        CocheraApiDTO dtoSin = new CocheraApiDTO(sinCoords, 10L, java.util.List.of());
        assertEquals(null, dtoSin.getLatitud());
        assertEquals(null, dtoSin.getLongitud());
    }
}
