package estacionamiento.dto.api;

import java.math.BigDecimal;

import estacionamiento.domain.TipoPlan;

/**
 * Proyección segura de {@link TipoPlan} con su precio vigente calculado server-side.
 */
public class TipoPlanApiDTO {

    private Integer codigo;
    private String nombre;
    private String detalle;
    private BigDecimal precioVigente;
    private int porcentajeDescuento;
    private int diasAnticipacionMax;
    private boolean reembolsoCancelacion24h;
    private boolean incluyeBoxMensual;
    private boolean disponibleAutogestion;

    public static TipoPlanApiDTO fromEntity(TipoPlan plan, BigDecimal precioVigente) {
        if (plan == null) {
            return null;
        }
        TipoPlanApiDTO dto = new TipoPlanApiDTO();
        dto.codigo = plan.getCodigo();
        dto.nombre = plan.getNombre();
        dto.detalle = plan.getDetalle();
        dto.precioVigente = precioVigente;
        dto.porcentajeDescuento = plan.getPorcentajeDescuento() != null ? plan.getPorcentajeDescuento() : 0;
        dto.diasAnticipacionMax = plan.getDiasAnticipacionMax() != null ? plan.getDiasAnticipacionMax() : 7;
        dto.reembolsoCancelacion24h = plan.getReembolsoCancelacion24h() != null ? plan.getReembolsoCancelacion24h() : true;
        dto.incluyeBoxMensual = plan.isIncluyeBoxMensual();
        dto.disponibleAutogestion = !plan.isIncluyeBoxMensual() && precioVigente != null;
        return dto;
    }

    public Integer getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDetalle() {
        return detalle;
    }

    public BigDecimal getPrecioVigente() {
        return precioVigente;
    }

    public int getPorcentajeDescuento() {
        return porcentajeDescuento;
    }

    public int getDiasAnticipacionMax() {
        return diasAnticipacionMax;
    }

    public boolean isReembolsoCancelacion24h() {
        return reembolsoCancelacion24h;
    }

    public boolean isIncluyeBoxMensual() {
        return incluyeBoxMensual;
    }

    public boolean isDisponibleAutogestion() {
        return disponibleAutogestion;
    }
}
