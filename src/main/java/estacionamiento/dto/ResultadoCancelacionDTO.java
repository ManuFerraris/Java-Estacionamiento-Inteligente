package estacionamiento.dto;

import java.math.BigDecimal;

public class ResultadoCancelacionDTO {

    private final boolean seniaReembolsable;
    private final BigDecimal montoReembolsable;
    private final String mensaje;

    public ResultadoCancelacionDTO(boolean seniaReembolsable, BigDecimal montoReembolsable, String mensaje) {
        this.seniaReembolsable = seniaReembolsable;
        this.montoReembolsable = montoReembolsable;
        this.mensaje = mensaje;
    }

    public boolean isSeniaReembolsable() {
        return seniaReembolsable;
    }

    public BigDecimal getMontoReembolsable() {
        return montoReembolsable;
    }

    public String getMensaje() {
        return mensaje;
    }
}
