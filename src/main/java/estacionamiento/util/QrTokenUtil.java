package estacionamiento.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Properties;
import java.util.regex.Pattern;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import estacionamiento.domain.claves.ReservaId;

/**
 * Utilidad criptográfica para generar y validar tokens QR compactos y opacos de acceso a reservas.
 *
 * <p>Formato URL-safe: {@code Base64URL(payload) + "." + Base64URL(HMAC-SHA256)} (sin padding {@code =}),
 * evitando exponer la clave compuesta ({@code PATENTE|ID_USUARIO|ID_TIPO|FECHA}) en texto plano dentro del QR
 * y utilizando firma HMAC-SHA256 completa (256 bits) verificada en tiempo constante ({@link MessageDigest#isEqual}).</p>
 *
 * <p>Orden de resolución del secreto:</p>
 * <ol>
 *   <li>Variable de entorno {@code QR_SIGNING_SECRET}</li>
 *   <li>Propiedad {@code qr.signing.secret} en {@code config.properties}</li>
 *   <li>Derivación SHA-256 desde {@code JWT_SECRET} / {@code jwt.secret} con salt de dominio {@code "qr-access-v1"}</li>
 *   <li>Fail-closed en producción (si existe {@code DB_URL} sin secreto configurado); clave derivada local solo en desarrollo.</li>
 * </ol>
 */
