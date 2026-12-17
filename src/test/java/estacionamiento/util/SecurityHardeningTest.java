package estacionamiento.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mindrot.jbcrypt.BCrypt;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.filter.RateLimitFilter;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.TipoVehiculoRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.service.UsuarioService;
import estacionamiento.service.VehiculoService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@ExtendWith(MockitoExtension.class)
class SecurityHardeningTest {

    private static final String TEST_QR_SECRET = "test-secret-ola3-estacionamiento-2026";
    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private NotificacionService notificacionService;

    @Mock
    private VehiculoRepository vehiculoRepository;

    @Mock
    private TipoVehiculoRepository tipoVehiculoRepository;

    // 1. QrSignatureUtil (Reserva): firma y valida correctamente
    @Test
    void qrSignature_reserva_firmaYValidaCorrectamente() {
        LocalDateTime fechaDesde = LocalDateTime.of(2026, 12, 20, 14, 30, 0);
        String qrFirmado = QrSignatureUtil.firmarQrReserva("ab123cd", 42, 1, fechaDesde, TEST_QR_SECRET);

        String[] partes = qrFirmado.split("\\|");
        assertEquals(5, partes.length);
        assertEquals("AB123CD", partes[0]);
        assertEquals(16, partes[4].length());

        ReservaId parseado = QrSignatureUtil.validarYParsearQrReserva(qrFirmado, TEST_QR_SECRET);
        assertEquals("AB123CD", parseado.getPatenteVehiculo());
        assertEquals(42, parseado.getNumeroUsuario());
        assertEquals(1, parseado.getNumeroTipoEstadia());
        assertEquals(fechaDesde, parseado.getFechaDesde());
    }

    // 2. QrSignatureUtil (Reserva): rechaza patente o usuario alterado
    @Test
    void qrSignature_reserva_rechazaPatenteOUsuarioAlterado() {
        LocalDateTime fechaDesde = LocalDateTime.of(2026, 12, 20, 14, 30, 0);
        String qrValido = QrSignatureUtil.firmarQrReserva("AB123CD", 42, 1, fechaDesde, TEST_QR_SECRET);
        String firma = qrValido.substring(qrValido.lastIndexOf('|') + 1);

        String qrPatenteAlterada = "ZZ999ZZ|42|1|" + fechaDesde + "|" + firma;
        String qrUsuarioAlterado = "AB123CD|99|1|" + fechaDesde + "|" + firma;

        assertThrows(SecurityException.class,
            () -> QrSignatureUtil.validarYParsearQrReserva(qrPatenteAlterada, TEST_QR_SECRET));
        assertThrows(SecurityException.class,
            () -> QrSignatureUtil.validarYParsearQrReserva(qrUsuarioAlterado, TEST_QR_SECRET));
    }

    // 3. QrSignatureUtil (Mensualista): firma y valida correctamente
    @Test
    void qrSignature_mensualista_firmaYValidaCorrectamente() {
        String qrFirmado = QrSignatureUtil.firmarQrMensualista(15, 4, "ae456bc", TEST_QR_SECRET);
        assertTrue(qrFirmado.startsWith("SUSC|15|4|AE456BC|"));

        QrSignatureUtil.QrMensualistaPayload payload =
            QrSignatureUtil.validarYParsearQrMensualista(qrFirmado, TEST_QR_SECRET);
        assertEquals(15, payload.getIdUsuario());
        assertEquals(4, payload.getCodigoPlan());
        assertEquals("AE456BC", payload.getPatente());
    }

    // 4. QrSignatureUtil (Mensualista): rechaza sin firma o firma inválida
    @Test
    void qrSignature_mensualista_rechazaSinFirmaOFirmaInvalida() {
        assertThrows(IllegalArgumentException.class,
            () -> QrSignatureUtil.validarYParsearQrMensualista("SUSC|15|4|AE456BC", TEST_QR_SECRET));

        assertThrows(SecurityException.class,
            () -> QrSignatureUtil.validarYParsearQrMensualista("SUSC|15|4|AE456BC|0123456789abcdef", TEST_QR_SECRET));
    }

