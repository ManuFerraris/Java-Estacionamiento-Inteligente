package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.repository.PrecioHistoricoTPRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.TipoPlanRepository;
import estacionamiento.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class SuscripcionBatchServiceTest {

    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");
    // Reloj fijo: 2026-05-20 00:05:00 hora Argentina
    private static final LocalDateTime AHORA_FIJO = LocalDateTime.of(2026, 5, 20, 0, 5, 0);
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

    private Usuario crearUsuario(int numero, String nombre, String mail) {
        Usuario u = new Usuario();
        u.setNumero(numero);
        u.setNombre(nombre);
        u.setApellido("Prueba");
        u.setMail(mail);
        return u;
    }

    private TipoPlan crearPlan(int codigo, String nombre) {
        return new TipoPlan(codigo, nombre, "Plan " + nombre, null);
    }

    private Suscripcion crearSuscripcion(
            int numUsuario,
            int codPlan,
            String nombrePlan,
            LocalDateTime fechaDesde,
            LocalDateTime fechaHasta,
            EstadoSuscripcion estado) {
        Usuario usuario = crearUsuario(numUsuario, "Cliente" + numUsuario, "cliente" + numUsuario + "@test.com");
        TipoPlan plan = crearPlan(codPlan, nombrePlan);
        Suscripcion s = new Suscripcion(plan, usuario, fechaDesde, fechaHasta);
        s.setEstado(estado);
        return s;
    }

    // -------------------------------------------------------------------------
    // PASADA 1 — AVISO PREVENTIVO (3 DÍAS ANTES)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("1. Pasada 1: envía aviso preventivo cuando la suscripción ACTIVA vence en 3 días")
    void pasada1_avisoPreventivo_enviaCorreoCuandoVenceEn3Dias() {
        LocalDateTime fechaHasta = AHORA_FIJO.plusDays(3);
        Suscripcion suscripcion = crearSuscripcion(
            1, 10, "PREMIUM", AHORA_FIJO.minusDays(27), fechaHasta, EstadoSuscripcion.ACTIVA
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getAvisosPreventivosEnviados());
        assertEquals(0, resultado.getSuscripcionesRenovadas());
        assertEquals(0, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(0, resultado.getErrores());
        assertEquals(fechaHasta.toLocalDate(), suscripcion.getUltimoAvisoCicloHasta());

        verify(suscripcionRepository, times(1)).actualizar(suscripcion);
        verify(notificacionService, times(1)).enviarAvisoVencimientoProximoSuscripcion(suscripcion, 3L);
        verify(pagoRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("2. Pasada 1: es idempotente al ejecutar el batch 2 veces seguidas el mismo día")
    void pasada1_avisoPreventivo_idempotenteEnDosEjecucionesMismoDia() {
        LocalDateTime fechaHasta = AHORA_FIJO.plusDays(2);
        Suscripcion suscripcion = crearSuscripcion(
            2, 10, "MEDIUM", AHORA_FIJO.minusDays(28), fechaHasta, EstadoSuscripcion.ACTIVA
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());

        ResultadoBatchSuscripcionesDTO primeraCorrida = suscripcionService.ejecutarProcesoBatchDiario();
        ResultadoBatchSuscripcionesDTO segundaCorrida = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, primeraCorrida.getAvisosPreventivosEnviados());
        assertEquals(0, segundaCorrida.getAvisosPreventivosEnviados());
        verify(notificacionService, times(1)).enviarAvisoVencimientoProximoSuscripcion(suscripcion, 2L);
        verify(suscripcionRepository, times(1)).actualizar(suscripcion);
    }

    @Test
    @DisplayName("3. Pasada 1: no envía aviso si faltan más de 3 días para el vencimiento")
    void pasada1_avisoPreventivo_noEnviaSiFaltanMasDe3Dias() {
        Suscripcion suscripcion = crearSuscripcion(
            3, 10, "PREMIUM", AHORA_FIJO.minusDays(20), AHORA_FIJO.plusDays(10), EstadoSuscripcion.ACTIVA
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(0, resultado.getAvisosPreventivosEnviados());
        assertNull(suscripcion.getUltimoAvisoCicloHasta());
        verify(notificacionService, never()).enviarAvisoVencimientoProximoSuscripcion(any(), anyLong());
        verify(suscripcionRepository, never()).actualizar(any());
    }

    // -------------------------------------------------------------------------
    // PASADA 2 — RENOVACIÓN Y EMISIÓN DE FACTURA DEL SIGUIENTE CICLO
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("4. Pasada 2: extiende ciclo +30 días y emite PagoSuscripcion PENDIENTE con precio vigente")
    void pasada2_renovacion_extiendeCicloYEmiteFacturaConPrecioVigente() {
        LocalDateTime vencimientoHoy = LocalDateTime.of(2026, 5, 20, 10, 0, 0);
        Suscripcion suscripcion = crearSuscripcion(
            4, 20, "PREMIUM", vencimientoHoy.minusDays(30), vencimientoHoy, EstadoSuscripcion.ACTIVA
        );
        BigDecimal montoVigente = new BigDecimal("25000.00");
        PrecioHistoricoTP precioVigente = new PrecioHistoricoTP(
            suscripcion.getTipoPlan(), AHORA_FIJO.minusDays(15), montoVigente
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());
        when(pagoRepository.existeComprobanteEmitidoDesde(suscripcion.getId(), HOY.atStartOfDay()))
            .thenReturn(false);
        when(precioRepository.obtenerPrecioVigente(20)).thenReturn(precioVigente);

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getSuscripcionesRenovadas());
        assertEquals(0, resultado.getAvisosPreventivosEnviados());
        assertEquals(0, resultado.getErrores());
        assertEquals(vencimientoHoy.plusDays(30), suscripcion.getFechaHasta());
        assertEquals(EstadoSuscripcion.ACTIVA, suscripcion.getEstado());

        ArgumentCaptor<PagoSuscripcion> captorPago = ArgumentCaptor.forClass(PagoSuscripcion.class);
        verify(pagoRepository, times(1)).guardar(captorPago.capture());
        PagoSuscripcion emitido = captorPago.getValue();
        assertNotNull(emitido);
        assertEquals(0, montoVigente.compareTo(emitido.getMonto()));
        assertEquals(EstadoPago.PENDIENTE, emitido.getEstado());
        assertEquals(TipoPago.A_DEFINIR, emitido.getTipoPago());
        assertEquals(AHORA_FIJO, emitido.getFechaHoraEmision());
        assertNull(emitido.getFechaHoraPago());

        verify(suscripcionRepository, times(1)).actualizar(suscripcion);
        verify(notificacionService, times(1)).enviarAvisoNuevaFacturaSuscripcion(eq(suscripcion), eq(emitido));
    }

    @Test
    @DisplayName("5. Pasada 2: idempotencia absoluta al ejecutar el batch 2 veces seguidas el mismo día")
    void pasada2_renovacion_idempotenteAlEjecutarDosVecesMismoDia() {
        LocalDateTime vencimientoHoy = LocalDateTime.of(2026, 5, 20, 9, 0, 0);
        Suscripcion suscripcion = crearSuscripcion(
            5, 20, "MEDIUM", vencimientoHoy.minusDays(30), vencimientoHoy, EstadoSuscripcion.ACTIVA
        );
        // También probamos el caso extremo donde el objeto retornado aún conservara fechaHasta = hoy
        // pero el repositorio ya registra el comprobante emitido para este ciclo.
        Suscripcion suscripcionSinAvanzar = crearSuscripcion(
            5, 20, "MEDIUM", vencimientoHoy.minusDays(30), vencimientoHoy, EstadoSuscripcion.ACTIVA
        );
        PrecioHistoricoTP precioVigente = new PrecioHistoricoTP(
            suscripcion.getTipoPlan(), AHORA_FIJO.minusDays(10), new BigDecimal("15000.00")
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion))
            .thenReturn(List.of(suscripcion))
            .thenReturn(List.of(suscripcion))
            .thenReturn(List.of(suscripcionSinAvanzar))
            .thenReturn(List.of(suscripcionSinAvanzar))
            .thenReturn(List.of(suscripcionSinAvanzar));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());
        when(pagoRepository.existeComprobanteEmitidoDesde(suscripcion.getId(), HOY.atStartOfDay()))
            .thenReturn(false)
            .thenReturn(true);
        when(precioRepository.obtenerPrecioVigente(20)).thenReturn(precioVigente);

        ResultadoBatchSuscripcionesDTO corrida1 = suscripcionService.ejecutarProcesoBatchDiario();
        ResultadoBatchSuscripcionesDTO corrida2 = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, corrida1.getSuscripcionesRenovadas());
        assertEquals(0, corrida2.getSuscripcionesRenovadas());
        verify(pagoRepository, times(1)).guardar(any(PagoSuscripcion.class));
        verify(notificacionService, times(1)).enviarAvisoNuevaFacturaSuscripcion(any(), any());
    }

    @Test
    @DisplayName("6. Pasada 2: no emite nueva factura si ya existe un comprobante PENDIENTE en período de gracia")
    void pasada2_renovacion_noDuplicaFacturaSiYaExistePendiente() {
        Suscripcion suscripcion = crearSuscripcion(
            6, 20, "MEDIUM", AHORA_FIJO.minusDays(30), AHORA_FIJO, EstadoSuscripcion.ACTIVA
        );
        PagoSuscripcion pagoPendienteEnGracia = new PagoSuscripcion(
            101, suscripcion, AHORA_FIJO.minusDays(2), null,
            new BigDecimal("15000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoPendienteEnGracia));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(0, resultado.getSuscripcionesRenovadas());
        assertEquals(0, resultado.getSuscripcionesVencidasPorMora());
        verify(pagoRepository, never()).guardar(any());
        verify(suscripcionRepository, never()).actualizar(any());
        verifyNoInteractions(notificacionService);
    }

    @Test
    @DisplayName("7. Pasada 2: si falta precio vigente registra error y continúa procesando el resto del lote")
    void pasada2_renovacion_sinPrecioVigenteRegistraErrorYNoDetieneLote() {
        Suscripcion suscSinPrecio = crearSuscripcion(
            7, 99, "PLAN_SIN_PRECIO", AHORA_FIJO.minusDays(30), AHORA_FIJO, EstadoSuscripcion.ACTIVA
        );
        Suscripcion suscValida = crearSuscripcion(
            8, 20, "PREMIUM", AHORA_FIJO.minusDays(30), AHORA_FIJO, EstadoSuscripcion.ACTIVA
        );
        PrecioHistoricoTP precioValido = new PrecioHistoricoTP(
            suscValida.getTipoPlan(), AHORA_FIJO.minusDays(5), new BigDecimal("30000.00")
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscSinPrecio, suscValida));
        when(pagoRepository.buscarPorSuscripcionYEstado(any(), eq(EstadoPago.PENDIENTE)))
            .thenReturn(List.of());
        when(pagoRepository.existeComprobanteEmitidoDesde(any(), eq(HOY.atStartOfDay())))
            .thenReturn(false);
        when(precioRepository.obtenerPrecioVigente(99)).thenReturn(null);
        when(precioRepository.obtenerPrecioVigente(20)).thenReturn(precioValido);

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getErrores());
        assertEquals(1, resultado.getSuscripcionesRenovadas());
        verify(pagoRepository, times(1)).guardar(any(PagoSuscripcion.class));
        verify(suscripcionRepository, times(1)).actualizar(suscValida);
        verify(suscripcionRepository, never()).actualizar(suscSinPrecio);
    }

    // -------------------------------------------------------------------------
    // PASADA 3 — CONTROL DE MORA Y SUSPENSIÓN (VENCIDA)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("8. Pasada 3: marca pago VENCIDO y suscripción VENCIDA al superar 5 días corridos sin abonar")
    void pasada3_mora_marcaPagoVencidoYSuscripcionVencidaTrasSuperar5Dias() {
        Suscripcion suscripcion = crearSuscripcion(
            9, 10, "PREMIUM", AHORA_FIJO.minusDays(36), AHORA_FIJO.minusDays(6), EstadoSuscripcion.ACTIVA
        );
        PagoSuscripcion pagoMoroso = new PagoSuscripcion(
            201, suscripcion, AHORA_FIJO.minusDays(6), null,
            new BigDecimal("25000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoMoroso));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(0, resultado.getSuscripcionesRenovadas());
        assertEquals(0, resultado.getAvisosPreventivosEnviados());
        assertEquals(EstadoPago.VENCIDO, pagoMoroso.getEstado());
        assertEquals(EstadoSuscripcion.VENCIDA, suscripcion.getEstado());

        verify(pagoRepository, times(1)).actualizar(pagoMoroso);
        verify(suscripcionRepository, times(1)).actualizar(suscripcion);
        verify(notificacionService, times(1)).enviarAvisoSuscripcionVencida(suscripcion, pagoMoroso);
        verify(pagoRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("9. Pasada 3: mantiene ACTIVA la suscripción cuando el pago PENDIENTE tiene exactamente 5 días")
    void pasada3_mora_noSuspendeDentroDelPeriodoDeGraciaDe5Dias() {
        Suscripcion suscripcion = crearSuscripcion(
            10, 10, "PREMIUM", AHORA_FIJO.minusDays(5), AHORA_FIJO.plusDays(25), EstadoSuscripcion.ACTIVA
        );
        PagoSuscripcion pagoEnUltimoDiaGracia = new PagoSuscripcion(
            202, suscripcion, AHORA_FIJO.minusDays(5), null,
            new BigDecimal("25000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(suscripcion));
        when(pagoRepository.buscarPorSuscripcionYEstado(suscripcion.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoEnUltimoDiaGracia));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(0, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(EstadoSuscripcion.ACTIVA, suscripcion.getEstado());
        assertEquals(EstadoPago.PENDIENTE, pagoEnUltimoDiaGracia.getEstado());
        verify(pagoRepository, never()).actualizar(any());
        verify(suscripcionRepository, never()).actualizar(any());
        verifyNoInteractions(notificacionService);
    }

    // -------------------------------------------------------------------------
    // ESTADOS EXCLUIDOS Y FLUJO MIXTO COMPLETO
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("10. Estados excluidos: suscripciones CANCELADA y PAUSADA son completamente ignoradas por el batch")
    void estadosCanceladaYPausada_sonIgnoradosCompletamentePorElBatch() {
        Suscripcion cancelada = crearSuscripcion(
            11, 10, "PREMIUM", AHORA_FIJO.minusDays(40), AHORA_FIJO.minusDays(10), EstadoSuscripcion.CANCELADA
        );
        Suscripcion pausada = crearSuscripcion(
            12, 10, "MEDIUM", AHORA_FIJO.minusDays(28), AHORA_FIJO.plusDays(2), EstadoSuscripcion.PAUSADA
        );

        // Incluso si el repositorio devolviera estados no activos, el filtro defensivo del servicio los ignora
        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(cancelada, pausada));

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(0, resultado.getAvisosPreventivosEnviados());
        assertEquals(0, resultado.getSuscripcionesRenovadas());
        assertEquals(0, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(0, resultado.getErrores());
        assertEquals(EstadoSuscripcion.CANCELADA, cancelada.getEstado());
        assertEquals(EstadoSuscripcion.PAUSADA, pausada.getEstado());

        verifyNoInteractions(pagoRepository);
        verifyNoInteractions(precioRepository);
        verifyNoInteractions(notificacionService);
        verify(suscripcionRepository, never()).actualizar(any());
    }

    @Test
    @DisplayName("11. Flujo completo: procesa simultáneamente aviso preventivo, renovación, mora y estado cancelado")
    void batchCompleto_procesaLoteMixtoCorrectamenteEnUnaSolaCorrida() {
        Suscripcion porVencerEn2Dias = crearSuscripcion(
            21, 10, "MEDIUM", AHORA_FIJO.minusDays(28), AHORA_FIJO.plusDays(2), EstadoSuscripcion.ACTIVA
        );
        Suscripcion porRenovarHoy = crearSuscripcion(
            22, 20, "PREMIUM", AHORA_FIJO.minusDays(30), AHORA_FIJO, EstadoSuscripcion.ACTIVA
        );
        Suscripcion morosa7Dias = crearSuscripcion(
            23, 20, "PREMIUM", AHORA_FIJO.minusDays(37), AHORA_FIJO.minusDays(7), EstadoSuscripcion.ACTIVA
        );
        Suscripcion cancelada = crearSuscripcion(
            24, 10, "MEDIUM", AHORA_FIJO.minusDays(40), AHORA_FIJO.minusDays(10), EstadoSuscripcion.CANCELADA
        );

        PagoSuscripcion pagoMoroso = new PagoSuscripcion(
            301, morosa7Dias, AHORA_FIJO.minusDays(7), null,
            new BigDecimal("25000.00"), TipoPago.A_DEFINIR, EstadoPago.PENDIENTE
        );
        PrecioHistoricoTP precioPremium = new PrecioHistoricoTP(
            porRenovarHoy.getTipoPlan(), AHORA_FIJO.minusDays(10), new BigDecimal("25000.00")
        );

        when(suscripcionRepository.obtenerPorEstado(EstadoSuscripcion.ACTIVA))
            .thenReturn(List.of(porVencerEn2Dias, porRenovarHoy, morosa7Dias, cancelada));
        when(pagoRepository.buscarPorSuscripcionYEstado(porVencerEn2Dias.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(porRenovarHoy.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of());
        when(pagoRepository.buscarPorSuscripcionYEstado(morosa7Dias.getId(), EstadoPago.PENDIENTE))
            .thenReturn(List.of(pagoMoroso));
        when(pagoRepository.existeComprobanteEmitidoDesde(porRenovarHoy.getId(), HOY.atStartOfDay()))
            .thenReturn(false);
        when(precioRepository.obtenerPrecioVigente(20)).thenReturn(precioPremium);

        ResultadoBatchSuscripcionesDTO resultado = suscripcionService.ejecutarProcesoBatchDiario();

        assertEquals(1, resultado.getAvisosPreventivosEnviados());
        assertEquals(1, resultado.getSuscripcionesRenovadas());
        assertEquals(1, resultado.getSuscripcionesVencidasPorMora());
        assertEquals(0, resultado.getErrores());

        assertEquals(AHORA_FIJO.plusDays(2).toLocalDate(), porVencerEn2Dias.getUltimoAvisoCicloHasta());
        assertEquals(AHORA_FIJO.plusDays(30), porRenovarHoy.getFechaHasta());
        assertEquals(EstadoSuscripcion.VENCIDA, morosa7Dias.getEstado());
        assertEquals(EstadoPago.VENCIDO, pagoMoroso.getEstado());
        assertEquals(EstadoSuscripcion.CANCELADA, cancelada.getEstado());

        verify(notificacionService, times(1)).enviarAvisoVencimientoProximoSuscripcion(porVencerEn2Dias, 2L);
        verify(notificacionService, times(1)).enviarAvisoNuevaFacturaSuscripcion(eq(porRenovarHoy), any(PagoSuscripcion.class));
        verify(notificacionService, times(1)).enviarAvisoSuscripcionVencida(morosa7Dias, pagoMoroso);
    }
}
