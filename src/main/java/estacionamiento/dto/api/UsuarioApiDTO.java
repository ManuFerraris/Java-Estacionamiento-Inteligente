package estacionamiento.dto.api;

import estacionamiento.domain.Usuario;

/**
 * Proyección segura de {@link Usuario} para respuestas REST (excluye contraseña y tokens internos).
 */
public class UsuarioApiDTO {

    private Integer numero;
    private String nombre;
    private String apellido;
    private String nombreUsuario;
    private String mail;
    private String mailRecuperacion;
    private String direccion;
    private String numeroTelefono;
    private String rol;

    public static UsuarioApiDTO fromEntity(Usuario u) {
        if (u == null) {
            return null;
        }
        UsuarioApiDTO dto = new UsuarioApiDTO();
        dto.numero = u.getNumero();
        dto.nombre = u.getNombre();
        dto.apellido = u.getApellido();
        dto.nombreUsuario = u.getNombreUsuario();
        dto.mail = u.getMail();
        dto.mailRecuperacion = u.getMailRecuperacion();
        dto.direccion = u.getDireccion();
        dto.numeroTelefono = u.getNumeroTelefono();
        dto.rol = (u.getRol() != null) ? u.getRol().name() : null;
        return dto;
    }

    public Integer getNumero() {
        return numero;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public String getNombreUsuario() {
        return nombreUsuario;
    }

    public String getMail() {
        return mail;
    }

    public String getMailRecuperacion() {
        return mailRecuperacion;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getNumeroTelefono() {
        return numeroTelefono;
    }

    public String getRol() {
        return rol;
    }
}