    // 5. SuscripcionService (Tótem desatendido): rechaza patente manual sin QR firmado
    @Test
    void mensualistaBarrera_totemDesatendido_rechazaPatenteManualSinQrFirmado() {
        SuscripcionService suscripcionService = new SuscripcionService(
            mock(SuscripcionRepository.class),
            usuarioRepository,
            mock(TipoPlanRepository.class),
            mock(PrecioHistoricoTPRepository.class),
            mock(PagoSuscripcionRepository.class),
            notificacionService,
            Clock.system(ZONA_AR),
            null,
            null,
            vehiculoRepository
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            suscripcionService.validarAccesoBarreraMensualista("AB123CD", "INGRESO", 1, true)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("pase qr"));
        verify(vehiculoRepository, never()).buscarPorPatente(anyString());
    }

    // 6. RateLimitFilter (/login): bloquea con 429 al 6to intento fallido y desbloquea tras ventana
    @Test
    void rateLimit_login_bloqueaCon429AlSextoIntentoFallidoYDesbloqueaTrasVentana() throws Exception {
        AtomicReference<Instant> relojMutable = new AtomicReference<>(Instant.parse("2026-12-17T12:00:00Z"));
        Clock relojControlado = new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return relojMutable.get(); }
        };

        RateLimitFilter filter = new RateLimitFilter(relojControlado);
        FilterChain chain = mock(FilterChain.class);

        // 5 intentos fallidos permitidos (no hay usuarioLogueado en sesión)
        for (int i = 0; i < 5; i++) {
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getMethod()).thenReturn("POST");
            when(req.getRequestURI()).thenReturn("/app/login");
            when(req.getContextPath()).thenReturn("/app");
            when(req.getRemoteAddr()).thenReturn("190.10.20.30");
            when(req.getParameter("nombreUsuario")).thenReturn("victima");
            when(req.getSession(false)).thenReturn(null);

            filter.doFilter(req, res, chain);
            verify(res, never()).setStatus(RateLimitFilter.HTTP_TOO_MANY_REQUESTS);
        }
        verify(chain, times(5)).doFilter(any(), any());

        // 6to intento dentro de los 15 minutos -> 429 Too Many Requests
        HttpServletRequest req6 = mock(HttpServletRequest.class);
        HttpServletResponse res6 = mock(HttpServletResponse.class);
        when(req6.getMethod()).thenReturn("POST");
        when(req6.getRequestURI()).thenReturn("/app/login");
        when(req6.getContextPath()).thenReturn("/app");
        when(req6.getRemoteAddr()).thenReturn("190.10.20.30");
        when(req6.getParameter("nombreUsuario")).thenReturn("victima");
        when(res6.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        filter.doFilter(req6, res6, chain);

        verify(res6).setStatus(RateLimitFilter.HTTP_TOO_MANY_REQUESTS);
        verify(res6).setHeader(eq("Retry-After"), anyString());
        verify(chain, times(5)).doFilter(any(), any()); // No avanzó

        // Avanzamos 16 minutos -> se desbloquea
        relojMutable.set(relojMutable.get().plusSeconds(16 * 60));
        HttpServletRequest reqDesbloqueado = mock(HttpServletRequest.class);
        HttpServletResponse resDesbloqueado = mock(HttpServletResponse.class);
        when(reqDesbloqueado.getMethod()).thenReturn("POST");
        when(reqDesbloqueado.getRequestURI()).thenReturn("/app/login");
        when(reqDesbloqueado.getContextPath()).thenReturn("/app");
        when(reqDesbloqueado.getRemoteAddr()).thenReturn("190.10.20.30");
        when(reqDesbloqueado.getParameter("nombreUsuario")).thenReturn("victima");
        when(reqDesbloqueado.getSession(false)).thenReturn(null);

        filter.doFilter(reqDesbloqueado, resDesbloqueado, chain);
        verify(resDesbloqueado, never()).setStatus(RateLimitFilter.HTTP_TOO_MANY_REQUESTS);
        verify(chain, times(6)).doFilter(any(), any());
    }

    // 7. RateLimitFilter (/recuperar-clave): bloquea con 429 al 4to intento en la misma hora
    @Test
    void rateLimit_recuperarClave_bloqueaCon429AlCuartoIntentoPorHora() throws Exception {
        Clock relojFijo = Clock.fixed(Instant.parse("2026-12-17T15:00:00Z"), ZoneOffset.UTC);
        RateLimitFilter filter = new RateLimitFilter(relojFijo);
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 3; i++) {
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getMethod()).thenReturn("POST");
            when(req.getRequestURI()).thenReturn("/app/recuperar-clave");
            when(req.getContextPath()).thenReturn("/app");
            when(req.getRemoteAddr()).thenReturn("181.1.2.3");
            when(req.getParameter("mail")).thenReturn("cliente@correo.com");

            filter.doFilter(req, res, chain);
            verify(res, never()).setStatus(RateLimitFilter.HTTP_TOO_MANY_REQUESTS);
        }
        verify(chain, times(3)).doFilter(any(), any());

        // 4to intento dentro de la hora -> 429
        HttpServletRequest req4 = mock(HttpServletRequest.class);
        HttpServletResponse res4 = mock(HttpServletResponse.class);
        when(req4.getMethod()).thenReturn("POST");
        when(req4.getRequestURI()).thenReturn("/app/recuperar-clave");
        when(req4.getContextPath()).thenReturn("/app");
        when(req4.getRemoteAddr()).thenReturn("181.1.2.3");
        when(req4.getParameter("mail")).thenReturn("cliente@correo.com");
        when(res4.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        filter.doFilter(req4, res4, chain);

        verify(res4).setStatus(RateLimitFilter.HTTP_TOO_MANY_REQUESTS);
        verify(chain, times(3)).doFilter(any(), any());
    }

    // 8. SEC-12: solicitarRecuperacionContrasenia almacena hash SHA-256 en BD y valida contra token plano
    @Test
    void recuperacionClave_almacenaHashSha256EnBdYValidaContraTokenPlano() {
        UsuarioService usuarioService = new UsuarioService(usuarioRepository, notificacionService);
        Usuario usuario = new Usuario();
        usuario.setNumero(7);
        usuario.setMail("ana@correo.com");
        usuario.setNombre("Ana");
        usuario.setRol(RolesUsuario.CLIENTE);

        when(usuarioRepository.buscarPorMail("ana@correo.com")).thenReturn(usuario);

        usuarioService.solicitarRecuperacionContrasenia("ana@correo.com", "https://miapp.com");

        ArgumentCaptor<String> enlaceCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificacionService).enviarRecuperacionContrasenia(eq(usuario), enlaceCaptor.capture());

        String enlace = enlaceCaptor.getValue();
        assertTrue(enlace.startsWith("https://miapp.com/restablecer-clave?token="));
        String tokenPlano = enlace.substring(enlace.indexOf("token=") + 6);
        assertEquals(43, tokenPlano.length());

        // En BD se guardó el hash SHA-256 hex (64 caracteres), nunca el token plano
        String tokenGuardadoEnBd = usuario.getTokenRecuperacion();
        assertNotNull(tokenGuardadoEnBd);
        assertEquals(64, tokenGuardadoEnBd.length());
        assertNotEquals(tokenPlano, tokenGuardadoEnBd);
        assertEquals(UsuarioService.hashearTokenRecuperacion(tokenPlano), tokenGuardadoEnBd);

        // Validar el token plano contra la BD busca por su hash SHA-256
        when(usuarioRepository.buscarPorTokenRecuperacion(tokenGuardadoEnBd)).thenReturn(usuario);
        assertTrue(usuarioService.esTokenRecuperacionValido(tokenPlano));
    }

    // 9. SEC-12: rechaza token alterado o expirado
    @Test
    void recuperacionClave_rechazaTokenAlteradoOExpirado() {
        UsuarioService usuarioService = new UsuarioService(usuarioRepository, notificacionService);

        String tokenAlterado = "token-invalido-alterado-123456";
        when(usuarioRepository.buscarPorTokenRecuperacion(UsuarioService.hashearTokenRecuperacion(tokenAlterado)))
            .thenReturn(null);
        assertFalse(usuarioService.esTokenRecuperacionValido(tokenAlterado));

        Usuario expirado = new Usuario();
        expirado.setNumero(8);
        expirado.setTokenExpiracion(LocalDateTime.now(ZONA_AR).minusMinutes(5));
        String tokenExpirado = "token-expirado-xyz";
        when(usuarioRepository.buscarPorTokenRecuperacion(UsuarioService.hashearTokenRecuperacion(tokenExpirado)))
            .thenReturn(expirado);

        assertFalse(usuarioService.esTokenRecuperacionValido(tokenExpirado));
        assertThrows(IllegalArgumentException.class, () ->
            usuarioService.restablecerContrasenia(tokenExpirado, "ClaveSegura123", "ClaveSegura123")
        );
    }

    // 10. SEC-16: autenticar usuario inexistente ejecuta dummy BCrypt y lanza error genérico
    @Test
    void autenticar_usuarioInexistente_ejecutaDummyBcryptYLanzaErrorGenerico() {
        UsuarioService usuarioService = new UsuarioService(usuarioRepository, notificacionService);
        when(usuarioRepository.buscarPorNombreUsuario("no_existe")).thenReturn(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            usuarioService.autenticar("no_existe", "ClaveCualquiera123")
        );
        assertEquals("Credenciales incorrectas o usuario inactivo.", ex.getMessage());
    }

    // 11. SEC-15: actualizarPerfilPropio bloquea cambio de contraseña o email sin clave actual válida
    @Test
    void perfilPropio_cambioContraseniaOEmailSinClaveActualValida_bloqueado() {
        UsuarioService usuarioService = new UsuarioService(usuarioRepository, notificacionService);
        Usuario existente = new Usuario();
        existente.setNumero(12);
        existente.setNombre("Carlos");
        existente.setApellido("Gómez");
        existente.setNombreUsuario("cgomez");
        existente.setMail("carlos@correo.com");
        existente.setDireccion("Mitre 500");
        existente.setNumeroTelefono("3415551111");
        existente.setRol(RolesUsuario.CLIENTE);
        existente.setContrasenia(BCrypt.hashpw("ClaveActual2026", BCrypt.gensalt(4)));

        when(usuarioRepository.buscarPorNumero(12)).thenReturn(existente);

        // Intento cambiar mail sin contraseña actual
        Usuario cambioMail = new Usuario();
        cambioMail.setNombre("Carlos");
        cambioMail.setApellido("Gómez");
        cambioMail.setNombreUsuario("cgomez");
        cambioMail.setMail("atacante@evil.com");
        cambioMail.setDireccion("Mitre 500");
        cambioMail.setNumeroTelefono("3415551111");
        cambioMail.setRol(RolesUsuario.CLIENTE);

        assertThrows(IllegalArgumentException.class, () ->
            usuarioService.actualizarPerfilPropio(12, cambioMail, "")
        );

        // Intento cambiar contraseña con clave actual incorrecta
        Usuario cambioClave = new Usuario();
        cambioClave.setNombre("Carlos");
        cambioClave.setApellido("Gómez");
        cambioClave.setNombreUsuario("cgomez");
        cambioClave.setMail("carlos@correo.com");
        cambioClave.setDireccion("Mitre 500");
        cambioClave.setNumeroTelefono("3415551111");
        cambioClave.setRol(RolesUsuario.CLIENTE);
        cambioClave.setContrasenia("NuevaClave2026");

        assertThrows(IllegalArgumentException.class, () ->
            usuarioService.actualizarPerfilPropio(12, cambioClave, "ClaveIncorrecta!")
        );
        verify(usuarioRepository, never()).actualizar(eq(12), any());
    }

    // 12. SEC-15: contraseña menor a 8 caracteres bloqueada en registro y perfil propio
    @Test
    void perfilPropio_contraseniaMenorA8Caracteres_bloqueado() {
        UsuarioService usuarioService = new UsuarioService(usuarioRepository, notificacionService);
        Usuario existente = new Usuario();
        existente.setNumero(12);
        existente.setNombre("Carlos");
        existente.setApellido("Gómez");
        existente.setNombreUsuario("cgomez");
        existente.setMail("carlos@correo.com");
        existente.setDireccion("Mitre 500");
        existente.setNumeroTelefono("3415551111");
        existente.setRol(RolesUsuario.CLIENTE);
        existente.setContrasenia(BCrypt.hashpw("ClaveActual2026", BCrypt.gensalt(4)));

        when(usuarioRepository.buscarPorNumero(12)).thenReturn(existente);

        Usuario datosCorta = new Usuario();
        datosCorta.setNombre("Carlos");
        datosCorta.setApellido("Gómez");
        datosCorta.setNombreUsuario("cgomez");
        datosCorta.setMail("carlos@correo.com");
        datosCorta.setDireccion("Mitre 500");
        datosCorta.setNumeroTelefono("3415551111");
        datosCorta.setRol(RolesUsuario.CLIENTE);
        datosCorta.setContrasenia("1234567"); // 7 caracteres (< 8)

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            usuarioService.actualizarPerfilPropio(12, datosCorta, "ClaveActual2026")
        );
        assertTrue(ex.getMessage().contains("8 caracteres"));
        verify(usuarioRepository, never()).actualizar(eq(12), any());
    }

    // 13. SEC-18: VehiculoService rechaza patente inválida o descripción excedida
    @Test
    void vehiculoService_patenteInvalidaODescripcionExcedida_bloqueado() {
        VehiculoService vehiculoService = new VehiculoService(vehiculoRepository, tipoVehiculoRepository);
        Usuario cliente = new Usuario();
        cliente.setNumero(20);

        // Patentes inválidas (símbolos, espacios, muy corta, muy larga)
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.registrarVehiculoCliente(cliente, "AB 123", "Auto", 1));
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.registrarVehiculoCliente(cliente, "<script>", "Auto", 1));
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.registrarVehiculoCliente(cliente, "ABC12", "Auto", 1));
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.registrarVehiculoCliente(cliente, "ABCDEFGHI", "Auto", 1));

        // Descripción > 100 caracteres
        String descLarga = "A".repeat(101);
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.registrarVehiculoCliente(cliente, "AB123CD", descLarga, 1));

        verify(vehiculoRepository, never()).guardar(any());
    }

    // 14. SEC-18: VehiculoService registra y elimina correctamente con patente válida y propietario correcto
    @Test
    void vehiculoService_patenteValidaYPropietarioCorrecto_registraYElimina() {
        VehiculoService vehiculoService = new VehiculoService(vehiculoRepository, tipoVehiculoRepository);
        Usuario duenio = new Usuario();
        duenio.setNumero(20);
        Usuario otroUsuario = new Usuario();
        otroUsuario.setNumero(99);

        TipoVehiculo auto = new TipoVehiculo();
        auto.setNumero(1);
        auto.setNombre("Auto");

        when(vehiculoRepository.buscarPorPatente("AB123CD")).thenReturn(null);
        when(tipoVehiculoRepository.buscarPorClave(1)).thenReturn(auto);

        vehiculoService.registrarVehiculoCliente(duenio, " ab123cd ", "Fiat Cronos Gris", 1);

        ArgumentCaptor<Vehiculo> vehiculoCaptor = ArgumentCaptor.forClass(Vehiculo.class);
        verify(vehiculoRepository).guardar(vehiculoCaptor.capture());
        assertEquals("AB123CD", vehiculoCaptor.getValue().getPatente());
        assertEquals("Fiat Cronos Gris", vehiculoCaptor.getValue().getDescripcion());
        assertEquals(duenio, vehiculoCaptor.getValue().getUsuario());

        // Intento de eliminación por otro usuario -> bloqueado
        Vehiculo guardado = vehiculoCaptor.getValue();
        when(vehiculoRepository.buscarPorPatente("AB123CD")).thenReturn(guardado);
        assertThrows(IllegalArgumentException.class, () ->
            vehiculoService.eliminarVehiculoCliente(otroUsuario, "AB123CD"));
        verify(vehiculoRepository, never()).eliminar(anyString());

        // Eliminación por su dueño -> permitida
        vehiculoService.eliminarVehiculoCliente(duenio, "ab123cd");
        verify(vehiculoRepository).eliminar("AB123CD");
    }
}
