package estacionamiento.dto.api;

import estacionamiento.domain.Vehiculo;

public class VehiculoApiDTO {

    private String patente;
    private String descripcion;
    private Integer idTipoVehiculo;
    private String tipoVehiculo;

    public static VehiculoApiDTO fromEntity(Vehiculo v) {
        if (v == null) {
            return null;
        }
        VehiculoApiDTO dto = new VehiculoApiDTO();
        dto.patente = v.getPatente();
        dto.descripcion = v.getDescripcion();
        if (v.getTipoVehiculo() != null) {
            dto.idTipoVehiculo = v.getTipoVehiculo().getNumero();
            dto.tipoVehiculo = v.getTipoVehiculo().getNombre();
        }
        return dto;
    }

    public String getPatente() {
        return patente;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public Integer getIdTipoVehiculo() {
        return idTipoVehiculo;
    }

    public String getTipoVehiculo() {
        return tipoVehiculo;
    }
}
