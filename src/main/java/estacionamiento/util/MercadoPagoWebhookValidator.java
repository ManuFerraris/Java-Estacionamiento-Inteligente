package estacionamiento.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// Para dejar la version del sdk que tenemos ahora que sabemos que funciona
// y tambien que con la version 3.7.0 del sdk daban errores los imports, creamos de forma local
// la logica de ´MercadoPagoWebhookValidator´ del repo de github que nos paso el profe

public final class MercadoPagoWebhookValidator {

    private static final Pattern DIGITS_REGEX = Pattern.compile("^\\d+$");

    private MercadoPagoWebhookValidator() {}

    public static void validate(String xSignature, String xRequestId, String dataId, String secret, Duration tolerance)
            throws InvalidSignatureException {
        Objects.requireNonNull(secret, "La clave secreta del webhook no puede ser null");

        String signature = normalize(xSignature);
        String requestId = normalize(xRequestId);
        String normalizedDataId = normalize(dataId);

        if (signature == null) {
            throw new InvalidSignatureException("Falta el header x-signature");
        }

        Map<String, String> parts = parseHeader(signature);
        String timestamp = parts.get("ts");
        String receivedHash = parts.get("v1");

        if (timestamp == null || !DIGITS_REGEX.matcher(timestamp).matches()) {
            throw new InvalidSignatureException("Timestamp inválido o ausente en x-signature");
        }
        if (receivedHash == null) {
            throw new InvalidSignatureException("Hash v1 ausente en x-signature");
        }

        String manifest = buildManifest(normalizedDataId, requestId, timestamp);
        String computedHash = computeHmacHex(secret, manifest);

        if (!constantTimeEquals(computedHash, receivedHash)) {
            throw new InvalidSignatureException("La firma HMAC no coincide");
        }

        if (tolerance != null) {
            long tsMs = Long.parseLong(timestamp) * 1000L;
            long nowMs = Instant.now().toEpochMilli();
            if (Math.abs(nowMs - tsMs) > tolerance.toMillis()) {
                throw new InvalidSignatureException("Timestamp fuera de la ventana de tolerancia");
            }
        }
    }

    private static String normalize(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Map<String, String> parseHeader(String header) {
        Map<String, String> map = new HashMap<>();
        for (String part : header.split(",")) {
            int eq = part.indexOf('=');
            if (eq <= 0 || eq == part.length() - 1) continue;
            String key = part.substring(0, eq).trim().toLowerCase();
            String value = part.substring(eq + 1).trim();
            if (!key.isEmpty() && !value.isEmpty()) {
                map.put(key, value);
            }
        }
        return map;
    }

    private static String buildManifest(String dataId, String requestId, String timestamp) {
        StringBuilder sb = new StringBuilder();
        if (dataId != null) {
            sb.append("id:").append(dataId).append(';');
        }
        if (requestId != null) {
            sb.append("request-id:").append(requestId).append(';');
        }
        sb.append("ts:").append(timestamp).append(';');
        return sb.toString();
    }

    private static String computeHmacHex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hashBytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 no disponible en esta JVM", e);
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static class InvalidSignatureException extends Exception {
        private static final long serialVersionUID = 1L;
        public InvalidSignatureException(String message) {
            super(message);
        }
    }
    
    public static void main(String[] args) {
        String otraClave = "PEGA_ACA_LA_OTRA_CLAVE";
        try {
            validate(
                "ts=1796695035,v1=2465421b066c12a6ba675a68f3236d0004ff70ca84bb8e2bdc6187835e2630ca",
                "3cf0bd3d-130e-92d6-835c-11f3090cb211",
                "192874797821",
                otraClave,
                null // sin chequeo de hora porque es un evento ya capturado
            );
            System.out.println("COINCIDE! Esta es la clave que usó Mercado Pago.");
        } catch (Exception e) {
            System.out.println("Tampoco coincide: " + e.getMessage());
        }
    }
    
}

