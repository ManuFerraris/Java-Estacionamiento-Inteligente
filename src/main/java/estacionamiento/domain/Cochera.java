package estacionamiento.domain;

import java.util.List;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.OneToMany;


@Entity()
@Table(name="cochera")
public class Cochera {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name="codigo")
	private Integer codigo;
	
	@Column(name="nombre", nullable=false)
	private String nombre;
	
	@Column(name="direccion", nullable=false)
	private String direccion;
	
	@Column(name="descripcion", nullable=false)
	private String descripcion;
	
	@Column(name = "fecha_baja")
	private java.time.LocalDate fechaBaja;

	@Column(name = "cupo_mensualistas", nullable = false)
	private int cupoMensualistas = 0;

	@Column(name = "latitud", nullable = true)
	private Double latitud;

	@Column(name = "longitud", nullable = true)
	private Double longitud;
	
	@OneToMany(mappedBy = "cochera", targetEntity = Lugar.class)
	private List<Lugar> lugares;
	
	@OneToMany(mappedBy = "cochera", targetEntity = AsignacionCochera.class)
    private List<AsignacionCochera> asignacionesEncargados;

	@OneToMany(mappedBy = "cochera", targetEntity = CocheraTipoEstadia.class)
	private List<CocheraTipoEstadia> cuposPorEstadia;
	
	public Cochera() {}
	
	public Cochera(Integer cod, String nom, String direc, String desc) {
		this.codigo = cod;
		this.nombre = nom;
		this.direccion = direc;
		this.descripcion = desc;
	}

	public Integer getCodigo() {
		return codigo;
	}

	public void setCodigo(Integer codigo) {
		this.codigo = codigo;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getDireccion() {
		return direccion;
	}

	public void setDireccion(String direccion) {
		this.direccion = direccion;
	}

	public String getDescripcion() {
		return descripcion;
	}

	public void setDescripcion(String descripcion) {
		this.descripcion = descripcion;
	}

	public List<Lugar> getLugares() {
		return lugares;
	}

	public void setLugares(List<Lugar> lugares) {
		this.lugares = lugares;
	}

	public List<AsignacionCochera> getAsignacionesEncargados() {
		return asignacionesEncargados;
	}

	public void setAsignacionesEncargados(List<AsignacionCochera> asignacionesEncargados) {
		this.asignacionesEncargados = asignacionesEncargados;
	}
	
	public java.time.LocalDate getFechaBaja() {
	    return fechaBaja;
	}

	public void setFechaBaja(java.time.LocalDate fechaBaja) {
	    this.fechaBaja = fechaBaja;
	}

	public int getCupoMensualistas() {
	    return cupoMensualistas;
	}

	public void setCupoMensualistas(int cupoMensualistas) {
	    this.cupoMensualistas = Math.max(0, cupoMensualistas);
	}

	public Double getLatitud() {
	    return latitud;
	}

	public void setLatitud(Double latitud) {
	    this.latitud = latitud;
	}

	public Double getLongitud() {
	    return longitud;
	}

	public void setLongitud(Double longitud) {
	    this.longitud = longitud;
	}

	public List<CocheraTipoEstadia> getCuposPorEstadia() {
	    return cuposPorEstadia;
	}

	public void setCuposPorEstadia(List<CocheraTipoEstadia> cuposPorEstadia) {
	    this.cuposPorEstadia = cuposPorEstadia;
	}
}
