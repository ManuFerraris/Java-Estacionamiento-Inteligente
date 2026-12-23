package estacionamiento.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.api.ReservaApiDTO;

class QrTokenUtilTest {

    private static final String TEST_SECRET = "super-secret-qr-test-key-2026-rosario";
    private static final String OTHER_SECRET = "otro-secreto-totalmente-diferente-2026";

    @Test
    void generarYDecodificar_tokenCompactoUrlSafe_roundTripCorrecto() {
        LocalDateTime fechaDesde = LocalDateTime.of(2026, 6, 15, 14, 0);
        ReservaId original = new ReservaId("ab123cd", 42, 2, fechaDesde);

        String token = QrTokenUtil.generarToken(original, TEST_SECRET);

        assertNotNull(token);
        assertTrue(token.matches("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$"),
            "El token debe tener formato compacto URL-safe Base64URL(payload).Base64URL(hmac)");
        assertFalse(token.contains("AB123CD"), "No debe exponer la patente en texto plano");
        assertFalse(token.contains("|"), "No debe contener separadores en texto plano");
        assertFalse(token.contains("="), "No debe contener padding Base64");

        ReservaId decodificado = QrTokenUtil.validarYDecodificar(token, TEST_SECRET);
        assertEquals("AB123CD", decodificado.getPatenteVehiculo());
        assertEquals(42, decodificado.getNumeroUsuario());
        assertEquals(2, decodificado.getNumeroTipoEstadia());
        assertEquals(fechaDesde, decodificado.getFechaDesde());
    }

