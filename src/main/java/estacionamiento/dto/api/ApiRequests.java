package estacionamiento.dto.api;

import java.time.LocalDateTime;

/**
 * Contenedores de payload de entrada (request bodies JSON) para los endpoints {@code /api/v1/*}.
 */
public final class ApiRequests {

    private ApiRequests() {}

    public static class LoginRequest {
        private String nombreUsuario;
        private String contrasenia;

        public String getNombreUsuario() { return nombreUsuario; }
        public String getContrasenia() { return contrasenia; }
    }

    public static class RegistroRequest {
        private String nombre;
        private String apellido;
        private String nombreUsuario;
        private String contrasenia;
        private String mail;
        private String mailRecuperacion;
        private String direccion;
        private String numeroTelefono;

        public String getNombre() { return nombre; }
        public String getApellido() { return apellido; }
        public String getNombreUsuario() { return nombreUsuario; }
        public String getContrasenia() { return contrasenia; }
        public String getMail() { return mail; }
        public String getMailRecuperacion() { return mailRecuperacion; }
        public String getDireccion() { return direccion; }
        public String getNumeroTelefono() { return numeroTelefono; }
    }

    public static class VehiculoRequest {
        private String patente;
        private String descripcion;
        private Integer idTipoVehiculo;

        public String getPatente() { return patente; }
        public String getDescripcion() { return descripcion; }
        public Integer getIdTipoVehiculo() { return idTipoVehiculo; }
    }

    public static class CrearReservaRequest {
        private String patente;
        private Integer idCochera;
        private Integer idTipoEstadia;
        private LocalDateTime fechaDesde;
        private LocalDateTime fechaHasta;

        public String getPatente() { return patente; }
        public Integer getIdCochera() { return idCochera; }
        public Integer getIdTipoEstadia() { return idTipoEstadia; }
        public LocalDateTime getFechaDesde() { return fechaDesde; }
        public LocalDateTime getFechaHasta() { return fechaHasta; }
    }

    public static class CancelarReservaRequest {
        private String patente;
        private Integer idTipoEstadia;
        private LocalDateTime fechaDesde;

        public String getPatente() { return patente; }
        public Integer getIdTipoEstadia() { return idTipoEstadia; }
        public LocalDateTime getFechaDesde() { return fechaDesde; }
    }

    public static class PagarPendienteRequest {
        private Integer idPago;

        public Integer getIdPago() { return idPago; }
    }

    public static class CambiarPlanRequest {
        private Integer codigoPlan;

        public Integer getCodigoPlan() { return codigoPlan; }
    }

    public static class PagarSuscripcionPendienteRequest {
        private Integer idPagoSuscripcion;

        public Integer getIdPagoSuscripcion() { return idPagoSuscripcion; }
    }

    public static class ActualizarPerfilRequest {
        private String nombre;
        private String apellido;
        private String numeroTelefono;
        private String direccion;
        private String mail;
        private String mailRecuperacion;
        private String contraseniaActual;

        public String getNombre() { return nombre; }
        public String getApellido() { return apellido; }
        public String getNumeroTelefono() { return numeroTelefono; }
        public String getDireccion() { return direccion; }
        public String getMail() { return mail; }
        public String getMailRecuperacion() { return mailRecuperacion; }
        public String getContraseniaActual() { return contraseniaActual; }
    }

    public static class CambiarContraseniaRequest {
        private String contraseniaActual;
        private String nuevaContrasenia;
        private String confirmarContrasenia;

        public String getContraseniaActual() { return contraseniaActual; }
        public String getNuevaContrasenia() { return nuevaContrasenia; }
        public String getConfirmarContrasenia() { return confirmarContrasenia; }
    }
}
