package estacionamiento.dto;

public class AccesoMensualistaDTO {

    private final boolean autorizado;
    private final boolean enPeriodoDeGracia;
    private final String patente;
    private final String nombreCliente;
    private final String nombrePlan;
    private final String nombreCochera;
    private final Integer codigoLugarFijo;
    private final String mensaje;

    public AccesoMensualistaDTO(
            boolean autorizado,
            boolean enPeriodoDeGracia,
            String patente,
            String nombreCliente,
            String nombrePlan,
            String nombreCochera,
            Integer codigoLugarFijo,
            String mensaje) {
        this.autorizado = autorizado;
        this.enPeriodoDeGracia = enPeriodoDeGracia;
        this.patente = patente;
        this.nombreCliente = nombreCliente;
        this.nombrePlan = nombrePlan;
        this.nombreCochera = nombreCochera;
        this.codigoLugarFijo = codigoLugarFijo;
        this.mensaje = mensaje;
    }

    public boolean isAutorizado() {
        return autorizado;
    }

    public boolean isEnPeriodoDeGracia() {
        return enPeriodoDeGracia;
    }

    public String getPatente() {
        return patente;
    }

    public String getNombreCliente() {
        return nombreCliente;
    }

    public String getNombrePlan() {
        return nombrePlan;
    }

    public String getNombreCochera() {
        return nombreCochera;
    }

    public Integer getCodigoLugarFijo() {
        return codigoLugarFijo;
    }

    public String getMensaje() {
        return mensaje;
    }
}
