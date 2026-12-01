package estacionamiento.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;

public class PadronMorosidadDTO {

	private Integer numeroUsuario;
    private String nombreCompleto;
    private String mailUsuario;
    private Integer codigoPlan;
    private LocalDateTime fechaHasta;
    private EstadoSuscripcion estadoSuscripcion;
    private EstadoPago estadoUltimoPago; // Puede ser null si todavía no tiene pagos emitidos!!
    private LocalDateTime fechaEmisionUltimoPago;
    private BigDecimal montoUltimoPago;
    
    public PadronMorosidadDTO(Integer numeroUsuario, String nombreCompleto, String mailUsuario,
            Integer codigoPlan, LocalDateTime fechaHasta,
            EstadoSuscripcion estadoSuscripcion, EstadoPago estadoUltimoPago,
            LocalDateTime fechaEmisionUltimoPago, BigDecimal montoUltimoPago) {
		this.numeroUsuario = numeroUsuario;
		this.nombreCompleto = nombreCompleto;
		this.mailUsuario = mailUsuario;
		this.codigoPlan = codigoPlan;
		this.fechaHasta = fechaHasta;
		this.estadoSuscripcion = estadoSuscripcion;
		this.estadoUltimoPago = estadoUltimoPago;
		this.fechaEmisionUltimoPago = fechaEmisionUltimoPago;
		this.montoUltimoPago = montoUltimoPago;
	}
    
    public boolean esMoroso() {
        return estadoSuscripcion == EstadoSuscripcion.VENCIDA
                || estadoUltimoPago == EstadoPago.RECHAZADO
                || estadoUltimoPago == EstadoPago.VENCIDO;
    }

    public boolean estaAlDia() {
        return estadoSuscripcion == EstadoSuscripcion.ACTIVA
                && (estadoUltimoPago == EstadoPago.APROBADO || estadoUltimoPago == EstadoPago.PAGADO);
    }
    
    public Integer getNumeroUsuario() {
    	return numeroUsuario;
    }
    
    public String getNombreCompleto() {
    	return nombreCompleto;
    }
    
    public String getMailUsuario() {
    	return mailUsuario; 
    }
    
    public Integer getCodigoPlan() {
    	return codigoPlan; 
    }
    
    public LocalDateTime getFechaHasta() {
    	return fechaHasta;
    }
    
    public EstadoSuscripcion getEstadoSuscripcion() {
    	return estadoSuscripcion; 
    }
    
    public EstadoPago getEstadoUltimoPago() {
    	return estadoUltimoPago;
    }
    
    public LocalDateTime getFechaEmisionUltimoPago() {
    	return fechaEmisionUltimoPago; 
    }
    
    public BigDecimal getMontoUltimoPago() {
    	return montoUltimoPago; 
    }
}
