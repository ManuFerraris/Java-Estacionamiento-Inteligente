package estacionamiento.domain.claves;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class CocheraTipoEstadiaId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "codigo_cochera")
    private Integer codigoCochera;

    @Column(name = "numero_tipo_estadia")
    private int numeroTipoEstadia;

    public CocheraTipoEstadiaId() {}

    public CocheraTipoEstadiaId(Integer codigoCochera, int numeroTipoEstadia) {
        this.codigoCochera = codigoCochera;
        this.numeroTipoEstadia = numeroTipoEstadia;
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

    @Override
    public int hashCode() {
        return Objects.hash(codigoCochera, numeroTipoEstadia);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CocheraTipoEstadiaId other = (CocheraTipoEstadiaId) obj;
        return numeroTipoEstadia == other.numeroTipoEstadia
                && Objects.equals(codigoCochera, other.codigoCochera);
    }
}
