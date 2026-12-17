package estacionamiento.util;

import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Properties;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.exceptions.TokenExpiredException;
import com.auth0.jwt.interfaces.DecodedJWT;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Utilidad criptográfica para emisión y validación de Access Tokens JWT (HMAC-SHA256)
 * consumidos por clientes stateless bajo {@code /api/v1/*}.
 * Utiliza {@code com.auth0:java-jwt} (comparación en tiempo constante de firma HMAC).
 */
public final class JwtUtil {

    public static final String ISSUER = "smart-parking-api";
    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_ROL = "rol";
    public static final String ATTR_USER_ID = "jwtUserId";
    public static final String ATTR_USERNAME = "jwtUsername";
    public static final String ATTR_ROL = "jwtRol";

    private static final long DEFAULT_EXPIRATION_MINUTES = 60L;
    private static final String DEV_FALLBACK_SECRET = "DEV-LOCAL-JWT-SECRET-MIN-32-BYTES-CAMBIAR-EN-PROD-2026!";

    private static final String CONFIGURED_SECRET = cargarSecretoConfigurado();
    private static final long CONFIGURED_EXPIRATION_MINUTES = cargarExpiracionMinutos();

    private JwtUtil() {}

    public static final class JwtClaims {
        private final Integer userId;
        private final String username;
        private final RolesUsuario rol;
        private final Instant issuedAt;
        private final Instant expiresAt;

        public JwtClaims(Integer userId, String username, RolesUsuario rol, Instant issuedAt, Instant expiresAt) {
            this.userId = userId;
            this.username = username;
            this.rol = rol;
            this.issuedAt = issuedAt;
            this.expiresAt = expiresAt;
        }

        public Integer getUserId() {
            return userId;
        }

        public String getUsername() {
            return username;
        }

        public RolesUsuario getRol() {
            return rol;
        }

        public Instant getIssuedAt() {
            return issuedAt;
        }

        public Instant getExpiresAt() {
            return expiresAt;
        }
    }

    private static Properties cargarConfigProperties() {
        Properties props = new Properties();
        try (InputStream input = JwtUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                props.load(input);
            }
        } catch (Exception e) {
            AppLogger.error("Error leyendo config.properties en JwtUtil", e);
        }
        return props;
    }

    private static String cargarSecretoConfigurado() {
        String envSecret = System.getenv("JWT_SECRET");
        if (envSecret != null && !envSecret.trim().isEmpty()) {
            return envSecret.trim();
        }

        Properties props = cargarConfigProperties();
        String propSecret = props.getProperty("jwt.secret");
        if (propSecret != null && !propSecret.trim().isEmpty()) {
            return propSecret.trim();
        }

        String dbUrlProd = System.getenv("DB_URL");
        if (dbUrlProd != null && !dbUrlProd.trim().isEmpty()) {
            AppLogger.error("JWT_SECRET no configurado en entorno de producción.", null);
            return null;
        }

        AppLogger.info("[WARN] JWT_SECRET / jwt.secret no configurado; usando clave de desarrollo local para JWT.");
        return DEV_FALLBACK_SECRET;
    }

    private static long cargarExpiracionMinutos() {
        String raw = System.getenv("JWT_EXPIRATION_MINUTES");
        if (raw == null || raw.trim().isEmpty()) {
            raw = cargarConfigProperties().getProperty("jwt.expiration.minutes");
        }
        if (raw != null && !raw.trim().isEmpty()) {
            try {
                long parsed = Long.parseLong(raw.trim());
                if (parsed >= 5L && parsed <= 1440L) {
                    return parsed;
                }
            } catch (NumberFormatException ignored) {
                // Usa valor por defecto
            }
        }
        return DEFAULT_EXPIRATION_MINUTES;
    }

    private static String resolverSecreto(String secretOverride) {
        String s = (secretOverride != null) ? secretOverride : CONFIGURED_SECRET;
        if (s == null || s.trim().isEmpty()) {
            throw new IllegalStateException("La clave secreta JWT (JWT_SECRET) no está configurada.");
        }
        return s.trim();
    }

    public static long getExpirationSeconds() {
        return CONFIGURED_EXPIRATION_MINUTES * 60L;
    }

    public static String generarToken(Usuario usuario) {
        return generarToken(usuario, Clock.systemUTC(), null, CONFIGURED_EXPIRATION_MINUTES);
    }

    public static String generarToken(Usuario usuario, Clock clock, String secretOverride, long expirationMinutes) {
        if (usuario == null || usuario.getNumero() == null
                || usuario.getNombreUsuario() == null || usuario.getNombreUsuario().trim().isEmpty()
                || usuario.getRol() == null) {
            throw new IllegalArgumentException("Datos de usuario incompletos para emitir el token JWT.");
        }
        Clock clk = (clock != null) ? clock : Clock.systemUTC();
        long mins = (expirationMinutes > 0) ? expirationMinutes : CONFIGURED_EXPIRATION_MINUTES;
        Instant ahora = clk.instant();
        Instant expiracion = ahora.plusSeconds(mins * 60L);

        Algorithm algorithm = Algorithm.HMAC256(resolverSecreto(secretOverride));
        return JWT.create()
                .withIssuer(ISSUER)
                .withSubject(usuario.getNombreUsuario().trim())
                .withClaim(CLAIM_USER_ID, usuario.getNumero())
                .withClaim(CLAIM_ROL, usuario.getRol().name())
                .withIssuedAt(Date.from(ahora))
                .withExpiresAt(Date.from(expiracion))
                .sign(algorithm);
    }

    public static JwtClaims validarToken(String token) {
        return validarToken(token, null, null);
    }

    public static JwtClaims validarToken(String token, Clock clockOverride, String secretOverride) {
        if (token == null || token.trim().isEmpty()) {
            throw new SecurityException("Token JWT ausente.");
        }

        String limpio = token.trim();
        Algorithm algorithm = Algorithm.HMAC256(resolverSecreto(secretOverride));
        try {
            JWTVerifier verifier = JWT.require(algorithm)
                    .withIssuer(ISSUER)
                    .build();
            DecodedJWT decoded = verifier.verify(limpio);

            Instant iat = decoded.getIssuedAt() != null ? decoded.getIssuedAt().toInstant() : null;
            Instant exp = decoded.getExpiresAt() != null ? decoded.getExpiresAt().toInstant() : null;
            if (exp == null) {
                throw new SecurityException("El token JWT no contiene fecha de expiración.");
            }
            if (clockOverride != null && !exp.isAfter(clockOverride.instant())) {
                throw new SecurityException("Token JWT expirado.");
            }

            Integer userId = decoded.getClaim(CLAIM_USER_ID).asInt();
            String username = decoded.getSubject();
            String rolStr = decoded.getClaim(CLAIM_ROL).asString();
            if (userId == null || userId <= 0 || username == null || username.trim().isEmpty() || rolStr == null) {
                throw new SecurityException("Claims obligatorios ausentes en el token JWT.");
            }

            RolesUsuario rol;
            try {
                rol = RolesUsuario.valueOf(rolStr);
            } catch (IllegalArgumentException e) {
                throw new SecurityException("Rol inválido en el token JWT.");
            }

            return new JwtClaims(userId, username, rol, iat, exp);
        } catch (TokenExpiredException e) {
            throw new SecurityException("Token JWT expirado.");
        } catch (JWTVerificationException e) {
            throw new SecurityException("Token JWT inválido o firma adulterada.");
        }
    }

    public static String extraerBearerToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null) {
            return null;
        }
        String trimmed = authHeader.trim();
        if (trimmed.length() > 7 && trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = trimmed.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }
}
