package estacionamiento.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.ResultadoCancelacionDTO;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.PagoRepository;
import estacionamiento.repository.PrecioHistoricoTVRepository;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.repository.VehiculoRepository;

@ExtendWith(MockitoExtension.class)
class ReservaReglasSuscripcionTest {

    private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final LocalDateTime AHORA_FIJO = LocalDateTime.of(2026, 6, 1, 10, 0, 0);

    @Mock
    private ReservaRepository reservaRepository;
    @Mock
    private LugarRepository lugarRepository;
    @Mock
    private VehiculoRepository vehiculoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private TipoEstadiaRepository tipoEstadiaRepository;
    @Mock
    private PrecioHistoricoTVRepository precioRepository;
    @Mock
    private SuscripcionService suscripcionService;
    @Mock
    private PagoRepository pagoRepository;
    @Mock
    private NotificacionService notificacionService;
    @Mock
    private CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;

    private ReservaService reservaService;

    @BeforeEach
    void setUp() {
        Clock clockFijo = Clock.fixed(AHORA_FIJO.atZone(ZONA_AR).toInstant(), ZONA_AR);
        this.reservaService = new ReservaService(
            reservaRepository,
            lugarRepository,
            vehiculoRepository,
            usuarioRepository,
            tipoEstadiaRepository,
            precioRepository,
            suscripcionService,
            pagoRepository,
            notificacionService,
            cocheraTipoEstadiaRepository,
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

    private Vehiculo crearVehiculo(String patente, Usuario usuario) {
        TipoVehiculo tv = new TipoVehiculo(1, "Auto");
        Vehiculo v = new Vehiculo(patente, "Sedan", tv);
        v.setUsuario(usuario);
        return v;
    }

    private Lugar crearLugarActivo(int idCochera) {
        Cochera cochera = new Cochera(idCochera, "Cochera Centro", "San Martín 123", "24hs");
        return new Lugar(10, "Box 10", 0, cochera);
    }

    private Suscripcion crearSuscripcion(Usuario u, TipoPlan plan) {
        Suscripcion s = new Suscripcion(plan, u, AHORA_FIJO.minusDays(5), AHORA_FIJO.plusDays(25));
        s.setEstado(EstadoSuscripcion.ACTIVA);
        return s;
    }

    private void stubCaminoFelizReserva(
            Usuario usuario,
            Vehiculo vehiculo,
            TipoEstadia tipoEstadia,
            int idCochera,
            LocalDateTime desde,
            LocalDateTime hasta,
            BigDecimal precioHoraBase) {
        Lugar lugar = crearLugarActivo(idCochera);
        CocheraTipoEstadia cte = new CocheraTipoEstadia(lugar.getCochera(), tipoEstadia, 20);

        when(tipoEstadiaRepository.buscarPorNumero(tipoEstadia.getNumero())).thenReturn(tipoEstadia);
        when(vehiculoRepository.buscarPorPatente(vehiculo.getPatente())).thenReturn(vehiculo);
        when(usuarioRepository.buscarPorNumero(usuario.getNumero())).thenReturn(usuario);
        when(precioRepository.obtenerPrecioVigente(1)).thenReturn(precioHoraBase);
        when(cocheraTipoEstadiaRepository.buscarPorClave(idCochera, tipoEstadia.getNumero())).thenReturn(cte);
        when(reservaRepository.contarReservasSolapadasPorCocheraYTipoEstadia(idCochera, tipoEstadia.getNumero(), desde, hasta))
            .thenReturn(0L);
        when(lugarRepository.obtenerPrimerLugarLibre(idCochera, desde, hasta)).thenReturn(lugar);
    }

    // -------------------------------------------------------------------------
    // VENTANA DE ANTICIPACIÓN Y DESCUENTOS TARIFARIOS
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("1. Sin suscripción: bloquea reserva si supera 48 horas de anticipación")
    void generarReserva_sinSuscripcion_bloqueaSiSupera48HorasAnticipacion() {
        Usuario u = crearUsuario(1);
        Vehiculo v = crearVehiculo("AAA111", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        LocalDateTime desde = AHORA_FIJO.plusHours(49);
        LocalDateTime hasta = desde.plusHours(2);

        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(porHora);
        when(vehiculoRepository.buscarPorPatente("AAA111")).thenReturn(v);
        when(usuarioRepository.buscarPorNumero(1)).thenReturn(u);
        when(suscripcionService.obtenerActivaPorUsuario(1)).thenReturn(null);

        assertThrows(IllegalArgumentException.class, () ->
            reservaService.generarReserva("AAA111", 1, 1, 1, desde, hasta)
        );

        verify(reservaRepository, never()).guardar(any());
        verify(pagoRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("2. Sin suscripción: permite reservar exactamente hasta 48 horas con tarifa plena (0% descuento)")
    void generarReserva_sinSuscripcion_permiteHasta48HorasConTarifaPlena() {
        Usuario u = crearUsuario(2);
        Vehiculo v = crearVehiculo("AAA222", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        LocalDateTime desde = AHORA_FIJO.plusHours(48);
        LocalDateTime hasta = desde.plusHours(3);

        stubCaminoFelizReserva(u, v, porHora, 1, desde, hasta, new BigDecimal("1000.00"));
        when(suscripcionService.obtenerActivaPorUsuario(2)).thenReturn(null);

        Reserva res = reservaService.generarReserva("AAA222", 2, 1, 1, desde, hasta);

        assertEquals(new BigDecimal("1000.00"), res.getSenia());
        assertNotNull(res.getPagoSenia());
        assertEquals(new BigDecimal("1000.00"), res.getPagoSenia().getMonto());
        assertNotNull(res.getPagoSaldo());
        assertEquals(new BigDecimal("2000.00"), res.getPagoSaldo().getMonto());
    }

    @Test
    @DisplayName("3. Plan Básico: permite reservar hasta 7 días y aplica 10% de descuento en seña y saldo")
    void generarReserva_planBasico_permiteHasta7DiasYAplica10PorcientoDescuento() {
        Usuario u = crearUsuario(3);
        Vehiculo v = crearVehiculo("BBB333", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planBasico = new TipoPlan(1, "BÁSICO", "Plan inicial", null, 10, 7, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(7);
        LocalDateTime hasta = desde.plusHours(4);

        stubCaminoFelizReserva(u, v, porHora, 1, desde, hasta, new BigDecimal("1000.00"));
        when(suscripcionService.obtenerActivaPorUsuario(3)).thenReturn(crearSuscripcion(u, planBasico));

        Reserva res = reservaService.generarReserva("BBB333", 3, 1, 1, desde, hasta);

        // 10% off sobre $1000 -> hora = $900.00; 4 horas = $3600.00 -> seña $900.00, saldo $2700.00
        assertEquals(new BigDecimal("900.00"), res.getSenia());
        assertEquals(new BigDecimal("900.00"), res.getPagoSenia().getMonto());
        assertEquals(new BigDecimal("2700.00"), res.getPagoSaldo().getMonto());
    }

    @Test
    @DisplayName("4. Plan Básico: bloquea reserva si supera los 7 días de anticipación")
    void generarReserva_planBasico_bloqueaSiSupera7DiasAnticipacion() {
        Usuario u = crearUsuario(4);
        Vehiculo v = crearVehiculo("BBB444", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planBasico = new TipoPlan(1, "BÁSICO", "Plan inicial", null, 10, 7, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(8);
        LocalDateTime hasta = desde.plusHours(2);

        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(porHora);
        when(vehiculoRepository.buscarPorPatente("BBB444")).thenReturn(v);
        when(usuarioRepository.buscarPorNumero(4)).thenReturn(u);
        when(suscripcionService.obtenerActivaPorUsuario(4)).thenReturn(crearSuscripcion(u, planBasico));

        assertThrows(IllegalArgumentException.class, () ->
            reservaService.generarReserva("BBB444", 4, 1, 1, desde, hasta)
        );
        verify(reservaRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("5. Plan Medium: permite reservar hasta 30 días y aplica 20% de descuento")
    void generarReserva_planMedium_permiteHasta30DiasYAplica20PorcientoDescuento() {
        Usuario u = crearUsuario(5);
        Vehiculo v = crearVehiculo("MMM555", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planMedium = new TipoPlan(2, "MEDIUM", "Plan intermedio", null, 20, 30, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(30);
        LocalDateTime hasta = desde.plusHours(2);

        stubCaminoFelizReserva(u, v, porHora, 1, desde, hasta, new BigDecimal("1000.00"));
        when(suscripcionService.obtenerActivaPorUsuario(5)).thenReturn(crearSuscripcion(u, planMedium));

        Reserva res = reservaService.generarReserva("MMM555", 5, 1, 1, desde, hasta);

        assertEquals(new BigDecimal("800.00"), res.getSenia());
        assertEquals(new BigDecimal("800.00"), res.getPagoSaldo().getMonto());
    }

    @Test
    @DisplayName("6. Plan Premium: permite reservar hasta 30 días y bonifica 100% ($0.00)")
    void generarReserva_planPremium_permiteHasta30DiasYBonifica100Porciento() {
        Usuario u = crearUsuario(6);
        Vehiculo v = crearVehiculo("PPP666", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planPremium = new TipoPlan(3, "PREMIUM", "Plan total", null, 100, 30, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(30);
        LocalDateTime hasta = desde.plusHours(3);

        stubCaminoFelizReserva(u, v, porHora, 1, desde, hasta, new BigDecimal("1500.00"));
        when(suscripcionService.obtenerActivaPorUsuario(6)).thenReturn(crearSuscripcion(u, planPremium));

        Reserva res = reservaService.generarReserva("PPP666", 6, 1, 1, desde, hasta);

        assertEquals(new BigDecimal("0.00"), res.getSenia());
        assertEquals(TipoPago.BONIFICADO, res.getPagoSenia().getTipoPago());
        assertEquals(EstadoPago.APROBADO, res.getPagoSenia().getEstado());
        assertNull(res.getPagoSaldo());
    }

    @Test
    @DisplayName("7. Plan Premium: bloquea reserva si supera los 30 días de anticipación")
    void generarReserva_planPremium_bloqueaSiSupera30DiasAnticipacion() {
        Usuario u = crearUsuario(7);
        Vehiculo v = crearVehiculo("PPP777", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planPremium = new TipoPlan(3, "PREMIUM", "Plan total", null, 100, 30, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(31);
        LocalDateTime hasta = desde.plusHours(2);

        when(tipoEstadiaRepository.buscarPorNumero(1)).thenReturn(porHora);
        when(vehiculoRepository.buscarPorPatente("PPP777")).thenReturn(v);
        when(usuarioRepository.buscarPorNumero(7)).thenReturn(u);
        when(suscripcionService.obtenerActivaPorUsuario(7)).thenReturn(crearSuscripcion(u, planPremium));

        assertThrows(IllegalArgumentException.class, () ->
            reservaService.generarReserva("PPP777", 7, 1, 1, desde, hasta)
        );
        verify(reservaRepository, never()).guardar(any());
    }

    @Test
    @DisplayName("8. Plan parametrizado personalizado en BD (CORPORATIVO): aplica sus reglas sin IDs ni nombres hardcodeados")
    void generarReserva_planPersonalizadoParametrizadoEnBD_aplicaSusReglasSinHardcodear() {
        Usuario u = crearUsuario(8);
        Vehiculo v = crearVehiculo("CCC888", u);
        TipoEstadia porHora = new TipoEstadia(1, "Por Hora");
        TipoPlan planCorp = new TipoPlan(99, "CORPORATIVO", "Plan empresas", null, 15, 14, true);
        LocalDateTime desde = AHORA_FIJO.plusDays(14);
        LocalDateTime hasta = desde.plusHours(2);

        stubCaminoFelizReserva(u, v, porHora, 1, desde, hasta, new BigDecimal("2000.00"));
        when(suscripcionService.obtenerActivaPorUsuario(8)).thenReturn(crearSuscripcion(u, planCorp));

        Reserva res = reservaService.generarReserva("CCC888", 8, 1, 1, desde, hasta);

        // 15% descuento sobre $2000.00 -> $1700.00
        assertEquals(new BigDecimal("1700.00"), res.getSenia());
        assertEquals(new BigDecimal("1700.00"), res.getPagoSaldo().getMonto());
    }

    // -------------------------------------------------------------------------
    // POLÍTICA DE CANCELACIÓN (>= 24H REEMBOLSABLE vs. RETENCIÓN)
    // -------------------------------------------------------------------------

    private Reserva crearReservaPendienteParaCancelar(
            Usuario usuario,
            LocalDateTime fechaDesde,
            Pago pagoSenia,
            Pago pagoSaldo) {
        Vehiculo v = crearVehiculo("CAN123", usuario);
        TipoEstadia te = new TipoEstadia(1, "Por Hora");
        Reserva r = new Reserva(
            v, usuario, te, fechaDesde.plusHours(2), null,
            EstadoReserva.PENDIENTE,
            pagoSenia != null ? pagoSenia.getMonto() : BigDecimal.ZERO,
            pagoSenia, pagoSaldo, crearLugarActivo(1)
        );
        r.setId(new ReservaId("CAN123", usuario.getNumero(), 1, fechaDesde));
        return r;
    }

    @Test
    @DisplayName("9. Cancelación con Plan Básico y > 24h de anticipación: marca seña REEMBOLSABLE y notifica")
    void cancelarReserva_planBasicoConMasDe24Horas_marcaSeniaReembolsableYNotifica() {
        Usuario u = crearUsuario(9);
        TipoPlan basico = new TipoPlan(1, "BÁSICO", "Plan inicial", null, 10, 7, true);
        LocalDateTime fechaDesde = AHORA_FIJO.plusHours(30);
        Pago seniaPagada = new Pago(50, AHORA_FIJO.minusHours(2), new BigDecimal("900.00"), TipoPago.MERCADO_PAGO, EstadoPago.APROBADO);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaPagada, null);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(9)).thenReturn(crearSuscripcion(u, basico));

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 9, 1, fechaDesde);

        assertTrue(resultado.isSeniaReembolsable());
        assertEquals(new BigDecimal("900.00"), resultado.getMontoReembolsable());
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(EstadoPago.REEMBOLSABLE, seniaPagada.getEstado());

        verify(pagoRepository, times(1)).actualizar(seniaPagada);
        verify(reservaRepository, times(1)).actualizar(reserva);
        verify(notificacionService, times(1)).enviarNotificacionCancelacion(reserva, true, new BigDecimal("900.00"));
    }

    @Test
    @DisplayName("10. Cancelación con Plan Básico exactamente 24h antes (caso borde): marca seña REEMBOLSABLE")
    void cancelarReserva_planBasicoExactamente24HorasAntes_marcaSeniaReembolsable() {
        Usuario u = crearUsuario(10);
        TipoPlan basico = new TipoPlan(1, "BÁSICO", "Plan inicial", null, 10, 7, true);
        LocalDateTime fechaDesde = AHORA_FIJO.plusHours(24);
        Pago seniaPagada = new Pago(51, AHORA_FIJO.minusHours(1), new BigDecimal("900.00"), TipoPago.MERCADO_PAGO, EstadoPago.APROBADO);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaPagada, null);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(10)).thenReturn(crearSuscripcion(u, basico));

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 10, 1, fechaDesde);

        assertTrue(resultado.isSeniaReembolsable());
        assertEquals(EstadoPago.REEMBOLSABLE, seniaPagada.getEstado());
        verify(notificacionService, times(1)).enviarNotificacionCancelacion(reserva, true, new BigDecimal("900.00"));
    }

    @Test
    @DisplayName("11. Cancelación con Plan Básico y < 24h de anticipación: retiene seña y notifica sin reembolso")
    void cancelarReserva_planBasicoConMenosDe24Horas_retieneSeniaYNotificaSinReembolso() {
        Usuario u = crearUsuario(11);
        TipoPlan basico = new TipoPlan(1, "BÁSICO", "Plan inicial", null, 10, 7, true);
        LocalDateTime fechaDesde = AHORA_FIJO.plusHours(23);
        Pago seniaPagada = new Pago(52, AHORA_FIJO.minusHours(1), new BigDecimal("900.00"), TipoPago.MERCADO_PAGO, EstadoPago.APROBADO);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaPagada, null);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(11)).thenReturn(crearSuscripcion(u, basico));

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 11, 1, fechaDesde);

        assertFalse(resultado.isSeniaReembolsable());
        assertEquals(new BigDecimal("0.00"), resultado.getMontoReembolsable());
        assertEquals(EstadoPago.APROBADO, seniaPagada.getEstado());
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());

        verify(pagoRepository, never()).actualizar(seniaPagada);
        verify(notificacionService, times(1)).enviarNotificacionCancelacion(reserva, false, new BigDecimal("0.00"));
    }

    @Test
    @DisplayName("12. Cancelación sin suscripción (incluso con > 24h de anticipación): retiene seña siempre")
    void cancelarReserva_sinSuscripcionConMasDe24Horas_retieneSeniaSiempre() {
        Usuario u = crearUsuario(12);
        LocalDateTime fechaDesde = AHORA_FIJO.plusHours(36);
        Pago seniaPagada = new Pago(53, AHORA_FIJO.minusHours(1), new BigDecimal("1000.00"), TipoPago.MERCADO_PAGO, EstadoPago.APROBADO);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaPagada, null);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(12)).thenReturn(null);

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 12, 1, fechaDesde);

        assertFalse(resultado.isSeniaReembolsable());
        assertEquals(EstadoPago.APROBADO, seniaPagada.getEstado());
        verify(pagoRepository, never()).actualizar(seniaPagada);
        verify(notificacionService, times(1)).enviarNotificacionCancelacion(reserva, false, new BigDecimal("0.00"));
    }

    @Test
    @DisplayName("13. Cancelación con seña y saldo todavía PENDIENTES: anula ambos comprobantes (CANCELADO)")
    void cancelarReserva_conPagosPendientesImpagos_marcaComprobantesCancelados() {
        Usuario u = crearUsuario(13);
        LocalDateTime fechaDesde = AHORA_FIJO.plusHours(30);
        Pago seniaPendiente = new Pago(54, AHORA_FIJO.minusMinutes(10), new BigDecimal("1000.00"), null, EstadoPago.PENDIENTE);
        Pago saldoPendiente = new Pago(55, AHORA_FIJO.minusMinutes(10), new BigDecimal("2000.00"), null, EstadoPago.PENDIENTE);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaPendiente, saldoPendiente);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(13)).thenReturn(null);

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 13, 1, fechaDesde);

        assertFalse(resultado.isSeniaReembolsable());
        assertEquals(EstadoPago.CANCELADO, seniaPendiente.getEstado());
        assertEquals(EstadoPago.CANCELADO, saldoPendiente.getEstado());
        verify(pagoRepository, times(1)).actualizar(seniaPendiente);
        verify(pagoRepository, times(1)).actualizar(saldoPendiente);
    }

    @Test
    @DisplayName("14. Cancelación con Plan Premium (seña BONIFICADA $0.00): cancela sin marcar REEMBOLSABLE")
    void cancelarReserva_planPremiumBonificado_cancelaSinMarcarReembolsable() {
        Usuario u = crearUsuario(14);
        TipoPlan premium = new TipoPlan(3, "PREMIUM", "Plan total", null, 100, 30, true);
        LocalDateTime fechaDesde = AHORA_FIJO.plusDays(5);
        Pago seniaBonificada = new Pago(56, AHORA_FIJO, new BigDecimal("0.00"), TipoPago.BONIFICADO, EstadoPago.APROBADO);
        Reserva reserva = crearReservaPendienteParaCancelar(u, fechaDesde, seniaBonificada, null);

        when(reservaRepository.buscarPorClave(reserva.getId())).thenReturn(reserva);
        when(suscripcionService.obtenerActivaPorUsuario(14)).thenReturn(crearSuscripcion(u, premium));

        ResultadoCancelacionDTO resultado = reservaService.cancelarReservaCliente("CAN123", 14, 1, fechaDesde);

        assertFalse(resultado.isSeniaReembolsable());
        assertEquals(EstadoPago.APROBADO, seniaBonificada.getEstado());
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        verify(pagoRepository, never()).actualizar(seniaBonificada);
    }

    @Test
    @DisplayName("15. Saldo restante propaga el 10% del Plan Básico en Por Hora, Media Estadía (10x) y Completa (18x)")
    void calcularSaldoRestante_planBasico10Porciento_propagaDescuentoEnEstadia() {
        Usuario u = crearUsuario(15);
        Vehiculo v = crearVehiculo("EST151", u);
        BigDecimal horaCon10Off = new BigDecimal("900.00");

        // Media Estadía (12h -> cobra 10x = 9000.00; menos seña 900.00 = 8100.00)
        Reserva resMedia = new Reserva(
            v, u, new TipoEstadia(2, "Media Estadía"), AHORA_FIJO.plusHours(12),
            null, EstadoReserva.PENDIENTE, horaCon10Off, null, null, crearLugarActivo(1)
        );
        resMedia.setId(new ReservaId("EST151", 15, 2, AHORA_FIJO));

        // Estadía Completa (24h -> cobra 18x = 16200.00; menos seña 900.00 = 15300.00)
        Reserva resCompleta = new Reserva(
            v, u, new TipoEstadia(3, "Estadía Completa"), AHORA_FIJO.plusHours(24),
            null, EstadoReserva.PENDIENTE, horaCon10Off, null, null, crearLugarActivo(1)
        );
        resCompleta.setId(new ReservaId("EST151", 15, 3, AHORA_FIJO));

        assertEquals(0, new BigDecimal("8100.00").compareTo(reservaService.calcularSaldoRestante(resMedia)));
        assertEquals(0, new BigDecimal("15300.00").compareTo(reservaService.calcularSaldoRestante(resCompleta)));
    }
}
