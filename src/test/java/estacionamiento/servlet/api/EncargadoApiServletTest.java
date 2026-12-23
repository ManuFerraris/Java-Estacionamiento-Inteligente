package estacionamiento.servlet.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoRepository;
import estacionamiento.repository.PrecioHistoricoTVRepository;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.repository.mysql.ReservaRepositoryMySQL;
import estacionamiento.service.AsignacionCocheraService;
import estacionamiento.service.CocheraService;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.JwtUtil;
import estacionamiento.util.QrTokenUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class EncargadoApiServletTest {

    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");

    private Reserva construirReservaDetached(int codigoCochera, int codigoLugar, EstadoReserva estado,
            LocalDateTime fechaDesde, LocalDateTime fechaHastaTentativa) {
        Cochera cochera = new Cochera(codigoCochera, "Cochera Centro", "Mitre 800", "3410000000");
        Lugar lugar = new Lugar(codigoLugar, "Box " + codigoLugar, 1, cochera);

        TipoVehiculo tv = new TipoVehiculo();
        tv.setNumero(1);

        Usuario usuario = new Usuario();
        usuario.setNumero(25);
        usuario.setNombre("Juan");
        usuario.setMail("juan@test.com");

        Vehiculo vehiculo = new Vehiculo("AB123CD", "Auto gris", tv);
        vehiculo.setUsuario(usuario);

        TipoEstadia tipoEstadia = new TipoEstadia();
        tipoEstadia.setNumero(1);
        tipoEstadia.setDescripcion("Por Hora");

        Pago senia = new Pago();
        senia.setNumero(100);
        senia.setMonto(new BigDecimal("1500.00"));
        senia.setEstado(EstadoPago.APROBADO);

        ReservaId id = new ReservaId("AB123CD", 25, 1, fechaDesde);
        Reserva r = new Reserva(
            vehiculo, usuario, tipoEstadia, fechaHastaTentativa, null, estado,
            new BigDecimal("1500.00"), senia, null, lugar
        );
        r.setId(id);
        return r;
    }

    @SuppressWarnings("unchecked")
    @Test
    void reservaRepositoryMySQL_buscarPorClave_ejecutaLeftJoinFetchCompletoYCierraSession() {
        EntityManagerFactory emf = mock(EntityManagerFactory.class);
        EntityManager em = mock(EntityManager.class);
        TypedQuery<Reserva> query = mock(TypedQuery.class);

        LocalDateTime ahora = LocalDateTime.now(ZONA_AR).withSecond(0).withNano(0);
        Reserva esperada = construirReservaDetached(3, 11, EstadoReserva.PENDIENTE, ahora, ahora.plusHours(2));

        when(emf.createEntityManager()).thenReturn(em);
        when(em.createQuery(anyString(), eq(Reserva.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.setMaxResults(anyInt())).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(esperada));

        ReservaRepositoryMySQL repo = new ReservaRepositoryMySQL(emf);
        Reserva resultado = repo.buscarPorClave(esperada.getId());

        assertSame(esperada, resultado);
        // Verifica que el EntityManager se cerró y que los datos de lugar/cochera ya venían hidratados
        verify(em).close();
        assertNotNull(resultado.getLugar());
        assertEquals(11, resultado.getLugar().getCodigo());
        assertEquals(3, resultado.getLugar().getCochera().getCodigo());

        ArgumentCaptor<String> jpqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(em).createQuery(jpqlCaptor.capture(), eq(Reserva.class));
        String jpql = jpqlCaptor.getValue();
        assertTrue(jpql.contains("LEFT JOIN FETCH r.lugar l"), "Debe cargar r.lugar con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH l.cochera"), "Debe cargar l.cochera con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH r.vehiculo v"), "Debe cargar r.vehiculo con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH v.tipoVehiculo"), "Debe cargar v.tipoVehiculo con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH r.usuario"), "Debe cargar r.usuario con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH r.tipoEstadia"), "Debe cargar r.tipoEstadia con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH r.pagoSenia"), "Debe cargar r.pagoSenia con LEFT JOIN FETCH");
        assertTrue(jpql.contains("LEFT JOIN FETCH r.pagoSaldo"), "Debe cargar r.pagoSaldo con LEFT JOIN FETCH");
    }

    @Test
    void entidadesReservaYLugar_tienenFetchTypeEagerParaLugarYCochera() throws Exception {
        jakarta.persistence.ManyToOne lugarAnn =
            Reserva.class.getDeclaredField("lugar").getAnnotation(jakarta.persistence.ManyToOne.class);
        assertNotNull(lugarAnn);
        assertEquals(jakarta.persistence.FetchType.EAGER, lugarAnn.fetch(),
            "Reserva.lugar debe ser FetchType.EAGER para evitar LazyInitializationException fuera de sesión");

        jakarta.persistence.ManyToOne cocheraAnn =
            Lugar.class.getDeclaredField("cochera").getAnnotation(jakarta.persistence.ManyToOne.class);
        assertNotNull(cocheraAnn);
        assertEquals(jakarta.persistence.FetchType.EAGER, cocheraAnn.fetch(),
            "Lugar.cochera debe ser FetchType.EAGER");
    }

    @Test
    void encargadoApiServlet_ingresoYSalidaConReservaDetached_responde200SinLazyException() throws Exception {
        LocalDateTime ahora = LocalDateTime.now(ZONA_AR).withSecond(0).withNano(0);
        Reserva reserva = construirReservaDetached(3, 11, EstadoReserva.PENDIENTE, ahora, ahora.plusHours(2));
        String qrToken = QrTokenUtil.generarToken(reserva.getId());

        // Repositorio simulado que devuelve la entidad detached (em ya cerrado)
        ReservaRepository reservaRepo = mock(ReservaRepository.class);
        when(reservaRepo.buscarPorClave(reserva.getId())).thenReturn(reserva);

        NotificacionService notiMock = mock(NotificacionService.class);
        PagoRepository pagoRepo = mock(PagoRepository.class);
        PrecioHistoricoTVRepository precioRepo = mock(PrecioHistoricoTVRepository.class);

        ReservaService reservaService = new ReservaService(
            reservaRepo,
            mock(LugarRepository.class),
            mock(VehiculoRepository.class),
            mock(UsuarioRepository.class),
            mock(TipoEstadiaRepository.class),
            precioRepo,
            mock(SuscripcionService.class),
            pagoRepo,
            notiMock,
            mock(CocheraTipoEstadiaRepository.class)
        );

        Cochera cochera3 = new Cochera(3, "Cochera Centro", "Mitre 800", "3410000000");
        AsignacionCocheraService asignacionService = mock(AsignacionCocheraService.class);
        when(asignacionService.obtenerCocherasDeEncargado(99)).thenReturn(List.of(cochera3));

        EncargadoApiServlet servlet = new EncargadoApiServlet(
            asignacionService, mock(CocheraService.class), reservaService, mock(SuscripcionService.class)
        );

        // 1. POST /api/v1/encargado/reservas/ingreso usando token QR firmado
        String bodyIngreso = "{\"codigoCochera\":3,\"codigoQR\":\"" + qrToken + "\"}";
        HttpServletRequest reqIngreso = crearRequestPost("/reservas/ingreso", 99, RolesUsuario.ENCARGADO, bodyIngreso);
        StringWriter outIngreso = new StringWriter();
        HttpServletResponse resIngreso = crearResponse(outIngreso);

        servlet.doPost(reqIngreso, resIngreso);

        verify(resIngreso).setStatus(HttpServletResponse.SC_OK);
        assertEquals(EstadoReserva.EN_CURSO, reserva.getEstado());
        assertTrue(outIngreso.toString().contains("\"ok\":true"));
        assertTrue(outIngreso.toString().contains("\"barreraAbierta\":true"));

        // 2. POST /api/v1/encargado/reservas/salida (dentro de horario -> barrera abierta y FINALIZADA)
        String bodySalida = "{\"codigoCochera\":3,\"codigoQR\":\"" + qrToken + "\",\"esDefinitiva\":true}";
        HttpServletRequest reqSalida = crearRequestPost("/reservas/salida", 99, RolesUsuario.ENCARGADO, bodySalida);
        StringWriter outSalida = new StringWriter();
        HttpServletResponse resSalida = crearResponse(outSalida);

        servlet.doPost(reqSalida, resSalida);

        verify(resSalida).setStatus(HttpServletResponse.SC_OK);
        assertEquals(EstadoReserva.FINALIZADA, reserva.getEstado());
        assertTrue(outSalida.toString().contains("\"ok\":true"));
        assertTrue(outSalida.toString().contains("\"barreraAbierta\":true"));
    }

    @Test
    void encargadoApiServlet_salidaConExcedente_usaVehiculoYTipoVehiculoDetachedSinLazyException() throws Exception {
        LocalDateTime ahora = LocalDateTime.now(ZONA_AR).withSecond(0).withNano(0);
        // Venció hace 45 minutos (> 10 min de cortesía)
        Reserva reserva = construirReservaDetached(3, 11, EstadoReserva.EN_CURSO, ahora.minusHours(2), ahora.minusMinutes(45));
        String qrToken = QrTokenUtil.generarToken(reserva.getId());

        ReservaRepository reservaRepo = mock(ReservaRepository.class);
        when(reservaRepo.buscarPorClave(reserva.getId())).thenReturn(reserva);

        PrecioHistoricoTVRepository precioRepo = mock(PrecioHistoricoTVRepository.class);
        when(precioRepo.obtenerPrecioVigente(1)).thenReturn(new BigDecimal("2000.00"));

        PagoRepository pagoRepo = mock(PagoRepository.class);
        ReservaService reservaService = new ReservaService(
            reservaRepo,
            mock(LugarRepository.class),
            mock(VehiculoRepository.class),
            mock(UsuarioRepository.class),
            mock(TipoEstadiaRepository.class),
            precioRepo,
            mock(SuscripcionService.class),
            pagoRepo,
            mock(NotificacionService.class),
            mock(CocheraTipoEstadiaRepository.class)
        );

        Cochera cochera3 = new Cochera(3, "Cochera Centro", "Mitre 800", "3410000000");
        AsignacionCocheraService asignacionService = mock(AsignacionCocheraService.class);
        when(asignacionService.obtenerCocherasDeEncargado(99)).thenReturn(List.of(cochera3));

        EncargadoApiServlet servlet = new EncargadoApiServlet(
            asignacionService, mock(CocheraService.class), reservaService, mock(SuscripcionService.class)
        );

        String bodySalida = "{\"codigoCochera\":3,\"codigoQR\":\"" + qrToken + "\",\"esDefinitiva\":true}";
        HttpServletRequest reqSalida = crearRequestPost("/reservas/salida", 99, RolesUsuario.ENCARGADO, bodySalida);
        StringWriter outSalida = new StringWriter();
        HttpServletResponse resSalida = crearResponse(outSalida);

        servlet.doPost(reqSalida, resSalida);

        verify(resSalida).setStatus(HttpServletResponse.SC_OK);
        verify(pagoRepo).guardar(any(Pago.class));
        assertNotNull(reserva.getPagoSaldo());
        assertTrue(outSalida.toString().contains("\"barreraAbierta\":false"));
        assertTrue(outSalida.toString().contains("2000"));
    }

    @Test
    void encargadoApiServlet_ingresoReservaDeOtraCochera_devuelve403() throws Exception {
        LocalDateTime ahora = LocalDateTime.now(ZONA_AR).withSecond(0).withNano(0);
        // La reserva pertenece a cochera 7, pero el encargado opera sobre cochera 3
        Reserva reservaOtraCochera = construirReservaDetached(7, 22, EstadoReserva.PENDIENTE, ahora, ahora.plusHours(2));
        String qrToken = QrTokenUtil.generarToken(reservaOtraCochera.getId());

        ReservaRepository reservaRepo = mock(ReservaRepository.class);
        when(reservaRepo.buscarPorClave(reservaOtraCochera.getId())).thenReturn(reservaOtraCochera);

        ReservaService reservaService = new ReservaService(
            reservaRepo,
            mock(LugarRepository.class),
            mock(VehiculoRepository.class),
            mock(UsuarioRepository.class),
            mock(TipoEstadiaRepository.class),
            mock(PrecioHistoricoTVRepository.class),
            mock(SuscripcionService.class),
            mock(PagoRepository.class),
            mock(NotificacionService.class),
            mock(CocheraTipoEstadiaRepository.class)
        );

        Cochera cochera3 = new Cochera(3, "Cochera Centro", "Mitre 800", "3410000000");
        AsignacionCocheraService asignacionService = mock(AsignacionCocheraService.class);
        when(asignacionService.obtenerCocherasDeEncargado(99)).thenReturn(List.of(cochera3));

        EncargadoApiServlet servlet = new EncargadoApiServlet(
            asignacionService, mock(CocheraService.class), reservaService, mock(SuscripcionService.class)
        );

        String bodyIngreso = "{\"codigoCochera\":3,\"codigoQR\":\"" + qrToken + "\"}";
        HttpServletRequest reqIngreso = crearRequestPost("/reservas/ingreso", 99, RolesUsuario.ENCARGADO, bodyIngreso);
        StringWriter outIngreso = new StringWriter();
        HttpServletResponse resIngreso = crearResponse(outIngreso);

        servlet.doPost(reqIngreso, resIngreso);

        verify(resIngreso).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertEquals(EstadoReserva.PENDIENTE, reservaOtraCochera.getEstado());
    }

    private HttpServletRequest crearRequestPost(String pathInfo, int userId, RolesUsuario rol, String jsonBody) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getPathInfo()).thenReturn(pathInfo);
        when(req.getAttribute(JwtUtil.ATTR_USER_ID)).thenReturn(userId);
        when(req.getAttribute(JwtUtil.ATTR_ROL)).thenReturn(rol);
        when(req.getReader()).thenReturn(new BufferedReader(new StringReader(jsonBody)));
        return req;
    }

    private HttpServletResponse crearResponse(StringWriter out) throws Exception {
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(res.getWriter()).thenReturn(new PrintWriter(out, true));
        return res;
    }
}
