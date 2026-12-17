package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.util.QrSignatureUtil;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.PrecioHistoricoTPId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.repository.CocheraRepository;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoRepository;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.PrecioHistoricoTVRepository;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.repository.memoria.LugarRepositoryMemoria;
import estacionamiento.repository.memoria.SuscripcionRepositoryMemoria;

@ExtendWith(MockitoExtension.class)
class MensualistaCupoServiceTest {

    @Mock private SuscripcionRepository suscripcionRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private TipoPlanRepository tipoPlanRepository;
    @Mock private PrecioHistoricoTPRepository precioRepository;
    @Mock private PagoSuscripcionRepository pagoRepository;
    @Mock private NotificacionService notificacionService;
    @Mock private CocheraRepository cocheraRepository;
    @Mock private LugarRepository lugarRepository;
    @Mock private VehiculoRepository vehiculoRepository;

    @Mock private CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;
    @Mock private TipoEstadiaRepository tipoEstadiaRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private PrecioHistoricoTVRepository precioTVRepository;
    @Mock private PagoRepository pagoReservaRepository;

    private Clock relojFijo;
    private SuscripcionService suscripcionService;

    @BeforeEach
    void setUp() {
        Instant instanteFijo = LocalDateTime.of(2026, 6, 15, 10, 0)
                .atZone(SuscripcionService.ZONA_ARGENTINA)
                .toInstant();
        relojFijo = Clock.fixed(instanteFijo, SuscripcionService.ZONA_ARGENTINA);

        suscripcionService = new SuscripcionService(
            suscripcionRepository,
            usuarioRepository,
            tipoPlanRepository,
            precioRepository,
            pagoRepository,
            notificacionService,
            relojFijo,
            cocheraRepository,
            lugarRepository,
            vehiculoRepository
        );
    }

    private Usuario crearUsuario(int numero, String nombre, String apellido) {
        Usuario u = new Usuario();
        u.setNumero(numero);
        u.setNombre(nombre);
        u.setApellido(apellido);
        u.setMail(nombre.toLowerCase() + "@test.com");
        u.setRol(RolesUsuario.CLIENTE);
        return u;
    }

    private TipoPlan crearPlan(int codigo, String nombre, boolean incluyeBoxMensual) {
        TipoPlan plan = new TipoPlan();
        plan.setCodigo(codigo);
        plan.setNombre(nombre);
        plan.setDetalle("Plan " + nombre);
        plan.setPorcentajeDescuento(incluyeBoxMensual ? 100 : 10);
        plan.setDiasAnticipacionMax(incluyeBoxMensual ? 30 : 7);
        plan.setReembolsoCancelacion24h(true);
        plan.setIncluyeBoxMensual(incluyeBoxMensual);
        return plan;
    }

    private PrecioHistoricoTP crearPrecio(TipoPlan plan, String monto) {
        PrecioHistoricoTP p = new PrecioHistoricoTP();
        p.setId(new PrecioHistoricoTPId(plan.getCodigo(), LocalDateTime.of(2026, 1, 1, 0, 0)));
        p.setTipoPlan(plan);
        p.setPrecio(new BigDecimal(monto));
        return p;
    }

    private Cochera crearCochera(int codigo, String nombre) {
        Cochera c = new Cochera();
        c.setCodigo(codigo);
        c.setNombre(nombre);
        c.setDireccion("Av. Principal " + codigo + "00");
        c.setCupoMensualistas(5);
        return c;
    }

    private Lugar crearLugar(int codigo, int piso, String descripcion, Cochera cochera) {
        Lugar l = new Lugar();
        l.setCodigo(codigo);
        l.setNumeroPiso(piso);
        l.setDescripcion(descripcion);
        l.setCochera(cochera);
        return l;
    }

    private Vehiculo crearVehiculo(String patente, Usuario dueno) {
        Vehiculo v = new Vehiculo();
        v.setPatente(patente);
        v.setDescripcion("Sedan");
        v.setUsuario(dueno);
        return v;
    }

    private Suscripcion crearSuscripcion(
            Usuario usuario,
            TipoPlan plan,
            LocalDateTime desde,
            LocalDateTime hasta,
            EstadoSuscripcion estado) {
        Suscripcion s = new Suscripcion(plan, usuario, desde, hasta);
        s.setEstado(estado);
        return s;
    }

