package estacionamiento.dto.api;

/**
 * Envoltorio estándar de respuesta JSON para todos los endpoints {@code /api/v1/*}.
 */
public class ApiResponse<T> {

    private final boolean ok;
    private final T data;
    private final String error;

    public ApiResponse(boolean ok, T data, String error) {
        this.ok = ok;
        this.data = data;
        this.error = error;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static <T> ApiResponse<T> error(String error) {
        return new ApiResponse<>(false, null, error);
    }

    public boolean isOk() {
        return ok;
    }

    public T getData() {
        return data;
    }

    public String getError() {
        return error;
    }
}
