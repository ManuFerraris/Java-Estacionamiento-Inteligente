package estacionamiento.repository;

import java.util.List;

import estacionamiento.domain.CocheraTipoEstadia;

public interface CocheraTipoEstadiaRepository {
    void guardarOActualizar(CocheraTipoEstadia configuracion);
    void guardarConfiguracionCochera(int codigoCochera, List<CocheraTipoEstadia> configuraciones);
    CocheraTipoEstadia buscarPorClave(int codigoCochera, int numeroTipoEstadia);
    List<CocheraTipoEstadia> obtenerPorCochera(int codigoCochera);
    List<CocheraTipoEstadia> obtenerTodos();
    int sumarCuposPorCochera(int codigoCochera);
    int sumarCuposPorCocheraExcluyendoTipo(int codigoCochera, int numeroTipoEstadia);
    boolean tieneCuposActivosPorTipoEstadia(int numeroTipoEstadia);
}
