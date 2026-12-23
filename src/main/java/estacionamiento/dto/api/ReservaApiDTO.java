package estacionamiento.dto.api;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Reserva;
import estacionamiento.util.QrTokenUtil;

public class ReservaApiDTO {

    private String patente;
    private Integer idUsuario;
    private Integer idTipoEstadia;
    private String tipoEstadia;
    private LocalDateTime fechaDesde;
    private LocalDateTime fechaHastaTentativa;
    private String estado;
    private Integer codigoCochera;
    private String nombreCochera;
    private Integer codigoLugar;
    private Integer idPagoSenia;
    private BigDecimal montoSenia;
    private String estadoPagoSenia;
    private Integer idPagoSaldo;
    private BigDecimal montoSaldo;
    private String estadoPagoSaldo;
    private String qrToken;
    private String codigoQrFirmado;

    public static ReservaApiDTO fromEntity(Reserva r) {
        if (r == null || r.getId() == null) {
            return null;
        }
        ReservaApiDTO dto = new ReservaApiDTO();
        dto.patente = r.getId().getPatenteVehiculo();
        dto.idUsuario = r.getId().getNumeroUsuario();
        dto.idTipoEstadia = r.getId().getNumeroTipoEstadia();
        dto.fechaDesde = r.getId().getFechaDesde();
        dto.fechaHastaTentativa = r.getFechaHastaTentativa();
        dto.estado = (r.getEstado() != null) ? r.getEstado().name() : null;

        if (r.getTipoEstadia() != null) {
            dto.tipoEstadia = r.getTipoEstadia().getDescripcion();
        }
        if (r.getLugar() != null) {
            dto.codigoLugar = r.getLugar().getCodigo();
            if (r.getLugar().getCochera() != null) {
                dto.codigoCochera = r.getLugar().getCochera().getCodigo();
                dto.nombreCochera = r.getLugar().getCochera().getNombre();
            }
        }
        if (r.getPagoSenia() != null) {
            dto.idPagoSenia = r.getPagoSenia().getNumero();
            dto.montoSenia = r.getPagoSenia().getMonto();
            dto.estadoPagoSenia = (r.getPagoSenia().getEstado() != null) ? r.getPagoSenia().getEstado().name() : null;
        }
        if (r.getPagoSaldo() != null) {
            dto.idPagoSaldo = r.getPagoSaldo().getNumero();
            dto.montoSaldo = r.getPagoSaldo().getMonto();
            dto.estadoPagoSaldo = (r.getPagoSaldo().getEstado() != null) ? r.getPagoSaldo().getEstado().name() : null;
        }

        if (r.getEstado() == EstadoReserva.PENDIENTE
                || r.getEstado() == EstadoReserva.EN_CURSO
                || r.getEstado() == EstadoReserva.SALIDA_PARCIAL) {
            String tokenFirmado = QrTokenUtil.generarToken(r.getId());
            dto.qrToken = tokenFirmado;
            dto.codigoQrFirmado = tokenFirmado;
        }

        return dto;
    }

    public String getPatente() {
        return patente;
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public Integer getIdTipoEstadia() {
        return idTipoEstadia;
    }

    public String getTipoEstadia() {
        return tipoEstadia;
    }

    public LocalDateTime getFechaDesde() {
        return fechaDesde;
    }

    public LocalDateTime getFechaHastaTentativa() {
        return fechaHastaTentativa;
    }

    public String getEstado() {
        return estado;
    }

    public Integer getCodigoCochera() {
        return codigoCochera;
    }

    public String getNombreCochera() {
        return nombreCochera;
    }

    public Integer getCodigoLugar() {
        return codigoLugar;
    }

    public Integer getIdPagoSenia() {
        return idPagoSenia;
    }

    public BigDecimal getMontoSenia() {
        return montoSenia;
    }

    public String getEstadoPagoSenia() {
        return estadoPagoSenia;
    }

    public Integer getIdPagoSaldo() {
        return idPagoSaldo;
    }

    public BigDecimal getMontoSaldo() {
        return montoSaldo;
    }

    public String getEstadoPagoSaldo() {
        return estadoPagoSaldo;
    }

    public String getQrToken() {
        return qrToken;
    }

    public String getCodigoQrFirmado() {
        return codigoQrFirmado;
    }
}