public final class QrTokenUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int HMAC_BYTES_LENGTH = 32;
    private static final String DOMAIN_SALT = "qr-access-v1";
    private static final String DEV_FALLBACK_SEED = "DEV-LOCAL-QR-ACCESS-SECRET-CAMBIAR-EN-PROD-2026!";

    private static final Pattern PATRON_TOKEN_COMPACTO = Pattern.compile("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$");
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();

    private static final SecretResolution SECRET_RESOLUTION = cargarClaveConfigurada();

    private QrTokenUtil() {}

    private static final class SecretResolution {
        final byte[] keyBytes;
        final String source;

        SecretResolution(byte[] keyBytes, String source) {
            this.keyBytes = keyBytes;
            this.source = source;
        }
    }

    private static Properties cargarConfigProperties() {
        Properties props = new Properties();
        try (InputStream input = QrTokenUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                props.load(input);
            }
        } catch (Exception e) {
            AppLogger.error("Error leyendo config.properties en QrTokenUtil", e);
        }
        return props;
    }

    private static byte[] derivarConSaltDominio(String secretoBase) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] input = (secretoBase + ":" + DOMAIN_SALT).getBytes(StandardCharsets.UTF_8);
            return digest.digest(input);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo derivar la clave criptográfica de QR.", e);
        }
    }

    private static SecretResolution cargarClaveConfigurada() {
        String envQr = System.getenv("QR_SIGNING_SECRET");
        if (envQr != null && !envQr.trim().isEmpty()) {
            AppLogger.info("QrTokenUtil inicializado usando variable de entorno QR_SIGNING_SECRET.");
            return new SecretResolution(envQr.trim().getBytes(StandardCharsets.UTF_8), "ENV:QR_SIGNING_SECRET");
        }

        Properties props = cargarConfigProperties();
        String propQr = props.getProperty("qr.signing.secret");
        if (propQr != null && !propQr.trim().isEmpty()) {
            AppLogger.info("QrTokenUtil inicializado usando propiedad qr.signing.secret de config.properties.");
            return new SecretResolution(propQr.trim().getBytes(StandardCharsets.UTF_8), "PROP:qr.signing.secret");
        }

        String envJwt = System.getenv("JWT_SECRET");
        if (envJwt != null && !envJwt.trim().isEmpty()) {
            AppLogger.info("QrTokenUtil inicializado derivando clave desde JWT_SECRET con salt '" + DOMAIN_SALT + "'.");
            return new SecretResolution(derivarConSaltDominio(envJwt.trim()), "DERIVED:ENV_JWT_SECRET+" + DOMAIN_SALT);
        }

        String propJwt = props.getProperty("jwt.secret");
        if (propJwt != null && !propJwt.trim().isEmpty()) {
            AppLogger.info("QrTokenUtil inicializado derivando clave desde jwt.secret con salt '" + DOMAIN_SALT + "'.");
            return new SecretResolution(derivarConSaltDominio(propJwt.trim()), "DERIVED:PROP_JWT_SECRET+" + DOMAIN_SALT);
        }

        String dbUrlProd = System.getenv("DB_URL");
        if (dbUrlProd != null && !dbUrlProd.trim().isEmpty()) {
            AppLogger.error("QR_SIGNING_SECRET (y JWT_SECRET) no configurado en producción. Modo fail-closed activo.", null);
            return new SecretResolution(null, "UNCONFIGURED_FAIL_CLOSED");
        }

        AppLogger.warn("QR_SIGNING_SECRET / JWT_SECRET no configurados; usando clave derivada local de desarrollo para QrTokenUtil.");
        return new SecretResolution(derivarConSaltDominio(DEV_FALLBACK_SEED), "DEV_FALLBACK+" + DOMAIN_SALT);
    }

    /**
     * Devuelve el origen no sensible de la clave activa (útil para diagnóstico y auditoría).
     */
    public static String describirOrigenSecreto() {
        return SECRET_RESOLUTION.source;
    }

    /**
     * Indica si una cadena cruda escaneada tiene la forma de un token QR compacto ({@code payload.hmac})
     * y no la de una patente suelta ni un QR mensualista ({@code SUSC|...}).
     */
    public static boolean pareceTokenReserva(String valor) {
        if (valor == null) {
            return false;
        }
        String limpio = valor.trim();
        return !limpio.isEmpty() && PATRON_TOKEN_COMPACTO.matcher(limpio).matches();
    }

    /**
     * Genera un token QR compacto y firmado ({@code Base64URL(payload) + "." + Base64URL(hmac)}) para una reserva.
     */
    public static String generarToken(ReservaId id) {
        return generarTokenConClave(id, obtenerClaveActiva());
    }

    /**
     * Variante parametrizable con secreto explícito (para tests unitarios y rotación controlada).
     */
    public static String generarToken(ReservaId id, String secretOverride) {
        if (secretOverride == null || secretOverride.trim().isEmpty()) {
            throw new IllegalArgumentException("El secreto de firma QR no puede estar vacío.");
        }
        return generarTokenConClave(id, secretOverride.trim().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Valida la firma HMAC-SHA256 en tiempo constante y decodifica el token QR compacto en un {@link ReservaId}.
     *
     * @throws IllegalArgumentException si el token está vacío, es texto plano legacy ({@code PATENTE|...}) o tiene formato inválido
     * @throws SecurityException        si la firma es inválida, truncada o el payload fue adulterado
     */
    public static ReservaId validarYDecodificar(String token) {
        return validarYDecodificarConClave(token, obtenerClaveActiva());
    }

    /**
     * Variante parametrizable con secreto explícito (para tests unitarios y rotación controlada).
     */
    public static ReservaId validarYDecodificar(String token, String secretOverride) {
        if (secretOverride == null || secretOverride.trim().isEmpty()) {
            throw new IllegalArgumentException("El secreto de firma QR no puede estar vacío.");
        }
        return validarYDecodificarConClave(token, secretOverride.trim().getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] obtenerClaveActiva() {
        if (SECRET_RESOLUTION.keyBytes == null || SECRET_RESOLUTION.keyBytes.length == 0) {
            throw new IllegalStateException(
                "QR_SIGNING_SECRET no está configurado en el servidor (modo fail-closed)."
            );
        }
        return SECRET_RESOLUTION.keyBytes;
    }

    private static String generarTokenConClave(ReservaId id, byte[] keyBytes) {
        if (id == null
                || id.getPatenteVehiculo() == null || id.getPatenteVehiculo().trim().isEmpty()
                || id.getNumeroUsuario() <= 0
                || id.getNumeroTipoEstadia() <= 0
                || id.getFechaDesde() == null) {
            throw new IllegalArgumentException("Los datos de la reserva son incompletos para emitir el Pase QR.");
        }

        String patente = id.getPatenteVehiculo().trim().toUpperCase();
        String payloadPlano = patente + "|" + id.getNumeroUsuario() + "|"
                + id.getNumeroTipoEstadia() + "|" + id.getFechaDesde().toString();

        String encodedPayload = BASE64_URL_ENCODER.encodeToString(payloadPlano.getBytes(StandardCharsets.UTF_8));
        byte[] hmacBytes = calcularHmacSha256(encodedPayload, keyBytes);
        String encodedHmac = BASE64_URL_ENCODER.encodeToString(hmacBytes);

        return encodedPayload + "." + encodedHmac;
    }

    private static ReservaId validarYDecodificarConClave(String token, byte[] keyBytes) {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("El código QR está vacío.");
        }

        String limpio = token.trim();
        if (limpio.contains("|") || !PATRON_TOKEN_COMPACTO.matcher(limpio).matches()) {
            throw new IllegalArgumentException(
                "Formato de Pase QR inválido o no firmado. Presentá un Pase QR oficial actualizado."
            );
        }

        int punto = limpio.indexOf('.');
        String encodedPayload = limpio.substring(0, punto);
        String encodedHmac = limpio.substring(punto + 1);

        byte[] firmaRecibida;
        try {
            firmaRecibida = BASE64_URL_DECODER.decode(encodedHmac);
        } catch (IllegalArgumentException e) {
            throw new SecurityException("Firma del Pase QR malformada o alterada.");
        }

        if (firmaRecibida.length != HMAC_BYTES_LENGTH) {
            throw new SecurityException("Firma del Pase QR truncada o de longitud inválida.");
        }

        byte[] firmaEsperada = calcularHmacSha256(encodedPayload, keyBytes);
        if (!MessageDigest.isEqual(firmaEsperada, firmaRecibida)) {
            throw new SecurityException("Firma del Pase QR inválida o adulterada. Acceso denegado.");
        }

        String payloadPlano;
        try {
            byte[] payloadBytes = BASE64_URL_DECODER.decode(encodedPayload);
            payloadPlano = new String(payloadBytes, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El contenido del Pase QR no pudo decodificarse.");
        }

        String[] partes = payloadPlano.split("\\|");
        if (partes.length != 4) {
            throw new IllegalArgumentException("El contenido interno del Pase QR es inválido.");
        }

        try {
            String patente = partes[0].trim().toUpperCase();
            int numeroUsuario = Integer.parseInt(partes[1].trim());
            int numeroTipoEstadia = Integer.parseInt(partes[2].trim());
            LocalDateTime fechaDesde = LocalDateTime.parse(partes[3].trim());

            if (patente.isEmpty()) {
                throw new IllegalArgumentException("La patente dentro del Pase QR es inválida.");
            }
            return new ReservaId(patente, numeroUsuario, numeroTipoEstadia, fechaDesde);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Los datos internos del Pase QR no son válidos.");
        }
    }

    private static byte[] calcularHmacSha256(String data, byte[] keyBytes) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(keyBytes, HMAC_ALGORITHM);
            mac.init(keySpec);
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Error calculando firma HMAC-SHA256 del Pase QR.", e);
        }
    }
}
