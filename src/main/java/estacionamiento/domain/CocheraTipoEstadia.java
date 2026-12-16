package estacionamiento.domain;

import estacionamiento.domain.claves.CocheraTipoEstadiaId;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "cochera_tipo_estadia")
public class CocheraTipoEstadia {

    @EmbeddedId
    private CocheraTipoEstadiaId id;

    @ManyToOne(fetch = FetchType.EAGER)
    @MapsId("codigoCochera")
    @JoinColumn(name = "codigo_cochera", nullable = false)
    private Cochera cochera;

    @ManyToOne(fetch = FetchType.EAGER)
    @MapsId("numeroTipoEstadia")
    @JoinColumn(name = "numero_tipo_estadia", nullable = false)
    private TipoEstadia tipoEstadia;

    @Column(name = "cupo", nullable = false)
    private int cupo;

    public CocheraTipoEstadia() {}

    public CocheraTipoEstadia(Cochera cochera, TipoEstadia tipoEstadia, int cupo) {
        if (cochera == null || tipoEstadia == null) {
            throw new IllegalArgumentException("La cochera y el tipo de estadía son obligatorios.");
        }
        if (cupo < 0) {
            throw new IllegalArgumentException("El cupo no puede ser negativo.");
        }
        this.cochera = cochera;
        this.tipoEstadia = tipoEstadia;
        this.cupo = cupo;
        this.id = new CocheraTipoEstadiaId(cochera.getCodigo(), tipoEstadia.getNumero());
    }

    public CocheraTipoEstadiaId getId() {
        return id;
    }

    public void setId(CocheraTipoEstadiaId id) {
        this.id = id;
    }

    public Cochera getCochera() {
        return cochera;
    }

    public void setCochera(Cochera cochera) {
        this.cochera = cochera;
        if (this.id == null) {
            this.id = new CocheraTipoEstadiaId();
        }
        if (cochera != null) {
            this.id.setCodigoCochera(cochera.getCodigo());
        }
    }

    public TipoEstadia getTipoEstadia() {
        return tipoEstadia;
    }

    public void setTipoEstadia(TipoEstadia tipoEstadia) {
        this.tipoEstadia = tipoEstadia;
        if (this.id == null) {
            this.id = new CocheraTipoEstadiaId();
        }
        if (tipoEstadia != null) {
            this.id.setNumeroTipoEstadia(tipoEstadia.getNumero());
        }
    }

    public int getCupo() {
        return cupo;
    }

    public void setCupo(int cupo) {
        this.cupo = cupo;
    }
}