    private PagoSuscripcion crearPago(
            Suscripcion suscripcion,
            String monto,
            LocalDateTime fechaEmision,
            EstadoPago estado) {
        return new PagoSuscripcion(
            suscripcion,
            fechaEmision,
            estado == EstadoPago.APROBADO ? fechaEmision : null,
            new BigDecimal(monto),
            TipoPago.MERCADO_PAGO,
            estado
        );
    }

    // -------------------------------------------------------------------------
    // 1. Contratación mensualista: asigna cochera y primer box libre
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("1. Contratar plan mensualista asigna automáticamente la cochera y primer box libre")
    void contratarMensualista_asignaCocheraYPrimerBoxDisponible() {
        Usuario cliente = crearUsuario(10, "Carlos", "Mensual");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cocheraCentro = crearCochera(1, "Cochera Centro");
        Lugar box101 = crearLugar(101, 0, "Techado PB", cocheraCentro);

        when(usuarioRepository.buscarPorNumero(10)).thenReturn(cliente);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);
        when(precioRepository.obtenerPrecioVigente(4)).thenReturn(crearPrecio(planMensual, "45000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(10)).thenReturn(null);
        when(cocheraRepository.buscarPorClave(1)).thenReturn(cocheraCentro);
        when(lugarRepository.obtenerPrimerLugarDisponibleParaMensualista(1)).thenReturn(box101);

        ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlan(10, 4, 1, null);

        assertEquals(ResultadoCambioPlanDTO.TipoOperacionPlan.ALTA_NUEVA, resultado.getTipoOperacion());
        assertEquals(new BigDecimal("45000.00"), resultado.getMontoCobrado());
        assertTrue(resultado.getMensaje().contains("#101"));

        ArgumentCaptor<Suscripcion> suscCaptor = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository).guardar(suscCaptor.capture());
        assertEquals(cocheraCentro, suscCaptor.getValue().getCocheraFija());
        assertEquals(box101, suscCaptor.getValue().getLugarFijo());
        assertEquals(EstadoSuscripcion.ACTIVA, suscCaptor.getValue().getEstado());
        verify(pagoRepository).guardar(any(PagoSuscripcion.class));
    }

    // -------------------------------------------------------------------------
    // 2. Contratación mensualista sin cochera o sin boxes libres -> error
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("2. Contratar plan mensualista sin cochera o sin boxes libres lanza excepción")
    void contratarMensualista_sinCocheraOSinBoxesLibres_lanzaExcepcion() {
        Usuario cliente = crearUsuario(11, "Laura", "SinBox");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cocheraLlena = crearCochera(2, "Cochera Sur");

        when(usuarioRepository.buscarPorNumero(11)).thenReturn(cliente);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);
        when(precioRepository.obtenerPrecioVigente(4)).thenReturn(crearPrecio(planMensual, "45000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(11)).thenReturn(null);

        // Caso A: sin cochera seleccionada
        IllegalArgumentException exSinCochera = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlan(11, 4, null, null)
        );
        assertTrue(exSinCochera.getMessage().toLowerCase().contains("cochera"));

        // Caso B: cochera válida pero sin boxes libres disponibles
        when(cocheraRepository.buscarPorClave(2)).thenReturn(cocheraLlena);
        when(lugarRepository.obtenerPrimerLugarDisponibleParaMensualista(2)).thenReturn(null);

        IllegalArgumentException exSinBoxes = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlan(11, 4, 2, null)
        );
        assertTrue(exSinBoxes.getMessage().toLowerCase().contains("no hay lugares físicos disponibles"));

        verify(suscripcionRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
    }

