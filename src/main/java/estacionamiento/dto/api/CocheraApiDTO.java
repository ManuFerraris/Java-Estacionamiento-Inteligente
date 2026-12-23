package estacionamiento.dto.api;

import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.dto.CupoCocheraDTO;

public class CocheraApiDTO {

    private Integer codigo;
    private String nombre;
    private String direccion;
    private String descripcion;
    private Double latitud;
    private Double longitud;
    private long lugaresActivos;
    private int cupoMensualistas;
    private List<CupoCocheraDTO> cuposPorModalidad;

    public CocheraApiDTO(
            Cochera cochera,
            long lugaresActivos,
            List<CupoCocheraDTO> cuposPorModalidad) {
        this.codigo = cochera.getCodigo();
        this.nombre = cochera.getNombre();
        this.direccion = cochera.getDireccion();
        this.descripcion = cochera.getDescripcion();
        this.latitud = cochera.getLatitud();
        this.longitud = cochera.getLongitud();
        this.lugaresActivos = lugaresActivos;
        this.cupoMensualistas = cochera.getCupoMensualistas();
        this.cuposPorModalidad = cuposPorModalidad;
    }

    public Integer getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Double getLatitud() {
        return latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public long getLugaresActivos() {
        return lugaresActivos;
    }

    public int getCupoMensualistas() {
        return cupoMensualistas;
    }

    public List<CupoCocheraDTO> getCuposPorModalidad() {
        return cuposPorModalidad;
    }
}
