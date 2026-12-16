package estacionamiento.dto;

public class PoliticaReservaPlanDTO {

    private final boolean tieneSuscripcionActiva;
    private final String nombrePlan;
    private final int porcentajeDescuento;
    private final int diasAnticipacionMax;
    private final long horasAnticipacionMax;
    private final boolean reembolsoCancelacion24h;

    public PoliticaReservaPlanDTO(
            boolean tieneSuscripcionActiva,
            String nombrePlan,
            int porcentajeDescuento,
            int diasAnticipacionMax,
            boolean reembolsoCancelacion24h) {
        this.tieneSuscripcionActiva = tieneSuscripcionActiva;
        this.nombrePlan = nombrePlan;
        this.porcentajeDescuento = porcentajeDescuento;
        this.diasAnticipacionMax = diasAnticipacionMax;
        this.horasAnticipacionMax = diasAnticipacionMax * 24L;
        this.reembolsoCancelacion24h = reembolsoCancelacion24h;
    }

    public boolean isTieneSuscripcionActiva() {
        return tieneSuscripcionActiva;
    }

    public String getNombrePlan() {
        return nombrePlan;
    }

    public int getPorcentajeDescuento() {
        return porcentajeDescuento;
    }

    public int getDiasAnticipacionMax() {
        return diasAnticipacionMax;
    }

    public long getHorasAnticipacionMax() {
        return horasAnticipacionMax;
    }

    public boolean isReembolsoCancelacion24h() {
        return reembolsoCancelacion24h;
    }
}