    // -------------------------------------------------------------------------
    // 3. Contratación mensualista con box específico ya asignado -> error
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("3. Contratar mensualista con box específico ya asignado a otro mensualista lanza excepción")
    void contratarMensualista_conBoxEspecificoYaAsignado_lanzaExcepcion() {
        Usuario cliente = crearUsuario(12, "Martín", "Oficina");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cocheraCentro = crearCochera(1, "Cochera Centro");
        Lugar boxOcupado = crearLugar(105, 1, "Piso 1 - Box 5", cocheraCentro);

        when(usuarioRepository.buscarPorNumero(12)).thenReturn(cliente);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);
        when(precioRepository.obtenerPrecioVigente(4)).thenReturn(crearPrecio(planMensual, "45000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(12)).thenReturn(null);
        when(cocheraRepository.buscarPorClave(1)).thenReturn(cocheraCentro);
        when(lugarRepository.buscarPorClave(105)).thenReturn(boxOcupado);
        when(suscripcionRepository.estaLugarAsignadoAMensualistaActivo(105)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlan(12, 4, 1, 105)
        );
        assertTrue(ex.getMessage().contains("Box #105"));
        verify(suscripcionRepository, never()).guardar(any());
    }

    // -------------------------------------------------------------------------
    // 4. Disponibilidad eventuales descuenta boxes de mensualistas (Memoria + ReservaService)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("4. Disponibilidad para reservas eventuales descuenta permanentemente boxes de mensualistas activos")
    void disponibilidadEventuales_descuentaBoxesAsignadosAMensualistas() {
        SuscripcionRepositoryMemoria suscRepoMem = new SuscripcionRepositoryMemoria();
        LugarRepositoryMemoria lugarRepoMem = new LugarRepositoryMemoria(suscRepoMem);

        Cochera cochera = crearCochera(1, "Cochera Central");
        Lugar box1 = crearLugar(1, 0, "PB Box 1", cochera);
        Lugar box2 = crearLugar(2, 0, "PB Box 2", cochera);
        Lugar box3 = crearLugar(3, 0, "PB Box 3", cochera);
        lugarRepoMem.guardar(box1);
        lugarRepoMem.guardar(box2);
        lugarRepoMem.guardar(box3);

        // Asignamos Box #1 a un mensualista ACTIVO
        Usuario mensualista = crearUsuario(20, "Sofía", "Fija");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Suscripcion suscActiva = crearSuscripcion(
            mensualista, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        suscActiva.setCocheraFija(cochera);
        suscActiva.setLugarFijo(box1);
        suscRepoMem.guardar(suscActiva);

        TipoEstadia porHora = new TipoEstadia();
        porHora.setNumero(1);
        porHora.setDescripcion("Por Hora");

        CocheraTipoEstadia cupoComercial = new CocheraTipoEstadia(cochera, porHora, 3);
        LocalDateTime desde = LocalDateTime.of(2026, 6, 16, 10, 0);
        LocalDateTime hasta = LocalDateTime.of(2026, 6, 16, 12, 0);

        when(cocheraTipoEstadiaRepository.buscarPorClave(1, 1)).thenReturn(cupoComercial);
        when(reservaRepository.contarReservasSolapadasPorCocheraYTipoEstadia(1, 1, desde, hasta)).thenReturn(0L);

        ReservaService reservaService = new ReservaService(
            reservaRepository, lugarRepoMem, vehiculoRepository, usuarioRepository,
            tipoEstadiaRepository, precioTVRepository, suscripcionService,
            pagoReservaRepository, notificacionService, cocheraTipoEstadiaRepository, relojFijo
        );

        long disponibles = reservaService.consultarDisponibilidad(1, 1, desde, hasta);
        Lugar primerLibre = lugarRepoMem.obtenerPrimerLugarLibre(1, desde, hasta);

        assertEquals(2L, disponibles, "De 3 boxes físicos, 1 es mensualista -> solo 2 disponibles para eventuales");
        assertNotNull(primerLibre);
        assertEquals(2, primerLibre.getCodigo(), "Nunca debe asignar el Box #1 perteneciente al mensualista");
        assertEquals(2L, lugarRepoMem.contarLugaresActivosDisponiblesParaEventuales(1));
    }

    // -------------------------------------------------------------------------
    // 5. Configurar cupos comerciales + cupo mensualistas valida contra lugares activos
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("5. CocheraService.configurarCuposPorCochera valida cuposEventuales + cupoMensualistas <= lugaresActivos y mínimo de mensualistas asignados")
    void configurarCuposCochera_validaContraLugaresLibresDeMensualistas() {
        Cochera cochera = crearCochera(1, "Cochera Norte");
        TipoEstadia tipoHora = new TipoEstadia();
        tipoHora.setNumero(1);
        tipoHora.setDescripcion("Por Hora");
        TipoEstadia tipoMedia = new TipoEstadia();
        tipoMedia.setNumero(2);
        tipoMedia.setDescripcion("Media Estadía");

        when(cocheraRepository.buscarPorClave(1)).thenReturn(cochera);
        when(lugarRepository.contarLugaresActivosPorCochera(1)).thenReturn(10L);
        when(lugarRepository.contarLugaresActivosDisponiblesParaEventuales(1)).thenReturn(7L); // 3 boxes ya asignados a mensualistas
        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(tipoHora);
        when(tipoEstadiaRepository.buscarPorNumero(2)).thenReturn(tipoMedia);

        CocheraService cocheraService = new CocheraService(
            cocheraRepository, cocheraTipoEstadiaRepository, lugarRepository, tipoEstadiaRepository
        );

        // Caso A: cupoMensualistas (2) < boxes ya asignados (3) -> debe rechazar
        Map<Integer, Integer> cuposBase = new LinkedHashMap<>();
        cuposBase.put(1, 4);
        cuposBase.put(2, 2);

        IllegalArgumentException exMinimo = assertThrows(
            IllegalArgumentException.class,
            () -> cocheraService.configurarCuposPorCochera(1, cuposBase, 2)
        );
        assertTrue(exMinimo.getMessage().contains("3"));

        // Caso B: cuposEventuales (7) + cupoMensualistas (4) = 11 > 10 lugares activos -> debe rechazar
        Map<Integer, Integer> cuposExcedidos = new LinkedHashMap<>();
        cuposExcedidos.put(1, 4);
        cuposExcedidos.put(2, 3);

        IllegalArgumentException exTotal = assertThrows(
            IllegalArgumentException.class,
            () -> cocheraService.configurarCuposPorCochera(1, cuposExcedidos, 4)
        );
        assertTrue(exTotal.getMessage().contains("10"));
        verify(cocheraTipoEstadiaRepository, never()).guardarConfiguracionCochera(eq(1), anyList());
        verify(cocheraRepository, never()).actualizarCupoMensualistas(eq(1), any(Integer.class));

        // Caso C: cuposEventuales (6) + cupoMensualistas (4) = 10 <= 10 lugares activos -> debe guardar
        Map<Integer, Integer> cuposValidos = new LinkedHashMap<>();
        cuposValidos.put(1, 4);
        cuposValidos.put(2, 2);

        cocheraService.configurarCuposPorCochera(1, cuposValidos, 4);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CocheraTipoEstadia>> cuposCaptor = ArgumentCaptor.forClass(List.class);
        verify(cocheraTipoEstadiaRepository).guardarConfiguracionCochera(eq(1), cuposCaptor.capture());
        verify(cocheraRepository).actualizarCupoMensualistas(1, 4);
        List<CocheraTipoEstadia> guardados = cuposCaptor.getValue();
        assertEquals(2, guardados.size());
        assertEquals(4, guardados.get(0).getCupo());
        assertEquals(2, guardados.get(1).getCupo());
    }

    // -------------------------------------------------------------------------
    // 6. Baja lógica de lugar bloqueada si pertenece a mensualista activo
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("6. LugarService.darDeBajaLugar bloquea la baja si el box está asignado a un mensualista activo")
    void darDeBajaLugar_bloqueaSiPerteneceAMensualistaActivo() {
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar boxFijo = crearLugar(101, 0, "Techado PB", cochera);

        when(lugarRepository.buscarPorClave(101)).thenReturn(boxFijo);
        when(suscripcionRepository.estaLugarAsignadoAMensualistaActivo(101)).thenReturn(true);

        LugarService lugarService = new LugarService(
            lugarRepository, cocheraRepository, cocheraTipoEstadiaRepository, suscripcionRepository
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> lugarService.darDeBajaLugar(101)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("mensualista"));
        verify(lugarRepository, never()).darDeBajaLugar(101);
    }

    // -------------------------------------------------------------------------
    // 7. Acceso barrera mensualista al día por QR -> abre en ingreso y salida
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("7. Acceso en barrera con QR SUSC|... y suscripción al día abre barrera para ingreso y salida")
    void accesoBarrera_mensualistaAlDiaPorQR_abreBarreraIngresoYSalida() {
        Usuario cliente = crearUsuario(10, "Elena", "AlDia");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box101 = crearLugar(101, 0, "PB Box 101", cochera);
        Vehiculo vehiculo = crearVehiculo("AB123CD", cliente);

        Suscripcion activa = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        activa.setCocheraFija(cochera);
        activa.setLugarFijo(box101);

        when(vehiculoRepository.buscarPorPatente("AB123CD")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(10)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(Collections.emptyList());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(Collections.emptyList());

        String qrFirmado = QrSignatureUtil.firmarQrMensualista(10, 4, "AB123CD");
        AccesoMensualistaDTO ingreso = suscripcionService.validarAccesoBarreraMensualista(
            qrFirmado, "INGRESO", 1
        );
        AccesoMensualistaDTO salida = suscripcionService.validarAccesoBarreraMensualista(
            qrFirmado, "SALIDA", 1
        );

        assertTrue(ingreso.isAutorizado());
        assertFalse(ingreso.isEnPeriodoDeGracia());
        assertEquals(101, ingreso.getCodigoLugarFijo());
        assertTrue(ingreso.getMensaje().contains("Ingreso libre autorizado"));

        assertTrue(salida.isAutorizado());
        assertFalse(salida.isEnPeriodoDeGracia());
        assertTrue(salida.getMensaje().contains("Salida libre autorizada"));
    }

    // -------------------------------------------------------------------------
    // 8. Acceso barrera mensualista en período de gracia (<= 5 días) -> abre con aviso
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("8. Acceso en barrera con factura pendiente dentro de los 5 días de gracia autoriza con aviso")
    void accesoBarrera_mensualistaEnPeriodoDeGracia5Dias_abreBarrera() {
        Usuario cliente = crearUsuario(10, "Pedro", "EnGracia");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box102 = crearLugar(102, 0, "PB Box 102", cochera);
        Vehiculo vehiculo = crearVehiculo("CD456EF", cliente);

        Suscripcion activa = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        activa.setCocheraFija(cochera);
        activa.setLugarFijo(box102);

        // Emitida hace 3 días (hoy es 15/06/2026 -> 12/06 + 5 = 17/06 -> dentro de gracia)
        PagoSuscripcion pagoPendienteReciente = crearPago(
            activa, "45000.00", LocalDateTime.of(2026, 6, 12, 0, 5), EstadoPago.PENDIENTE
        );

        when(vehiculoRepository.buscarPorPatente("CD456EF")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(10)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(Collections.emptyList());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoPendienteReciente));

        AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
            QrSignatureUtil.firmarQrMensualista(10, 4, "CD456EF"), "INGRESO", 1
        );

        assertTrue(acceso.isAutorizado());
        assertTrue(acceso.isEnPeriodoDeGracia());
        assertTrue(acceso.getMensaje().toLowerCase().contains("gracia"));
    }

    // -------------------------------------------------------------------------
    // 9. Acceso barrera por patente directa (sin QR) -> abre barrera
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("9. Acceso en barrera ingresando patente directa resuelve el mensualista y abre barrera")
    void accesoBarrera_mensualistaPorPatenteDirecta_abreBarrera() {
        Usuario cliente = crearUsuario(15, "Lucía", "Patente");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box103 = crearLugar(103, 1, "P1 Box 103", cochera);
        Vehiculo vehiculo = crearVehiculo("AE999ZZ", cliente);

        Suscripcion activa = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        activa.setCocheraFija(cochera);
        activa.setLugarFijo(box103);

        when(vehiculoRepository.buscarPorPatente("AE999ZZ")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(15)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(Collections.emptyList());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(Collections.emptyList());

        AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(
            "ae999zz", "INGRESO", null
        );

        assertTrue(acceso.isAutorizado());
        assertEquals("AE999ZZ", acceso.getPatente());
        assertEquals(103, acceso.getCodigoLugarFijo());
    }

    // -------------------------------------------------------------------------
    // 10. Acceso barrera con pago pendiente > 5 días -> deniega en tiempo real
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("10. Acceso en barrera con factura pendiente > 5 días deniega en tiempo real por morosidad")
    void accesoBarrera_mensualistaConPagoPendienteMayorA5Dias_deniegaEnTiempoReal() {
        Usuario cliente = crearUsuario(16, "Diego", "Moroso");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box104 = crearLugar(104, 1, "P1 Box 104", cochera);
        Vehiculo vehiculo = crearVehiculo("MM111AA", cliente);

        Suscripcion activa = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 5, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        activa.setCocheraFija(cochera);
        activa.setLugarFijo(box104);

        // Emitida hace 6 días (hoy es 15/06 -> 09/06 + 5 = 14/06 -> venció el plazo de gracia)
        PagoSuscripcion pagoVencidoEnGracia = crearPago(
            activa, "45000.00", LocalDateTime.of(2026, 6, 9, 0, 5), EstadoPago.PENDIENTE
        );

        when(vehiculoRepository.buscarPorPatente("MM111AA")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(16)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(Collections.emptyList());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoVencidoEnGracia));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.validarAccesoBarreraMensualista(
                QrSignatureUtil.firmarQrMensualista(16, 4, "MM111AA"), "INGRESO", 1
            )
        );
        assertTrue(ex.getMessage().toLowerCase().contains("período de gracia"));
    }

