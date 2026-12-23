package estacionamiento.util;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import estacionamiento.dto.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Helper centralizado para serialización/deserialización JSON en la API REST v1
 * utilizando Gson con adaptadores ISO-8601 para
 * {@link LocalDateTime}, {@link LocalDate} y {@link BigDecimal}.
 */
public final class JsonResponseUtil {

    private static final int MAX_BODY_CHARS = 65536;
    private static final DateTimeFormatter ISO_DATE_TIME = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
            .registerTypeAdapter(LocalDate.class, new LocalDateAdapter())
            .registerTypeAdapter(BigDecimal.class, new BigDecimalAdapter())
            .create();

    private JsonResponseUtil() {}

    public static Gson getGson() {
        return GSON;
    }

    public static String toJson(Object obj) {
        return GSON.toJson(obj);
    }

    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("El cuerpo JSON de la petición no puede estar vacío.");
        }
        try {
            T result = GSON.fromJson(json, clazz);
            if (result == null) {
                throw new IllegalArgumentException("El cuerpo JSON de la petición no es válido.");
            }
            return result;
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("Formato JSON inválido en el cuerpo de la petición.");
        }
    }

    public static <T> T leerBody(HttpServletRequest request, Class<T> clazz) throws IOException {
        if (request == null) {
            throw new IllegalArgumentException("Petición inválida.");
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            char[] buffer = new char[1024];
            int total = 0;
            int read;
            while ((read = reader.read(buffer)) != -1) {
                total += read;
                if (total > MAX_BODY_CHARS) {
                    throw new IllegalArgumentException("El tamaño del cuerpo JSON excede el límite permitido.");
                }
                sb.append(buffer, 0, read);
            }
        }
        return fromJson(sb.toString(), clazz);
    }

    public static void enviarOk(HttpServletResponse response, Object data) throws IOException {
        enviar(response, HttpServletResponse.SC_OK, ApiResponse.ok(data));
    }

    public static void enviarCreado(HttpServletResponse response, Object data) throws IOException {
        enviar(response, HttpServletResponse.SC_CREATED, ApiResponse.ok(data));
    }

    public static void enviarStatus(HttpServletResponse response, int status, Object data) throws IOException {
        enviar(response, status, ApiResponse.ok(data));
    }

    public static void enviarError(HttpServletResponse response, int status, String mensajeError) throws IOException {
        enviar(response, status, ApiResponse.error(mensajeError));
    }

    private static void enviar(HttpServletResponse response, int status, ApiResponse<?> payload) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        if (out != null) {
            out.write(GSON.toJson(payload));
            out.flush();
        }
    }

    private static final class LocalDateTimeAdapter
            implements JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {
        @Override
        public JsonElement serialize(LocalDateTime src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(src.format(ISO_DATE_TIME));
        }

        @Override
        public LocalDateTime deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
                throws JsonParseException {
            try {
                return LocalDateTime.parse(json.getAsString().trim(), ISO_DATE_TIME);
            } catch (Exception e) {
                throw new JsonParseException("Formato de fecha/hora inválido (esperado ISO-8601).", e);
            }
        }
    }

    private static final class LocalDateAdapter
            implements JsonSerializer<LocalDate>, JsonDeserializer<LocalDate> {
        @Override
        public JsonElement serialize(LocalDate src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(src.format(ISO_DATE));
        }

        @Override
        public LocalDate deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
                throws JsonParseException {
            try {
                return LocalDate.parse(json.getAsString().trim(), ISO_DATE);
            } catch (Exception e) {
                throw new JsonParseException("Formato de fecha inválido (esperado yyyy-MM-dd).", e);
            }
        }
    }

    private static final class BigDecimalAdapter
            implements JsonSerializer<BigDecimal>, JsonDeserializer<BigDecimal> {
        @Override
        public JsonElement serialize(BigDecimal src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(src);
        }

        @Override
        public BigDecimal deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context)
                throws JsonParseException {
            try {
                return json.getAsBigDecimal();
            } catch (Exception e) {
                throw new JsonParseException("Valor numérico decimal inválido.", e);
            }
        }
    }
}
