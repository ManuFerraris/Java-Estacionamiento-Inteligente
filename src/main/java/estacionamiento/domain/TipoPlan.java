package estacionamiento.domain;

import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Column;

@Entity
@Table(name="tipo_plan")
public class TipoPlan {
	
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name="codigo")
	private Integer codigo;
	
	@Column(name="nombre", nullable = false)
	private String nombre;
	
	@Column(name="detalle", nullable = false)
	private String detalle;
	
	@Column(name="fecha_baja", nullable = true)
	private LocalDate fechaBaja;

	@Column(name="porcentaje_descuento", nullable = false)
	private Integer porcentajeDescuento;

	@Column(name="dias_anticipacion_max", nullable = false)
	private Integer diasAnticipacionMax;

	@Column(name="reembolso_cancelacion_24h", nullable = false)
	private Boolean reembolsoCancelacion24h;

	@Column(name="incluye_box_mensual", nullable = false)
	private Boolean incluyeBoxMensual;

	@OneToMany(mappedBy = "tipoPlan", targetEntity = Beneficio.class)
	private List<Beneficio> beneficios;
	
	public TipoPlan() {
	}
	
	public TipoPlan(Integer cod, String nombre, String det, LocalDate fechaBaja) {
		this.nombre = nombre;
		this.codigo = cod;
		this.detalle = det;
		this.fechaBaja = fechaBaja;
	}

	public TipoPlan(Integer cod, String nombre, String det, LocalDate fechaBaja,
			Integer porcentajeDescuento, Integer diasAnticipacionMax, Boolean reembolsoCancelacion24h) {
		this(cod, nombre, det, fechaBaja, porcentajeDescuento, diasAnticipacionMax, reembolsoCancelacion24h, Boolean.FALSE);
	}

	public TipoPlan(Integer cod, String nombre, String det, LocalDate fechaBaja,
			Integer porcentajeDescuento, Integer diasAnticipacionMax, Boolean reembolsoCancelacion24h,
			Boolean incluyeBoxMensual) {
		this(cod, nombre, det, fechaBaja);
		this.porcentajeDescuento = porcentajeDescuento;
		this.diasAnticipacionMax = diasAnticipacionMax;
		this.reembolsoCancelacion24h = reembolsoCancelacion24h;
		this.incluyeBoxMensual = incluyeBoxMensual;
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
	
	public String getDetalle() {
		return detalle;
	}
	
	public void setDetalle(String detalle) {
		this.detalle = detalle;
	}

	public LocalDate getFechaBaja() {
		return fechaBaja;
	}

	public void setFechaBaja(LocalDate fechaBaja) {
		this.fechaBaja = fechaBaja;
	}

	public List<Beneficio> getBeneficios() {
		return beneficios;
	}

	public void setBeneficios(List<Beneficio> beneficios) {
		this.beneficios = beneficios;
	}

	public Integer getPorcentajeDescuento() {
		return porcentajeDescuento;
	}

	public void setPorcentajeDescuento(Integer porcentajeDescuento) {
		this.porcentajeDescuento = porcentajeDescuento;
	}

	public Integer getDiasAnticipacionMax() {
		return diasAnticipacionMax;
	}

	public void setDiasAnticipacionMax(Integer diasAnticipacionMax) {
		this.diasAnticipacionMax = diasAnticipacionMax;
	}

	public Boolean getReembolsoCancelacion24h() {
		return reembolsoCancelacion24h;
	}

	public void setReembolsoCancelacion24h(Boolean reembolsoCancelacion24h) {
		this.reembolsoCancelacion24h = reembolsoCancelacion24h;
	}

	public Boolean getIncluyeBoxMensual() {
		return incluyeBoxMensual;
	}

	public boolean isIncluyeBoxMensual() {
		return Boolean.TRUE.equals(incluyeBoxMensual);
	}

	public void setIncluyeBoxMensual(Boolean incluyeBoxMensual) {
		this.incluyeBoxMensual = incluyeBoxMensual;
	}
	
}