    @Test
    void validarYDecodificar_payloadAdulterado_lanzaSecurityException() {
        ReservaId original = new ReservaId("AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0));
        String token = QrTokenUtil.generarToken(original, TEST_SECRET);
        String hmacOriginal = token.substring(token.indexOf('.') + 1);

        // Construimos un payload alterado (otro usuario y patente) reutilizando la firma original
        String payloadAdulterado = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("ZZ999ZZ|1|2|2026-06-15T14:00".getBytes(StandardCharsets.UTF_8));
        String tokenAdulterado = payloadAdulterado + "." + hmacOriginal;

        assertThrows(SecurityException.class,
            () -> QrTokenUtil.validarYDecodificar(tokenAdulterado, TEST_SECRET));
    }

    @Test
    void validarYDecodificar_firmaTruncada_lanzaSecurityException() {
        ReservaId original = new ReservaId("AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0));
        String token = QrTokenUtil.generarToken(original, TEST_SECRET);
        int punto = token.indexOf('.');
        String payload = token.substring(0, punto);
        String hmacTruncada = token.substring(punto + 1, punto + 17); // Solo 16 chars

        assertThrows(SecurityException.class,
            () -> QrTokenUtil.validarYDecodificar(payload + "." + hmacTruncada, TEST_SECRET));
    }

    @Test
    void validarYDecodificar_firmaFalsa_lanzaSecurityException() {
        ReservaId original = new ReservaId("AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0));
        String token = QrTokenUtil.generarToken(original, TEST_SECRET);
        int punto = token.indexOf('.');
        String payload = token.substring(0, punto);

        byte[] firmaFalsaBytes = new byte[32];
        for (int i = 0; i < firmaFalsaBytes.length; i++) {
            firmaFalsaBytes[i] = (byte) (i + 7);
        }
        String firmaFalsa = Base64.getUrlEncoder().withoutPadding().encodeToString(firmaFalsaBytes);

        assertThrows(SecurityException.class,
            () -> QrTokenUtil.validarYDecodificar(payload + "." + firmaFalsa, TEST_SECRET));
    }

    @Test
    void validarYDecodificar_secretoDistinto_lanzaSecurityException() {
        ReservaId original = new ReservaId("AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0));
        String token = QrTokenUtil.generarToken(original, TEST_SECRET);

        assertThrows(SecurityException.class,
            () -> QrTokenUtil.validarYDecodificar(token, OTHER_SECRET));
    }

    @Test
    void validarYDecodificar_rechazaStringsTextoPlanoViejosYLegacy() {
        assertThrows(IllegalArgumentException.class,
            () -> QrTokenUtil.validarYDecodificar("AB123CD|42|2|2026-06-15T14:00", TEST_SECRET));

        // Incluso el formato legacy con firma truncada separada por pipe debe rechazarse
        String legacy = QrSignatureUtil.firmarQrReserva(
            "AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0), TEST_SECRET);
        assertThrows(IllegalArgumentException.class,
            () -> QrTokenUtil.validarYDecodificar(legacy, TEST_SECRET));
    }

    @Test
    void validarYDecodificar_nuloOVacio_lanzaIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> QrTokenUtil.validarYDecodificar(null, TEST_SECRET));
        assertThrows(IllegalArgumentException.class, () -> QrTokenUtil.validarYDecodificar("   ", TEST_SECRET));
    }

    @Test
    void generarYValidarConConfiguracionPorDefecto_funcionaYReportaOrigen() {
        ReservaId original = new ReservaId("AE456FG", 7, 1, LocalDateTime.of(2026, 8, 20, 9, 0));

        String token = QrTokenUtil.generarToken(original);
        ReservaId decodificado = QrTokenUtil.validarYDecodificar(token);

        assertEquals(original.getPatenteVehiculo(), decodificado.getPatenteVehiculo());
        assertEquals(original.getNumeroUsuario(), decodificado.getNumeroUsuario());
        assertEquals(original.getNumeroTipoEstadia(), decodificado.getNumeroTipoEstadia());
        assertEquals(original.getFechaDesde(), decodificado.getFechaDesde());
        assertNotNull(QrTokenUtil.describirOrigenSecreto());
        assertFalse(QrTokenUtil.describirOrigenSecreto().isBlank());
    }

    @Test
    void pareceTokenReserva_distingueTokenDeMensualistaYPatente() {
        ReservaId id = new ReservaId("AB123CD", 42, 2, LocalDateTime.of(2026, 6, 15, 14, 0));
        String token = QrTokenUtil.generarToken(id, TEST_SECRET);

        assertTrue(QrTokenUtil.pareceTokenReserva(token));
        assertFalse(QrTokenUtil.pareceTokenReserva("SUSC|10|3|AB123CD|0123456789abcdef"));
        assertFalse(QrTokenUtil.pareceTokenReserva("AB123CD"));
        assertFalse(QrTokenUtil.pareceTokenReserva("AB123CD|42|2|2026-06-15T14:00"));
        assertFalse(QrTokenUtil.pareceTokenReserva(""));
        assertFalse(QrTokenUtil.pareceTokenReserva(null));
    }

    @Test
    void reservaApiDto_exponeQrTokenYCodigoQrFirmadoUnificados() {
        ReservaId id = new ReservaId("AC789DE", 15, 3, LocalDateTime.of(2026, 9, 10, 18, 0));
        Reserva activa = new Reserva();
        activa.setId(id);
        activa.setEstado(EstadoReserva.PENDIENTE);

        ReservaApiDTO dto = ReservaApiDTO.fromEntity(activa);
        assertNotNull(dto);
        assertNotNull(dto.getQrToken());
        assertEquals(dto.getQrToken(), dto.getCodigoQrFirmado());
        assertFalse(dto.getQrToken().contains("AC789DE"));

        ReservaId decodificado = QrTokenUtil.validarYDecodificar(dto.getQrToken());
        assertEquals("AC789DE", decodificado.getPatenteVehiculo());
        assertEquals(15, decodificado.getNumeroUsuario());
        assertEquals(3, decodificado.getNumeroTipoEstadia());

        Reserva cancelada = new Reserva();
        cancelada.setId(id);
        cancelada.setEstado(EstadoReserva.CANCELADA);
        ReservaApiDTO dtoCancelada = ReservaApiDTO.fromEntity(cancelada);
        assertNull(dtoCancelada.getQrToken());
        assertNull(dtoCancelada.getCodigoQrFirmado());
    }
}
