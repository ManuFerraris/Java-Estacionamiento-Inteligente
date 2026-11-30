package estacionamiento.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.OneToMany;

@Entity
@Table(name="usuario")
public class Usuario {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name="numero") 
	private Integer numero;
	
	@Column(name="nombre", nullable = false)
	private String nombre;
	
	@Column(name="apellido", nullable = false)
	private String apellido;
	
	@Column(name="numero_telefono", nullable = false)
	private String numeroTelefono;
	
	@Column(name="direccion", nullable = false)
	private String direccion;
	
	@Column(name="mail", nullable = false)
	private String mail;
	
	@Column(name="mail_recuperacion", nullable = true)
	private String mailRecuperacion;
	
	@Column(name="fecha_baja", nullable = true)
	private LocalDate fechaBaja;
	
	@Column(name="nombre_usuario", nullable = false)
	private String nombreUsuario;
	
	@Column(name="contrasenia", nullable = false)
	private String contrasenia;
	
	@Enumerated(EnumType.STRING) 
	@Column(name="rol", columnDefinition = "VARCHAR(30)", nullable=false)
	private RolesUsuario rol;
	
	@OneToMany(mappedBy = "usuario", targetEntity = Suscripcion.class)
	private List<Suscripcion> suscripciones;

	@OneToMany(mappedBy = "usuario", targetEntity = Reserva.class)
	private List<Reserva> reservas;
	
	// Creol La lista de vehiculos que le pertenecen al usuario
    @OneToMany(mappedBy = "usuario", targetEntity = Vehiculo.class)
    private List<Vehiculo> misVehiculos;
    
    @OneToMany(mappedBy = "usuario", targetEntity = AsignacionCochera.class)
    private List<AsignacionCochera> asignacionesCochera;
    
    @Column(name = "token_recuperacion", length = 100, nullable = true)
    private String tokenRecuperacion;

    @Column(name = "token_expiracion", nullable = true)
    private LocalDateTime tokenExpiracion;
    
	public Usuario() {
	}

	public Usuario(Integer numero, String nombre, String apellido, String numeroTelefono
			, String direccion, String mail, String mailRecuperacion
			, LocalDate fechaBaja,String nombreUsuario, String contrasenia) {
		this.nombre = nombre;
		this.numero = numero;
		this.apellido = apellido;
		this.numeroTelefono = numeroTelefono;
		this.direccion = direccion;
		this.mail = mail;
		this.mailRecuperacion = mailRecuperacion;
		this.fechaBaja = fechaBaja;
		this.nombreUsuario = nombreUsuario;
		this.contrasenia = contrasenia;
	}

	public Integer getNumero() {
		return numero;
	}

	public void setNumero(Integer numero) {
		this.numero = numero;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getApellido() {
		return apellido;
	}

	public void setApellido(String apellido) {
		this.apellido = apellido;
	}

	public String getNumeroTelefono() {
		return numeroTelefono;
	}

	public void setNumeroTelefono(String numeroTelefono) {
		this.numeroTelefono = numeroTelefono;
	}

	public String getDireccion() {
		return direccion;
	}

	public void setDireccion(String direccion) {
		this.direccion = direccion;
	}

	public String getMail() {
		return mail;
	}

	public String getMailRecuperacion() {
		return mailRecuperacion;
	}

	public void setMailRecuperacion(String mailRecuperacion) {
		this.mailRecuperacion = mailRecuperacion;
	}

	public void setMail(String mail) {
		this.mail = mail;
	}

	public LocalDate getFechaBaja() {
		return fechaBaja;
	}

	public void setFechaBaja(LocalDate fechaBaja) {
		this.fechaBaja = fechaBaja;
	}

	public String getNombreUsuario() {
		return nombreUsuario;
	}

	public void setNombreUsuario(String nombreUsuario) {
		this.nombreUsuario = nombreUsuario;
	}

	public String getContrasenia() {
		return contrasenia;
	}

	public void setContrasenia(String contrasenia) {
		this.contrasenia = contrasenia;
	}

	public RolesUsuario getRol() {
		return rol;
	}

	public void setRol(RolesUsuario rol) {
		this.rol = rol;
	}

	public List<Suscripcion> getSuscripciones() {
		return suscripciones;
	}

	public void setSuscripciones(List<Suscripcion> suscripciones) {
		this.suscripciones = suscripciones;
	}

	public List<Reserva> getReservas() {
		return reservas;
	}

	public void setReservas(List<Reserva> reservas) {
		this.reservas = reservas;
	}

	public List<Vehiculo> getMisVehiculos() {
		return misVehiculos;
	}

	public void setMisVehiculos(List<Vehiculo> misVehiculos) {
		this.misVehiculos = misVehiculos;
	}
	
	public List<AsignacionCochera> getAsignacionesCochera() {
		return asignacionesCochera;
	}

	public void setAsignacionesCochera(List<AsignacionCochera> asignacionesCochera) {
		this.asignacionesCochera = asignacionesCochera;
	}

	public String getTokenRecuperacion() {
		return tokenRecuperacion;
	}

	public void setTokenRecuperacion(String tokenRecuperacion) {
		this.tokenRecuperacion = tokenRecuperacion;
	}

	public LocalDateTime getTokenExpiracion() {
		return tokenExpiracion;
	}

	public void setTokenExpiracion(LocalDateTime tokenExpiracion) {
		this.tokenExpiracion = tokenExpiracion;
	}

}
