package estacionamiento.dto;

public class CupoCocheraDTO {

    private Integer codigoCochera;
    private int numeroTipoEstadia;
    private String descripcionTipoEstadia;
    private int cupo;

    public CupoCocheraDTO() {}

    public CupoCocheraDTO(Integer codigoCochera, int numeroTipoEstadia, String descripcionTipoEstadia, int cupo) {
        this.codigoCochera = codigoCochera;
        this.numeroTipoEstadia = numeroTipoEstadia;
        this.descripcionTipoEstadia = descripcionTipoEstadia;
        this.cupo = cupo;
    }

    public Integer getCodigoCochera() {
        return codigoCochera;
    }

    public void setCodigoCochera(Integer codigoCochera) {
        this.codigoCochera = codigoCochera;
    }

    public int getNumeroTipoEstadia() {
        return numeroTipoEstadia;
    }

    public void setNumeroTipoEstadia(int numeroTipoEstadia) {
        this.numeroTipoEstadia = numeroTipoEstadia;
    }

    public String getDescripcionTipoEstadia() {
        return descripcionTipoEstadia;
    }

    public void setDescripcionTipoEstadia(String descripcionTipoEstadia) {
        this.descripcionTipoEstadia = descripcionTipoEstadia;
    }

    public int getCupo() {
        return cupo;
    }

    public void setCupo(int cupo) {
        this.cupo = cupo;
    }
}