    // -------------------------------------------------------------------------
    // 11. Acceso barrera con suscripción VENCIDA -> deniega acceso
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("11. Acceso en barrera con suscripción en estado VENCIDA deniega acceso")
    void accesoBarrera_mensualistaConSuscripcionVencida_deniegaAcceso() {
        Usuario cliente = crearUsuario(17, "Ana", "Vencida");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Vehiculo vehiculo = crearVehiculo("VV222BB", cliente);

        Suscripcion vencida = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 5, 1, 0, 0),
            LocalDateTime.of(2026, 6, 1, 0, 0),
            EstadoSuscripcion.VENCIDA
        );

        when(vehiculoRepository.buscarPorPatente("VV222BB")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(17)).thenReturn(null);
        when(suscripcionRepository.buscarUltimaPorUsuario(17)).thenReturn(vencida);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.validarAccesoBarreraMensualista("VV222BB", "INGRESO", 1)
        );
        assertTrue(ex.getMessage().toUpperCase().contains("VENCIDA"));
    }

    // -------------------------------------------------------------------------
    // 12. Acceso barrera en una cochera distinta a la asignada -> deniega acceso
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("12. Mensualista intentando ingresar en otra cochera distinta a su cochera fija es rechazado")
    void accesoBarrera_mensualistaEnOtraCochera_deniegaAcceso() {
        Usuario cliente = crearUsuario(18, "Jorge", "OtraSede");
        TipoPlan planMensual = crearPlan(4, "Mensualista", true);
        Cochera cocheraCentro = crearCochera(1, "Cochera Centro");
        Lugar box101 = crearLugar(101, 0, "PB Box 101", cocheraCentro);
        Vehiculo vehiculo = crearVehiculo("OT333CC", cliente);

        Suscripcion activa = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        activa.setCocheraFija(cocheraCentro);
        activa.setLugarFijo(box101);

        when(vehiculoRepository.buscarPorPatente("OT333CC")).thenReturn(vehiculo);
        when(suscripcionRepository.buscarActivaPorUsuario(18)).thenReturn(activa);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.validarAccesoBarreraMensualista("OT333CC", "INGRESO", 2)
        );
        assertTrue(ex.getMessage().contains("Cochera Centro"));
    }

    // -------------------------------------------------------------------------
    // 13. Batch Pasada 3: mora en mensualista pasa a VENCIDA y libera el box fijo
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("13. Batch diario (Pasada 3): mensualista moroso (> 5 días) pasa a VENCIDA y libera su box fijo automáticamente")
    void batchPasada3_moraMensualista_pasaAVencidaYLiberaBoxFijoAutomaticamente() {
        Usuario cliente = crearUsuario(30, "Roberto", "Moroso");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box200 = crearLugar(200, 2, "P2 Box 200", cochera);

        Suscripcion mensualista = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 5, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        mensualista.setCocheraFija(cochera);
        mensualista.setLugarFijo(box200);

        PagoSuscripcion facturaVencida = crearPago(
            mensualista, "45000.00", LocalDateTime.of(2026, 6, 8, 0, 5), EstadoPago.PENDIENTE
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(mensualista))
            .thenReturn(Collections.emptyList())
            .thenReturn(Collections.emptyList());
        when(pagoRepository.buscarPorSuscripcionYEstado(mensualista.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(facturaVencida));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(EstadoSuscripcion.VENCIDA, mensualista.getEstado());
        assertEquals(EstadoPago.VENCIDO, facturaVencida.getEstado());
        assertNull(mensualista.getLugarFijo(), "El box fijo debe quedar liberado (null) al pasar a VENCIDA");
        verify(suscripcionRepository).actualizar(mensualista);
        verify(pagoRepository).actualizar(facturaVencida);
        verify(notificacionService).enviarAvisoSuscripcionVencida(mensualista, facturaVencida);
    }

    // -------------------------------------------------------------------------
    // 14. Batch Pasada 2: downgrade de mensualista a plan sin box libera el box fijo
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("14. Batch diario (Pasada 2): downgrade desde mensualista a plan estándar libera el box fijo")
    void batchPasada2_downgradeDesdeMensualistaAPlanSinBox_liberaBoxFijo() {
        Usuario cliente = crearUsuario(31, "Valeria", "Downgrade");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        TipoPlan planBasico = crearPlan(1, "Básico", false);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box201 = crearLugar(201, 2, "P2 Box 201", cochera);

        // Ciclo vence hoy (15/06/2026) con downgrade programado a Básico
        Suscripcion mensualista = crearSuscripcion(
            cliente, planMensual,
            LocalDateTime.of(2026, 5, 16, 0, 0),
            LocalDateTime.of(2026, 6, 15, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        mensualista.setCocheraFija(cochera);
        mensualista.setLugarFijo(box201);
        mensualista.setTipoPlanSiguiente(planBasico);

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(Collections.emptyList()) // Pasada 1: sin mora
            .thenReturn(List.of(mensualista))    // Pasada 2: renovación + downgrade
            .thenReturn(Collections.emptyList()); // Pasada 3: sin aviso preventivo
        when(pagoRepository.buscarPorSuscripcionYEstado(mensualista.getId(), EstadoPago.PENDIENTE))
            .thenReturn(Collections.emptyList());
        when(pagoRepository.existeComprobanteEmitidoDesde(eq(mensualista.getId()), any(LocalDateTime.class)))
            .thenReturn(false);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(planBasico, "10000.00"));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getSuscripcionesRenovadas());
        assertEquals(EstadoSuscripcion.CANCELADA, mensualista.getEstado());
        assertNull(mensualista.getLugarFijo(), "La suscripción mensualista cerrada debe liberar su box fijo");

        ArgumentCaptor<Suscripcion> nuevaSuscCaptor = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository).guardar(nuevaSuscCaptor.capture());
        Suscripcion nueva = nuevaSuscCaptor.getValue();
        assertEquals(planBasico, nueva.getTipoPlan());
        assertEquals(EstadoSuscripcion.ACTIVA, nueva.getEstado());
        assertNull(nueva.getCocheraFija(), "El nuevo plan estándar no debe heredar cochera fija");
        assertNull(nueva.getLugarFijo(), "El nuevo plan estándar no debe heredar box fijo");

        ArgumentCaptor<PagoSuscripcion> pagoCaptor = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository).guardar(pagoCaptor.capture());
        assertEquals(new BigDecimal("10000.00"), pagoCaptor.getValue().getMonto());
    }

    // -------------------------------------------------------------------------
    // 15. CLIENTE no puede auto-contratar un plan mensualista (bloqueo POST)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("15. Cliente intentando auto-contratar un plan mensualista por POST es bloqueado (alta presencial)")
    void clienteAutogestion_intentoContratarPlanMensualista_bloqueado() {
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.contratarOCambiarPlanCliente(10, 4)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("presencial"));
        verify(suscripcionRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
    }

    // -------------------------------------------------------------------------
    // 16. TRABAJADOR municipal no puede asignar planes mensualistas con box fijo
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("16. Trabajador municipal intentando asignar un plan mensualista con box fijo es rechazado")
    void operadorTrabajador_intentoAsignarPlanMensualista_bloqueado() {
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlanPorOperador(10, 4, 1, 101, RolesUsuario.TRABAJADOR)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("permiso denegado"));
        verify(suscripcionRepository, never()).guardar(any());
    }

    // -------------------------------------------------------------------------
    // 17. ENCARGADO debe seleccionar box específico y puede dar alta presencial
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("17. Encargado exige box físico específico y puede completar el alta presencial del mensualista")
    void operadorEncargado_exigeBoxEspecificoYCompletaAltaPresencial() {
        Usuario cliente = crearUsuario(40, "Marcos", "Presencial");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        Lugar box108 = crearLugar(108, 0, "Techado PB", cochera);

        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);

        // Sin box específico -> error
        IllegalArgumentException exSinBox = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlanPorOperador(40, 4, 1, null, RolesUsuario.ENCARGADO)
        );
        assertTrue(exSinBox.getMessage().toLowerCase().contains("box físico específico"));

        // Con box específico disponible -> éxito
        when(usuarioRepository.buscarPorNumero(40)).thenReturn(cliente);
        when(precioRepository.obtenerPrecioVigente(4)).thenReturn(crearPrecio(planMensual, "45000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(40)).thenReturn(null);
        when(cocheraRepository.buscarPorClave(1)).thenReturn(cochera);
        when(suscripcionRepository.obtenerMensualistasActivosPorCochera(1)).thenReturn(Collections.emptyList());
        when(lugarRepository.buscarPorClave(108)).thenReturn(box108);
        when(suscripcionRepository.estaLugarAsignadoAMensualistaActivo(108)).thenReturn(false);
        when(lugarRepository.tieneReservasActivasPorLugar(108)).thenReturn(false);

        ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlanPorOperador(
            40, 4, 1, 108, RolesUsuario.ENCARGADO
        );
        assertEquals(ResultadoCambioPlanDTO.TipoOperacionPlan.ALTA_NUEVA, resultado.getTipoOperacion());
        assertTrue(resultado.getMensaje().contains("#108"));
        verify(suscripcionRepository).guardar(any(Suscripcion.class));
    }

    // -------------------------------------------------------------------------
    // 18. Tope cupoMensualistas agotado en la cochera bloquea nuevas altas
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("18. Alta mensualista es rechazada cuando se alcanzó el cupoMensualistas configurado en la cochera")
    void contratarMensualista_cupoMensualistasCocheraAgotado_lanzaExcepcion() {
        Usuario clienteNuevo = crearUsuario(41, "Sofía", "SinCupo");
        Usuario otroMensualista = crearUsuario(42, "Juan", "Previo");
        TipoPlan planMensual = crearPlan(4, "Mensualista Box Fijo", true);
        Cochera cochera = crearCochera(1, "Cochera Centro");
        cochera.setCupoMensualistas(1);
        Lugar boxExistente = crearLugar(101, 0, "Box 101", cochera);

        Suscripcion existente = crearSuscripcion(
            otroMensualista, planMensual,
            LocalDateTime.of(2026, 6, 1, 0, 0),
            LocalDateTime.of(2026, 7, 1, 0, 0),
            EstadoSuscripcion.ACTIVA
        );
        existente.setCocheraFija(cochera);
        existente.setLugarFijo(boxExistente);

        when(usuarioRepository.buscarPorNumero(41)).thenReturn(clienteNuevo);
        when(tipoPlanRepository.buscarPorClave(4)).thenReturn(planMensual);
        when(precioRepository.obtenerPrecioVigente(4)).thenReturn(crearPrecio(planMensual, "45000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(41)).thenReturn(null);
        when(cocheraRepository.buscarPorClave(1)).thenReturn(cochera);
        when(suscripcionRepository.obtenerMensualistasActivosPorCochera(1)).thenReturn(List.of(existente));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> suscripcionService.cambiarOContratarPlanPorOperador(41, 4, 1, 102, RolesUsuario.ADMIN)
        );
        assertTrue(ex.getMessage().toLowerCase().contains("cupo disponible para nuevos mensualistas"));
        verify(suscripcionRepository, never()).guardar(any());
    }
}
