package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.repository.CocheraRepository;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoRepository;
import estacionamiento.repository.PrecioHistoricoTVRepository;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;

@ExtendWith(MockitoExtension.class)
class SecurityAccessControlTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private NotificacionService notificacionService;
    @Mock private ReservaRepository reservaRepository;
    @Mock private LugarRepository lugarRepository;
    @Mock private VehiculoRepository vehiculoRepository;
    @Mock private TipoEstadiaRepository tipoEstadiaRepository;
    @Mock private PrecioHistoricoTVRepository precioTVRepository;
    @Mock private SuscripcionService suscripcionService;
    @Mock private PagoRepository pagoRepository;
    @Mock private CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;
    @Mock private CocheraRepository cocheraRepository;
    @Mock private SuscripcionRepository suscripcionRepository;

    private Clock relojFijo;
    private UsuarioService usuarioService;
    private ReservaService reservaService;
    private LugarService lugarService;

    @BeforeEach
    void setUp() {
        Instant instante = LocalDateTime.of(2026, 6, 15, 10, 0)
                .atZone(ReservaService.ZONA_ARGENTINA)
                .toInstant();
        relojFijo = Clock.fixed(instante, ReservaService.ZONA_ARGENTINA);

        usuarioService = new UsuarioService(usuarioRepository, notificacionService);
        reservaService = new ReservaService(
            reservaRepository,
            lugarRepository,
            vehiculoRepository,
            usuarioRepository,
            tipoEstadiaRepository,
            precioTVRepository,
            suscripcionService,
            pagoRepository,
            notificacionService,
            cocheraTipoEstadiaRepository,
            relojFijo
        );
        lugarService = new LugarService(
            lugarRepository,
            cocheraRepository,
            cocheraTipoEstadiaRepository,
            suscripcionRepository
        );
    }

    private Usuario crearUsuario(int numero, String username, RolesUsuario rol) {
        Usuario u = new Usuario();
        u.setNumero(numero);
        u.setNombre("Nombre" + numero);
        u.setApellido("Apellido" + numero);
        u.setNombreUsuario(username);
        u.setMail(username + "@test.com");
        u.setDireccion("Calle Falsa " + numero);
        u.setNumeroTelefono("341500000" + numero);
        u.setContrasenia("$2a$10$abcdefghijklmnopqrstuv");
        u.setRol(rol);
        return u;
    }

    private Cochera crearCochera(int codigo, String nombre) {
        Cochera c = new Cochera();
        c.setCodigo(codigo);
        c.setNombre(nombre);
        c.setDireccion("Av. Test " + codigo);
        c.setDescripcion("Cochera " + codigo);
        return c;
    }

    private Lugar crearLugar(int codigo, Cochera cochera) {
        Lugar l = new Lugar();
        l.setCodigo(codigo);
        l.setNumeroPiso(1);
        l.setDescripcion("Box " + codigo);
        l.setCochera(cochera);
        return l;
    }

    // =========================================================================
    // SEC-01: Escalada de privilegios TRABAJADOR -> ADMIN y auto-baja ADMIN
    // =========================================================================

    @Test
    @DisplayName("1. SEC-01: TRABAJADOR intentando editar datos/contraseña de un ADMIN lanza SecurityException")
    void sec01_trabajadorNoPuedeEditarContraseniaNiDatosDeAdmin() {
        Usuario actorTrabajador = crearUsuario(2, "trabajador1", RolesUsuario.TRABAJADOR);
        Usuario objetivoAdmin = crearUsuario(1, "admin1", RolesUsuario.ADMIN);

        Usuario datosEditados = crearUsuario(1, "admin1", RolesUsuario.ADMIN);
        datosEditados.setContrasenia("nuevaClave123");

        when(usuarioRepository.buscarPorNumero(1)).thenReturn(objetivoAdmin);

        assertThrows(
            SecurityException.class,
            () -> usuarioService.actualizar(1, datosEditados, actorTrabajador)
        );
        verify(usuarioRepository, never()).actualizar(anyInt(), any());
    }

    @Test
    @DisplayName("2. SEC-01: TRABAJADOR intentando degradar rol de un ADMIN a CLIENTE lanza SecurityException")
    void sec01_trabajadorNoPuedeDegradarAdminACliente() {
        Usuario actorTrabajador = crearUsuario(2, "trabajador1", RolesUsuario.TRABAJADOR);
        Usuario objetivoAdmin = crearUsuario(1, "admin1", RolesUsuario.ADMIN);

        Usuario datosDegradacion = crearUsuario(1, "admin1", RolesUsuario.CLIENTE);
        datosDegradacion.setContrasenia(null);

        when(usuarioRepository.buscarPorNumero(1)).thenReturn(objetivoAdmin);

        assertThrows(
            SecurityException.class,
            () -> usuarioService.actualizar(1, datosDegradacion, actorTrabajador)
        );
        verify(usuarioRepository, never()).actualizar(anyInt(), any());
    }

    @Test
    @DisplayName("3. SEC-01: TRABAJADOR intentando dar de baja o reactivar a un ADMIN lanza SecurityException")
    void sec01_trabajadorNoPuedeDarDeBajaNiReactivarAdmin() {
        Usuario actorTrabajador = crearUsuario(2, "trabajador1", RolesUsuario.TRABAJADOR);
        Usuario objetivoAdmin = crearUsuario(1, "admin1", RolesUsuario.ADMIN);

        when(usuarioRepository.buscarPorNumero(1)).thenReturn(objetivoAdmin);

        assertThrows(
            SecurityException.class,
            () -> usuarioService.darDeBaja(1, actorTrabajador)
        );

        objetivoAdmin.setFechaBaja(LocalDate.of(2026, 6, 1));
        assertThrows(
            SecurityException.class,
            () -> usuarioService.darDeAltaPostBaja(1, actorTrabajador)
        );
        verify(usuarioRepository, never()).actualizar(anyInt(), any());
    }

    @Test
    @DisplayName("4. SEC-01: ADMIN intentando darse de baja a sí mismo lanza IllegalArgumentException")
    void sec01_adminNoPuedeDarseDeBajaASiMismo() {
        Usuario actorAdmin = crearUsuario(1, "admin1", RolesUsuario.ADMIN);
        when(usuarioRepository.buscarPorNumero(1)).thenReturn(actorAdmin);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> usuarioService.darDeBaja(1, actorAdmin)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("propia cuenta"));
        verify(usuarioRepository, never()).actualizar(anyInt(), any());
    }

    @Test
    @DisplayName("5. SEC-01: ADMIN puede dar de baja a otro usuario y editar datos correctamente")
    void sec01_adminPuedeGestionarOtrosUsuariosCorrectamente() throws Exception {
        Usuario actorAdmin = crearUsuario(1, "admin1", RolesUsuario.ADMIN);
        Usuario objetivoTrabajador = crearUsuario(2, "trabajador1", RolesUsuario.TRABAJADOR);

        when(usuarioRepository.buscarPorNumero(2)).thenReturn(objetivoTrabajador);

        usuarioService.darDeBaja(2, actorAdmin);
        verify(usuarioRepository).actualizar(2, objetivoTrabajador);
        assertNotNull(objetivoTrabajador.getFechaBaja());

        Usuario editado = crearUsuario(2, "trabajador1", RolesUsuario.ADMIN);
        editado.setContrasenia(null);
        when(usuarioRepository.buscarPorMail("trabajador1@test.com")).thenReturn(objetivoTrabajador);
        when(usuarioRepository.buscarPorNombreUsuario("trabajador1")).thenReturn(objetivoTrabajador);

        assertDoesNotThrow(() -> usuarioService.actualizar(2, editado, actorAdmin));
    }

    // =========================================================================
    // SEC-04: IDOR de patente ajena en ReservaService.generarReserva
    // =========================================================================

    @Test
    @DisplayName("6. SEC-04: generarReserva rechaza reservar usando un vehículo perteneciente a otro usuario")
    void sec04_generarReserva_vehiculoAjeno_lanzaExcepcionSinPersistir() {
        Usuario duenoReal = crearUsuario(99, "otroCliente", RolesUsuario.CLIENTE);
        TipoVehiculo tipoMoto = new TipoVehiculo();
        tipoMoto.setNumero(2);
        tipoMoto.setNombre("Moto");

        Vehiculo vehiculoAjeno = new Vehiculo("MOTO99", "Moto ajena", tipoMoto);
        vehiculoAjeno.setUsuario(duenoReal);

        TipoEstadia porHora = new TipoEstadia();
        porHora.setNumero(1);
        porHora.setDescripcion("Por Hora");

        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(porHora);
        when(vehiculoRepository.buscarPorPatente("MOTO99")).thenReturn(vehiculoAjeno);

        LocalDateTime desde = LocalDateTime.of(2026, 6, 16, 10, 0);
        LocalDateTime hasta = LocalDateTime.of(2026, 6, 16, 12, 0);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> reservaService.generarReserva("MOTO99", 10, 1, 1, desde, hasta)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("no pertenece a tu cuenta"));
        verify(reservaRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any(Pago.class));
    }

    @Test
    @DisplayName("7. SEC-04: generarReserva permite reservar cuando el vehículo pertenece al cliente autenticado")
    void sec04_generarReserva_vehiculoPropio_creaReservaCorrectamente() {
        Usuario cliente = crearUsuario(10, "cliente10", RolesUsuario.CLIENTE);
        TipoVehiculo tipoAuto = new TipoVehiculo();
        tipoAuto.setNumero(1);
        tipoAuto.setNombre("Auto");

        Vehiculo vehiculoPropio = new Vehiculo("AB123CD", "Sedan propio", tipoAuto);
        vehiculoPropio.setUsuario(cliente);

        TipoEstadia porHora = new TipoEstadia();
        porHora.setNumero(1);
        porHora.setDescripcion("Por Hora");

        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box = crearLugar(101, cochera);
        CocheraTipoEstadia cupo = new CocheraTipoEstadia(cochera, porHora, 5);

        LocalDateTime desde = LocalDateTime.of(2026, 6, 16, 10, 0);
        LocalDateTime hasta = LocalDateTime.of(2026, 6, 16, 11, 0);

        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(porHora);
        when(vehiculoRepository.buscarPorPatente("AB123CD")).thenReturn(vehiculoPropio);
        when(usuarioRepository.buscarPorNumero(10)).thenReturn(cliente);
        when(suscripcionService.obtenerActivaPorUsuario(10)).thenReturn(null);
        when(precioTVRepository.obtenerPrecioVigente(1)).thenReturn(new BigDecimal("1000.00"));
        when(cocheraTipoEstadiaRepository.buscarPorClave(1, 1)).thenReturn(cupo);
        when(reservaRepository.contarReservasSolapadasPorCocheraYTipoEstadia(1, 1, desde, hasta)).thenReturn(0L);
        when(lugarRepository.obtenerPrimerLugarLibre(1, desde, hasta)).thenReturn(box);

        Reserva creada = reservaService.generarReserva("AB123CD", 10, 1, 1, desde, hasta);

        assertNotNull(creada);
        assertEquals("AB123CD", creada.getVehiculo().getPatente());
        verify(reservaRepository).guardar(any(Reserva.class));
    }

    // =========================================================================
    // SEC-05: IDOR entre cocheras en LugarService y ReservaService
    // =========================================================================

    @Test
    @DisplayName("8. SEC-05: LugarService.darDeBajaLugarEnCochera rechaza baja de un box de otra cochera")
    void sec05_darDeBajaLugarEnCochera_lugarDeOtraCochera_lanzaSecurityException() {
        Cochera cocheraB = crearCochera(2, "Cochera Sur");
        Lugar boxDeCocheraB = crearLugar(201, cocheraB);

        when(lugarRepository.buscarPorClave(201)).thenReturn(boxDeCocheraB);

        assertThrows(
            SecurityException.class,
            () -> lugarService.darDeBajaLugarEnCochera(201, 1)
        );
        verify(lugarRepository, never()).darDeBajaLugar(anyInt());
    }

    @Test
    @DisplayName("9. SEC-05: LugarService.actualizarLugarEnCochera rechaza edición de un box de otra cochera")
    void sec05_actualizarLugarEnCochera_lugarDeOtraCochera_lanzaSecurityException() {
        Cochera cocheraA = crearCochera(1, "Cochera Centro");
        Cochera cocheraB = crearCochera(2, "Cochera Sur");
        Lugar boxDeCocheraB = crearLugar(202, cocheraB);
        Lugar datosNuevos = crearLugar(202, cocheraA);

        when(lugarRepository.buscarPorClave(202)).thenReturn(boxDeCocheraB);

        assertThrows(
            SecurityException.class,
            () -> lugarService.actualizarLugarEnCochera(202, datosNuevos, 1)
        );
        verify(lugarRepository, never()).actualizar(anyInt(), any());
    }

    @Test
    @DisplayName("10. SEC-05: ReservaService.validarReservaPerteneceACochera bloquea reserva ajena y autoriza propia")
    void sec05_validarReservaPerteneceACochera_bloqueaOtraCocheraYAutorizaPropia() {
        Cochera cocheraA = crearCochera(1, "Cochera Centro");
        Cochera cocheraB = crearCochera(2, "Cochera Sur");
        Lugar boxB = crearLugar(205, cocheraB);

        LocalDateTime desde = LocalDateTime.of(2026, 6, 15, 10, 0);
        ReservaId idReserva = new ReservaId("AA111BB", 10, 1, desde);
        Reserva reservaEnB = new Reserva();
        reservaEnB.setId(idReserva);
        reservaEnB.setEstado(EstadoReserva.PENDIENTE);
        reservaEnB.setLugar(boxB);

        when(reservaRepository.buscarPorClave(idReserva)).thenReturn(reservaEnB);

        // Encargado de Cochera A (1) no puede operar reserva de Cochera B (2)
        assertThrows(
            SecurityException.class,
            () -> reservaService.validarReservaPerteneceACochera(idReserva, cocheraA.getCodigo())
        );

        // Encargado de Cochera B (2) sí puede operarla
        assertDoesNotThrow(
            () -> reservaService.validarReservaPerteneceACochera(idReserva, cocheraB.getCodigo())
        );
    }
}
