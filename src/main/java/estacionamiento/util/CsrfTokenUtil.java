package estacionamiento.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Utilidad para el Synchronizer Token Pattern (protección anti-CSRF).
 * Genera tokens criptográficos de 256 bits por sesión y los valida en tiempo constante.
 */
public final class CsrfTokenUtil {

    public static final String SESSION_ATTR = "csrfToken";
    public static final String PARAM_NAME = "_csrf";
    public static final String HEADER_NAME = "X-CSRF-Token";

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private CsrfTokenUtil() {}

    public static String generarToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Obtiene el token CSRF actual de la sesión o genera uno nuevo si no existe.
     */
    public static String obtenerOCrearToken(HttpSession session) {
        if (session == null) {
            return "";
        }
        Object existente = session.getAttribute(SESSION_ATTR);
        if (existente instanceof String token && !token.isEmpty()) {
            return token;
        }
        String nuevo = generarToken();
        session.setAttribute(SESSION_ATTR, nuevo);
        return nuevo;
    }

    /**
     * Rota el token CSRF dentro de la sesión actual (recomendado tras cambios de privilegio o clave).
     */
    public static String rotarToken(HttpSession session) {
        if (session == null) {
            return "";
        }
        String nuevo = generarToken();
        session.setAttribute(SESSION_ATTR, nuevo);
        return nuevo;
    }

    /**
     * Valida en tiempo constante el token enviado en el parámetro {@code _csrf} o header {@code X-CSRF-Token}
     * contra el token almacenado en {@link HttpSession}.
     */
    public static boolean validarPeticion(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object esperadoObj = session.getAttribute(SESSION_ATTR);
        if (!(esperadoObj instanceof String esperado) || esperado.isEmpty()) {
            return false;
        }

        String recibido = request.getParameter(PARAM_NAME);
        if (recibido == null || recibido.trim().isEmpty()) {
            recibido = request.getHeader(HEADER_NAME);
        }
        if (recibido == null || recibido.trim().isEmpty()) {
            return false;
        }

        return comparacionTiempoConstante(esperado, recibido.trim());
    }

    public static boolean comparacionTiempoConstante(String esperado, String recibido) {
        if (esperado == null || recibido == null || esperado.isEmpty() || recibido.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(
            esperado.getBytes(StandardCharsets.UTF_8),
            recibido.getBytes(StandardCharsets.UTF_8)
        );
    }
}
