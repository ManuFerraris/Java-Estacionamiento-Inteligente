package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.PrecioHistoricoTP;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.ResultadoBatchSuscripcionesDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO.TipoOperacionPlan;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class SuscripcionCambioPlanTest {

    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalDateTime AHORA_FIJO = LocalDateTime.of(2026, 5, 20, 12, 0, 0);
    private static final LocalDate HOY = AHORA_FIJO.toLocalDate();

    @Mock
    private SuscripcionRepository suscripcionRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private TipoPlanRepository tipoPlanRepository;
    @Mock
    private PrecioHistoricoTPRepository precioRepository;
    @Mock
    private PagoSuscripcionRepository pagoRepository;
    @Mock
    private NotificacionService notificacionService;

    private SuscripcionService suscripcionService;

    @BeforeEach
    void setUp() {
        Clock clockFijo = Clock.fixed(AHORA_FIJO.atZone(ZONA_AR).toInstant(), ZONA_AR);
        this.suscripcionService = new SuscripcionService(
            suscripcionRepository,
            usuarioRepository,
            tipoPlanRepository,
            precioRepository,
            pagoRepository,
            notificacionService,
            clockFijo
        );
    }

    private Usuario crearUsuario(int numero) {
        Usuario u = new Usuario();
        u.setNumero(numero);
        u.setNombre("Cliente" + numero);
        u.setApellido("Test");
        u.setMail("cliente" + numero + "@test.com");
        return u;
    }

    private TipoPlan crearPlan(int codigo, String nombre, LocalDate fechaBaja) {
        return new TipoPlan(codigo, nombre, "Detalle " + nombre, fechaBaja);
    }

    private PrecioHistoricoTP crearPrecio(TipoPlan plan, String monto) {
        return new PrecioHistoricoTP(plan, AHORA_FIJO.minusDays(40), new BigDecimal(monto));
    }

    private Suscripcion crearSuscripcionActiva(Usuario usuario, TipoPlan plan, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
        Suscripcion s = new Suscripcion(plan, usuario, fechaDesde, fechaHasta);
        s.setEstado(EstadoSuscripcion.ACTIVA);
        return s;
    }

    // -------------------------------------------------------------------------
    // TESTS DE UPGRADE Y PRORRATEO CON BIGDECIMAL
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("1. Upgrade al inicio del ciclo (30 días restantes): cobra el 100% de la diferencia")
    void upgrade_inicioDeCiclo30Dias_cobraDiferenciaCompleta() {
        Usuario usuario = crearUsuario(1);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        LocalDateTime fechaHastaOriginal = AHORA_FIJO.plusDays(30);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO, fechaHastaOriginal);

        when(usuarioRepository.buscarPorNumero(1)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(1)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(1, 2);

        assertEquals(TipoOperacionPlan.UPGRADE_INMEDIATO, res.getTipoOperacion());
        assertEquals(new BigDecimal("15000.00"), res.getMontoCobrado());
        assertEquals(30L, res.getDiasRestantes());

        ArgumentCaptor<PagoSuscripcion> captorPago = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository, times(1)).guardar(captorPago.capture());
        assertEquals(new BigDecimal("15000.00"), captorPago.getValue().getMonto());
        assertEquals(EstadoPago.PENDIENTE, captorPago.getValue().getEstado());
    }

    @Test
    @DisplayName("2. Upgrade a mitad de ciclo (15 días restantes): prorratea exactamente el 50% de la diferencia")
    void upgrade_mitadDeCiclo15Dias_prorrateaExactamente50Porciento() {
        Usuario usuario = crearUsuario(2);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        LocalDateTime fechaHastaOriginal = AHORA_FIJO.plusDays(15);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO.minusDays(15), fechaHastaOriginal);

        when(usuarioRepository.buscarPorNumero(2)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(2)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(2, 2);

        assertEquals(TipoOperacionPlan.UPGRADE_INMEDIATO, res.getTipoOperacion());
        assertEquals(new BigDecimal("7500.00"), res.getMontoCobrado());
        assertEquals(15L, res.getDiasRestantes());

        ArgumentCaptor<PagoSuscripcion> captorPago = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository, times(1)).guardar(captorPago.capture());
        assertEquals(new BigDecimal("7500.00"), captorPago.getValue().getMonto());
        assertEquals(TipoPago.A_DEFINIR, captorPago.getValue().getTipoPago());
    }

    @Test
    @DisplayName("3. Prorrateo con división periódica: redondea exactamente con BigDecimal HALF_UP a 2 decimales")
    void upgrade_divisionPeriodica_redondeaBigDecimalHalfUpDosDecimales() {
        BigDecimal monto1Dia = suscripcionService.calcularMontoProrrateado(
            new BigDecimal("10000.00"), new BigDecimal("20000.00"), 1L
        );
        BigDecimal monto2Dias = suscripcionService.calcularMontoProrrateado(
            new BigDecimal("10000.00"), new BigDecimal("20000.00"), 2L
        );
        BigDecimal monto7Dias = suscripcionService.calcularMontoProrrateado(
            new BigDecimal("12500.00"), new BigDecimal("20000.00"), 7L
        );

        assertEquals(new BigDecimal("333.33"), monto1Dia);
        assertEquals(2, monto1Dia.scale());
        assertEquals(new BigDecimal("666.67"), monto2Dias);
        assertEquals(2, monto2Dias.scale());
        assertEquals(new BigDecimal("1750.00"), monto7Dias);
        assertEquals(2, monto7Dias.scale());
    }

    @Test
    @DisplayName("4. Upgrade el último día del ciclo (0 días restantes): no emite factura de $0.00 y conserva fechaHasta")
    void upgrade_ultimoDiaCiclo0DiasRestantes_noEmiteFacturaCeroYConservaFechaHasta() {
        Usuario usuario = crearUsuario(4);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        LocalDateTime fechaHastaHoy = LocalDateTime.of(2026, 5, 20, 23, 59, 0);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, fechaHastaHoy.minusDays(30), fechaHastaHoy);

        when(usuarioRepository.buscarPorNumero(4)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(4)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(4, 2);

        assertEquals(TipoOperacionPlan.UPGRADE_INMEDIATO, res.getTipoOperacion());
        assertEquals(new BigDecimal("0.00"), res.getMontoCobrado());
        assertEquals(0L, res.getDiasRestantes());

        verify(pagoRepository, never()).guardar(any());

        ArgumentCaptor<Suscripcion> captorNueva = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository, times(1)).guardar(captorNueva.capture());
        assertEquals(fechaHastaHoy, captorNueva.getValue().getFechaHasta());
        assertEquals(EstadoSuscripcion.ACTIVA, captorNueva.getValue().getEstado());
    }

    @Test
    @DisplayName("5. Upgrade cierra suscripción anterior limpiando downgrade previo y conserva fechaHasta original en la nueva")
    void upgrade_cierraAnteriorLimpiaDowngradeYConservaFechaFinOriginal() {
        Usuario usuario = crearUsuario(5);
        TipoPlan basico = crearPlan(1, "BASICO", null);
        TipoPlan medium = crearPlan(2, "MEDIUM", null);
        TipoPlan premium = crearPlan(3, "PREMIUM", null);
        LocalDateTime fechaHastaOriginal = AHORA_FIJO.plusDays(10);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO.minusDays(20), fechaHastaOriginal);
        activa.setTipoPlanSiguiente(basico); // tenía un downgrade programado previo

        when(usuarioRepository.buscarPorNumero(5)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(3)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(3)).thenReturn(crearPrecio(premium, "30000.00"));
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(medium, "15000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(5)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        suscripcionService.cambiarOContratarPlan(5, 3);

        // Anterior cerrada sin mutar su PK compuesta ni borrar historial
        assertEquals(EstadoSuscripcion.CANCELADA, activa.getEstado());
        assertEquals(AHORA_FIJO, activa.getFechaHasta());
        assertNull(activa.getTipoPlanSiguiente());
        assertEquals(2, activa.getId().getCodigo());
        verify(suscripcionRepository, times(1)).actualizar(activa);

        // Nueva suscripción creada con el nuevo código de plan y fechaHasta original preservada
        ArgumentCaptor<Suscripcion> captorNueva = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository, times(1)).guardar(captorNueva.capture());
        Suscripcion nueva = captorNueva.getValue();
        assertEquals(3, nueva.getId().getCodigo());
        assertEquals(EstadoSuscripcion.ACTIVA, nueva.getEstado());
        assertEquals(fechaHastaOriginal, nueva.getFechaHasta());
        assertNull(nueva.getTipoPlanSiguiente());

        verify(notificacionService, times(1)).enviarAvisoUpgradeSuscripcion(
            eq(nueva), eq("MEDIUM"), eq(new BigDecimal("5000.00")), eq(10L)
        );
    }

    @Test
    @DisplayName("6. Upgrade bloqueado si existe una factura PENDIENTE en el ciclo actual")
    void upgrade_bloqueadoSiTieneFacturaPendiente() {
        Usuario usuario = crearUsuario(6);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO.minusDays(5), AHORA_FIJO.plusDays(25));
        PagoSuscripcion pendiente = new PagoSuscripcion(
            10, activa, AHORA_FIJO.minusDays(5), null,
            new BigDecimal("10000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );

        when(usuarioRepository.buscarPorNumero(6)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(6)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pendiente));

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(6, 2));

        assertEquals(EstadoSuscripcion.ACTIVA, activa.getEstado());
        verify(suscripcionRepository, never()).guardar(any());
        verify(suscripcionRepository, never()).actualizar(any());
        verify(pagoRepository, never()).guardar(any());
        verifyNoInteractions(notificacionService);
    }

    @Test
    @DisplayName("7. Upgrade bloqueado si existe un comprobante VENCIDO impago")
    void upgrade_bloqueadoSiTieneFacturaVencida() {
        Usuario usuario = crearUsuario(7);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO.minusDays(10), AHORA_FIJO.plusDays(20));
        PagoSuscripcion vencido = new PagoSuscripcion(
            11, activa, AHORA_FIJO.minusDays(10), null,
            new BigDecimal("10000.00"), TipoPago.A_DEFINIR, EstadoPago.VENCIDO
        );

        when(usuarioRepository.buscarPorNumero(7)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(7)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO))
            .thenReturn(List.of(vencido));

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(7, 2));

        verify(suscripcionRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
        verifyNoInteractions(notificacionService);
    }

    // -------------------------------------------------------------------------
    // TESTS DE DOWNGRADE DIFERIDO, CANCELACIÓN Y EJECUCIÓN EN BATCH
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("8. Downgrade programa tipoPlanSiguiente sin emitir factura ni cortar beneficios actuales")
    void downgrade_programaPlanSiguienteSinEmitirFacturaNiCortarBeneficios() {
        Usuario usuario = crearUsuario(8);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        LocalDateTime fechaHastaOriginal = AHORA_FIJO.plusDays(12);
        Suscripcion activa = crearSuscripcionActiva(usuario, premium, AHORA_FIJO.minusDays(18), fechaHastaOriginal);

        when(usuarioRepository.buscarPorNumero(8)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(1)).thenReturn(medium);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(8)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(8, 1);

        assertEquals(TipoOperacionPlan.DOWNGRADE_PROGRAMADO, res.getTipoOperacion());
        assertEquals(new BigDecimal("0.00"), res.getMontoCobrado());
        assertEquals(fechaHastaOriginal.toLocalDate(), res.getFechaEfectiva());
        assertEquals(EstadoSuscripcion.ACTIVA, activa.getEstado());
        assertEquals(fechaHastaOriginal, activa.getFechaHasta());
        assertEquals(medium, activa.getTipoPlanSiguiente());

        verify(suscripcionRepository, times(1)).actualizar(activa);
        verify(suscripcionRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
        verify(notificacionService, times(1)).enviarAvisoDowngradeProgramado(activa, medium);
    }

    @Test
    @DisplayName("9. Downgrade bloqueado si ya está programado el mismo plan destino")
    void downgrade_bloqueadoSiYaExisteMismoPlanProgramado() {
        Usuario usuario = crearUsuario(9);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, premium, AHORA_FIJO.minusDays(10), AHORA_FIJO.plusDays(20));
        activa.setTipoPlanSiguiente(medium);

        when(usuarioRepository.buscarPorNumero(9)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(1)).thenReturn(medium);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(9)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(9, 1));

        verify(suscripcionRepository, never()).actualizar(any());
        verifyNoInteractions(notificacionService);
    }

    @Test
    @DisplayName("10. Downgrade bloqueado si existe una factura PENDIENTE en el ciclo actual")
    void downgrade_bloqueadoSiTieneFacturaPendiente() {
        Usuario usuario = crearUsuario(10);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, premium, AHORA_FIJO.minusDays(2), AHORA_FIJO.plusDays(28));
        PagoSuscripcion pendiente = new PagoSuscripcion(
            12, activa, AHORA_FIJO.minusDays(2), null,
            new BigDecimal("25000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );

        when(usuarioRepository.buscarPorNumero(10)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(1)).thenReturn(medium);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(10)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pendiente));

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(10, 1));

        assertNull(activa.getTipoPlanSiguiente());
        verify(suscripcionRepository, never()).actualizar(any());
        verifyNoInteractions(notificacionService);
    }

    @Test
    @DisplayName("11. Cancelar downgrade programado limpia tipoPlanSiguiente y persiste")
    void cancelarDowngradeProgramado_limpiaTipoPlanSiguiente() {
        Usuario usuario = crearUsuario(11);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, premium, AHORA_FIJO.minusDays(10), AHORA_FIJO.plusDays(20));
        activa.setTipoPlanSiguiente(medium);

        when(suscripcionRepository.buscarActivaPorUsuario(11)).thenReturn(activa);

        suscripcionService.cancelarDowngradeProgramado(11);

        assertNull(activa.getTipoPlanSiguiente());
        verify(suscripcionRepository, times(1)).actualizar(activa);
    }

    @Test
    @DisplayName("12. Cancelar downgrade programado lanza excepción si no hay cambio pendiente")
    void cancelarDowngradeProgramado_lanzaExcepcionSiNoHayCambioProgramado() {
        Usuario usuario = crearUsuario(12);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        Suscripcion activa = crearSuscripcionActiva(usuario, premium, AHORA_FIJO.minusDays(10), AHORA_FIJO.plusDays(20));

        when(suscripcionRepository.buscarActivaPorUsuario(12)).thenReturn(activa);

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cancelarDowngradeProgramado(12));
        verify(suscripcionRepository, never()).actualizar(any());
    }

    @Test
    @DisplayName("13. Batch Pasada 2 con downgrade programado: transiciona al plan destino, factura su tarifa y es idempotente")
    void batchPasada2_conDowngradeProgramado_transicionaAlNuevoPlanYFacturaPrecioNuevo() {
        Usuario usuario = crearUsuario(13);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        LocalDateTime vencimientoHoy = LocalDateTime.of(2026, 5, 20, 10, 0, 0);
        Suscripcion activaConDowngrade = crearSuscripcionActiva(
            usuario, premium, vencimientoHoy.minusDays(30), vencimientoHoy
        );
        activaConDowngrade.setTipoPlanSiguiente(medium);

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(activaConDowngrade));
        when(pagoRepository.buscarPorSuscripcionYEstado(activaConDowngrade.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());
        when(pagoRepository.existeComprobanteEmitidoDesde(activaConDowngrade.getId(), HOY.atStartOfDay()))
            .thenReturn(false);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));

        // 1ra ejecución: aplica el downgrade programado
        ResultadoBatchSuscripcionesDTO corrida1 = suscripcionService.ejecutarProcesoBatchDiario();
        // 2da ejecución mismo día: la anterior ya quedó CANCELADA -> idempotente
        ResultadoBatchSuscripcionesDTO corrida2 = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, corrida1.getSuscripcionesRenovadas());
        assertEquals(0, corrida1.getErrores());
        assertEquals(0, corrida2.getSuscripcionesRenovadas());

        // Suscripción anterior cerrada y tipoPlanSiguiente limpiado
        assertEquals(EstadoSuscripcion.CANCELADA, activaConDowngrade.getEstado());
        assertNull(activaConDowngrade.getTipoPlanSiguiente());
        verify(suscripcionRepository, times(1)).actualizar(activaConDowngrade);

        // Nueva suscripción creada con plan MEDIUM por 30 días
        ArgumentCaptor<Suscripcion> captorNueva = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository, times(1)).guardar(captorNueva.capture());
        Suscripcion nueva = captorNueva.getValue();
        assertEquals(1, nueva.getId().getCodigo());
        assertEquals(EstadoSuscripcion.ACTIVA, nueva.getEstado());
        assertEquals(vencimientoHoy.plusDays(30), nueva.getFechaHasta());
        assertNull(nueva.getTipoPlanSiguiente());

        // Nuevo comprobante emitido con precio del plan MEDIUM
        ArgumentCaptor<PagoSuscripcion> captorPago = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository, times(1)).guardar(captorPago.capture());
        assertEquals(new BigDecimal("10000.00"), captorPago.getValue().getMonto());
        assertEquals(EstadoPago.PENDIENTE, captorPago.getValue().getEstado());
        assertEquals(nueva, captorPago.getValue().getSuscripcion());

        verify(notificacionService, times(1)).enviarAvisoNuevaFacturaSuscripcion(eq(nueva), eq(captorPago.getValue()));
    }

    // -------------------------------------------------------------------------
    // CAMBIO LATERAL, VALIDACIONES Y ALTA NUEVA
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("14. Cambio lateral (igual tarifa vigente): aplica de inmediato conservando fechaHasta sin factura de $0.00")
    void cambioLateralMismoPrecio_cambiaSinEmitirFacturaExtra() {
        Usuario usuario = crearUsuario(14);
        TipoPlan planA = crearPlan(1, "MEDIUM_A", null);
        TipoPlan planB = crearPlan(2, "MEDIUM_B", null);
        LocalDateTime fechaHastaOriginal = AHORA_FIJO.plusDays(14);
        Suscripcion activa = crearSuscripcionActiva(usuario, planA, AHORA_FIJO.minusDays(16), fechaHastaOriginal);

        when(usuarioRepository.buscarPorNumero(14)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(planB);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(planB, "12000.00"));
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(planA, "12000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(14)).thenReturn(activa);
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.PENDIENTE)).thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(activa.getId(), EstadoPago.VENCIDO)).thenReturn(List.of());

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(14, 2);

        assertEquals(TipoOperacionPlan.CAMBIO_LATERAL, res.getTipoOperacion());
        assertEquals(new BigDecimal("0.00"), res.getMontoCobrado());
        assertEquals(EstadoSuscripcion.CANCELADA, activa.getEstado());
        verify(pagoRepository, never()).guardar(any());

        ArgumentCaptor<Suscripcion> captorNueva = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository, times(1)).guardar(captorNueva.capture());
        assertEquals(fechaHastaOriginal, captorNueva.getValue().getFechaHasta());
        assertEquals(2, captorNueva.getValue().getId().getCodigo());
    }

    @Test
    @DisplayName("15. Validaciones: rechaza seleccionar el mismo plan activo o un plan dado de baja")
    void cambiarPlan_mismoPlanActivoOPlanDadoDeBaja_lanzaExcepcion() {
        Usuario usuario = crearUsuario(15);
        TipoPlan medium = crearPlan(1, "MEDIUM", null);
        TipoPlan planBaja = crearPlan(9, "OBSOLETO", HOY.minusDays(1));
        Suscripcion activa = crearSuscripcionActiva(usuario, medium, AHORA_FIJO.minusDays(5), AHORA_FIJO.plusDays(25));

        when(usuarioRepository.buscarPorNumero(15)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(1)).thenReturn(medium);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(crearPrecio(medium, "10000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(15)).thenReturn(activa);
        when(tipoPlanRepository.buscarPorClave(9)).thenReturn(planBaja);

        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(15, 1));
        assertThrows(IllegalArgumentException.class, () -> suscripcionService.cambiarOContratarPlan(15, 9));

        verify(suscripcionRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("16. Alta inicial sin suscripción activa: crea ciclo de 30 días y factura completa PENDIENTE")
    void contratarSinSuscripcionActiva_creaAltaNueva30DiasYFacturaCompleta() {
        Usuario usuario = crearUsuario(16);
        TipoPlan premium = crearPlan(2, "PREMIUM", null);

        when(usuarioRepository.buscarPorNumero(16)).thenReturn(usuario);
        when(tipoPlanRepository.buscarPorClave(2)).thenReturn(premium);
        when(precioRepository.obtenerPrecioVigente(2)).thenReturn(crearPrecio(premium, "25000.00"));
        when(suscripcionRepository.buscarActivaPorUsuario(16)).thenReturn(null);

        ResultadoCambioPlanDTO res = suscripcionService.cambiarOContratarPlan(16, 2);

        assertEquals(TipoOperacionPlan.ALTA_NUEVA, res.getTipoOperacion());
        assertEquals(new BigDecimal("25000.00"), res.getMontoCobrado());
        assertEquals(30L, res.getDiasRestantes());

        ArgumentCaptor<Suscripcion> captorSusc = ArgumentCaptor.forClass(Suscripcion.class);
        verify(suscripcionRepository, times(1)).guardar(captorSusc.capture());
        assertEquals(AHORA_FIJO.plusDays(30), captorSusc.getValue().getFechaHasta());
        assertEquals(EstadoSuscripcion.ACTIVA, captorSusc.getValue().getEstado());

        ArgumentCaptor<PagoSuscripcion> captorPago = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository, times(1)).guardar(captorPago.capture());
        assertNotNull(captorPago.getValue());
        assertEquals(new BigDecimal("25000.00"), captorPago.getValue().getMonto());
        assertEquals(EstadoPago.PENDIENTE, captorPago.getValue().getEstado());
    }
}
