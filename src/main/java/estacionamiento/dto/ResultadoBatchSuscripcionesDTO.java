package estacionamiento.dto;

public class ResultadoBatchSuscripcionesDTO {

    private int avisosPreventivosEnviados;
    private int suscripcionesRenovadas;
    private int suscripcionesVencidasPorMora;
    private int errores;

    public ResultadoBatchSuscripcionesDTO() {}

    public ResultadoBatchSuscripcionesDTO(
            int avisosPreventivosEnviados,
            int suscripcionesRenovadas,
            int suscripcionesVencidasPorMora,
            int errores) {
        this.avisosPreventivosEnviados = avisosPreventivosEnviados;
        this.suscripcionesRenovadas = suscripcionesRenovadas;
        this.suscripcionesVencidasPorMora = suscripcionesVencidasPorMora;
        this.errores = errores;
    }

    public int getAvisosPreventivosEnviados() {
        return avisosPreventivosEnviados;
    }

    public void incrementarAvisosPreventivos() {
        this.avisosPreventivosEnviados++;
    }

    public int getSuscripcionesRenovadas() {
        return suscripcionesRenovadas;
    }

    public void incrementarSuscripcionesRenovadas() {
        this.suscripcionesRenovadas++;
    }

    public int getSuscripcionesVencidasPorMora() {
        return suscripcionesVencidasPorMora;
    }

    public void incrementarSuscripcionesVencidasPorMora() {
        this.suscripcionesVencidasPorMora++;
    }

    public int getErrores() {
        return errores;
    }

    public void incrementarErrores() {
        this.errores++;
    }

    @Override
    public String toString() {
        return "ResultadoBatchSuscripcionesDTO [avisosPreventivosEnviados=" + avisosPreventivosEnviados
                + ", suscripcionesRenovadas=" + suscripcionesRenovadas
                + ", suscripcionesVencidasPorMora=" + suscripcionesVencidasPorMora
                + ", errores=" + errores + "]";
    }
}
