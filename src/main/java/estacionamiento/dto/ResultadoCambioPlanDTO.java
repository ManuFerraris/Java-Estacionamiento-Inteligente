package estacionamiento.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class ResultadoCambioPlanDTO {

    public enum TipoOperacionPlan {
        ALTA_NUEVA,
        UPGRADE_INMEDIATO,
        CAMBIO_LATERAL,
        DOWNGRADE_PROGRAMADO
    }

    private final TipoOperacionPlan tipoOperacion;
    private final String nombrePlanDestino;
    private final BigDecimal montoCobrado;
    private final long diasRestantes;
    private final LocalDate fechaEfectiva;
    private final String mensaje;

    public ResultadoCambioPlanDTO(
            TipoOperacionPlan tipoOperacion,
            String nombrePlanDestino,
            BigDecimal montoCobrado,
            long diasRestantes,
            LocalDate fechaEfectiva,
            String mensaje) {
        this.tipoOperacion = tipoOperacion;
        this.nombrePlanDestino = nombrePlanDestino;
        this.montoCobrado = montoCobrado;
        this.diasRestantes = diasRestantes;
        this.fechaEfectiva = fechaEfectiva;
        this.mensaje = mensaje;
    }

    public TipoOperacionPlan getTipoOperacion() {
        return tipoOperacion;
    }

    public String getNombrePlanDestino() {
        return nombrePlanDestino;
    }

    public BigDecimal getMontoCobrado() {
        return montoCobrado;
    }

    public long getDiasRestantes() {
        return diasRestantes;
    }

    public LocalDate getFechaEfectiva() {
        return fechaEfectiva;
    }

    public String getMensaje() {
        return mensaje;
    }
}
