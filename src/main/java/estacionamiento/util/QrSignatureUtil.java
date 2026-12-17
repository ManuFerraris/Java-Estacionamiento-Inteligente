package estacionamiento.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Properties;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import estacionamiento.domain.claves.ReservaId;

/**
 * Utilidad criptográfica para firmar y validar Pases QR de Reservas y Mensualistas
 * mediante HMAC-SHA256 truncado a 16 caracteres hexadecimales (64 bits) con verificación
 * en tiempo constante (SEC-08).
 */
public final class QrSignatureUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int HMAC_HEX_LENGTH = 16;
    private static final String DEV_FALLBACK_SECRET = "DEV-LOCAL-QR-HMAC-SECRET-CAMBIAR-EN-PRODUCCION-2026";
    private static final String CONFIGURED_SECRET = cargarSecretoConfigurado();

    private QrSignatureUtil() {}

    public static final class QrMensualistaPayload {
        private final int idUsuario;
        private final int codigoPlan;
        private final String patente;

        public QrMensualistaPayload(int idUsuario, int codigoPlan, String patente) {
            this.idUsuario = idUsuario;
            this.codigoPlan = codigoPlan;
            this.patente = patente;
        }

        public int getIdUsuario() {
            return idUsuario;
        }

        public int getCodigoPlan() {
            return codigoPlan;
        }

        public String getPatente() {
            return patente;
        }
    }

    private static String cargarSecretoConfigurado() {
        String envSecret = System.getenv("QR_SIGNING_SECRET");
        if (envSecret != null && !envSecret.trim().isEmpty()) {
            return envSecret.trim();
        }

        try (InputStream input = QrSignatureUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                Properties props = new Properties();
                props.load(input);
                String propSecret = props.getProperty("qr.signing.secret");
                if (propSecret != null && !propSecret.trim().isEmpty()) {
                    return propSecret.trim();
                }
            }
        } catch (Exception e) {
            AppLogger.error("Error leyendo qr.signing.secret desde config.properties", e);
        }

        String dbUrlProd = System.getenv("DB_URL");
        if (dbUrlProd != null && !dbUrlProd.trim().isEmpty()) {
            // En producción (DB_URL definida), fallar de forma cerrada si falta QR_SIGNING_SECRET
            AppLogger.error("QR_SIGNING_SECRET no configurado en entorno de producción.", null);
            return null;
        }

        AppLogger.info("[WARN] QR_SIGNING_SECRET / qr.signing.secret no configurado; usando clave de desarrollo local para firmas QR.");
        return DEV_FALLBACK_SECRET;
    }

    private static String resolverSecreto(String secretOverride) {
        String s = (secretOverride != null) ? secretOverride : CONFIGURED_SECRET;
        if (s == null || s.trim().isEmpty()) {
            throw new IllegalStateException("La clave secreta de firma QR (QR_SIGNING_SECRET) no está configurada.");
        }
        return s.trim();
    }

    public static String calcularFirmaHmac16(String payload, String secret) {
        if (payload == null || payload.isEmpty()) {
            throw new IllegalArgumentException("El contenido del QR no puede estar vacío.");
        }
        String clave = resolverSecreto(secret);
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(clave.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(HMAC_HEX_LENGTH);
            for (int i = 0; i < HMAC_HEX_LENGTH / 2; i++) {
                hex.append(String.format("%02x", digest[i] & 0xff));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular la firma HMAC-SHA256 del Pase QR.", e);
        }
    }

    public static boolean verificarFirma(String payload, String firmaRecibida, String secret) {
        if (payload == null || payload.isEmpty() || firmaRecibida == null) {
            return false;
        }
        String firmaNormalizada = firmaRecibida.trim().toLowerCase();
        if (firmaNormalizada.length() != HMAC_HEX_LENGTH || !firmaNormalizada.matches("^[0-9a-f]{16}$")) {
            return false;
        }
        String firmaEsperada = calcularFirmaHmac16(payload, secret);
        return MessageDigest.isEqual(
            firmaEsperada.getBytes(StandardCharsets.UTF_8),
            firmaNormalizada.getBytes(StandardCharsets.UTF_8)
        );
    }

    // ==================== QR RESERVA ====================

    public static String firmarQrReserva(ReservaId id) {
        if (id == null) {
            throw new IllegalArgumentException("El identificador de reserva es obligatorio para generar el Pase QR.");
        }
        return firmarQrReserva(
            id.getPatenteVehiculo(),
            id.getNumeroUsuario(),
            id.getNumeroTipoEstadia(),
            id.getFechaDesde(),
            null
        );
    }

    public static String firmarQrReserva(String patente, int numeroUsuario, int numeroTipoEstadia, LocalDateTime fechaDesde) {
        return firmarQrReserva(patente, numeroUsuario, numeroTipoEstadia, fechaDesde, null);
    }

    public static String firmarQrReserva(
            String patente,
            int numeroUsuario,
            int numeroTipoEstadia,
            LocalDateTime fechaDesde,
            String secretOverride) {
        if (patente == null || patente.trim().isEmpty() || fechaDesde == null) {
            throw new IllegalArgumentException("Patente y fechaDesde son obligatorios para firmar el Pase QR de reserva.");
        }
        String patenteNorm = patente.trim().toUpperCase();
        String payload = patenteNorm + "|" + numeroUsuario + "|" + numeroTipoEstadia + "|" + fechaDesde.toString();
        String firma = calcularFirmaHmac16(payload, secretOverride);
        return payload + "|" + firma;
    }

    public static ReservaId validarYParsearQrReserva(String codigoQR) {
        return validarYParsearQrReserva(codigoQR, null);
    }

    public static ReservaId validarYParsearQrReserva(String codigoQR, String secretOverride) {
        if (codigoQR == null || codigoQR.trim().isEmpty()) {
            throw new IllegalArgumentException("El Pase QR de reserva está vacío.");
        }
        String[] partes = codigoQR.trim().split("\\|");
        if (partes.length != 5) {
            throw new IllegalArgumentException(
                "Pase QR de reserva inválido o sin firma digital verificable."
            );
        }

        String patente = partes[0].trim().toUpperCase();
        String strUsuario = partes[1].trim();
        String strTipo = partes[2].trim();
        String strFecha = partes[3].trim();
        String firmaRecibida = partes[4].trim();

        int numeroUsuario;
        int numeroTipoEstadia;
        LocalDateTime fechaDesde;
        try {
            numeroUsuario = Integer.parseInt(strUsuario);
            numeroTipoEstadia = Integer.parseInt(strTipo);
            fechaDesde = LocalDateTime.parse(strFecha);
        } catch (Exception e) {
            throw new IllegalArgumentException("El Pase QR de reserva contiene datos malformados.");
        }

        String payloadCanonico = patente + "|" + numeroUsuario + "|" + numeroTipoEstadia + "|" + fechaDesde.toString();
        if (!verificarFirma(payloadCanonico, firmaRecibida, secretOverride)) {
            throw new SecurityException("Firma digital del Pase QR de reserva inválida o adulterada.");
        }

        return new ReservaId(patente, numeroUsuario, numeroTipoEstadia, fechaDesde);
    }

    // ==================== QR MENSUALISTA ====================

    public static String firmarQrMensualista(int idUsuario, int codigoPlan, String patente) {
        return firmarQrMensualista(idUsuario, codigoPlan, patente, null);
    }

    public static String firmarQrMensualista(int idUsuario, int codigoPlan, String patente, String secretOverride) {
        if (patente == null || patente.trim().isEmpty()) {
            throw new IllegalArgumentException("La patente es obligatoria para firmar el Pase QR mensualista.");
        }
        String patenteNorm = patente.trim().toUpperCase();
        String payload = "SUSC|" + idUsuario + "|" + codigoPlan + "|" + patenteNorm;
        String firma = calcularFirmaHmac16(payload, secretOverride);
        return payload + "|" + firma;
    }

    public static QrMensualistaPayload validarYParsearQrMensualista(String codigoQR) {
        return validarYParsearQrMensualista(codigoQR, null);
    }

    public static QrMensualistaPayload validarYParsearQrMensualista(String codigoQR, String secretOverride) {
        if (codigoQR == null || codigoQR.trim().isEmpty()) {
            throw new IllegalArgumentException("El Pase QR mensualista está vacío.");
        }
        String[] partes = codigoQR.trim().split("\\|");
        if (partes.length != 5 || !"SUSC".equalsIgnoreCase(partes[0].trim())) {
            throw new IllegalArgumentException(
                "Pase QR mensualista inválido o sin firma digital verificable (esperado: SUSC|ID_USUARIO|CODIGO_PLAN|PATENTE|FIRMA)."
            );
        }

        int idUsuario;
        int codigoPlan;
        String patente = partes[3].trim().toUpperCase();
        String firmaRecibida = partes[4].trim();

        try {
            idUsuario = Integer.parseInt(partes[1].trim());
            codigoPlan = Integer.parseInt(partes[2].trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El Pase QR mensualista contiene identificadores inválidos.");
        }

        if (patente.isEmpty()) {
            throw new IllegalArgumentException("El Pase QR mensualista no contiene una patente válida.");
        }

        String payloadCanonico = "SUSC|" + idUsuario + "|" + codigoPlan + "|" + patente;
        if (!verificarFirma(payloadCanonico, firmaRecibida, secretOverride)) {
            throw new SecurityException("Firma digital del Pase QR mensualista inválida o adulterada.");
        }

        return new QrMensualistaPayload(idUsuario, codigoPlan, patente);
    }
}
