package estacionamiento.repository.memoria;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.repository.CocheraTipoEstadiaRepository;

public class CocheraTipoEstadiaRepositoryMemoria implements CocheraTipoEstadiaRepository {

    private final List<CocheraTipoEstadia> baseDeDatosMemoria = new ArrayList<>();

    @Override
    public void guardarOActualizar(CocheraTipoEstadia configuracion) {
        if (configuracion == null || configuracion.getCochera() == null || configuracion.getTipoEstadia() == null) {
            throw new IllegalArgumentException("La configuración de cupo es inválida.");
        }
        int codigoCochera = configuracion.getCochera().getCodigo();
        int numeroTipo = configuracion.getTipoEstadia().getNumero();

        CocheraTipoEstadia existente = buscarPorClave(codigoCochera, numeroTipo);
        if (existente != null) {
            existente.setCupo(configuracion.getCupo());
        } else {
            baseDeDatosMemoria.add(configuracion);
        }
    }

    @Override
    public void guardarConfiguracionCochera(int codigoCochera, List<CocheraTipoEstadia> configuraciones) {
        if (configuraciones == null) {
            return;
        }
        for (CocheraTipoEstadia item : configuraciones) {
            guardarOActualizar(item);
        }
    }

    @Override
    public CocheraTipoEstadia buscarPorClave(int codigoCochera, int numeroTipoEstadia) {
        for (CocheraTipoEstadia cte : baseDeDatosMemoria) {
            if (cte.getCochera() != null
                    && cte.getCochera().getCodigo() != null
                    && cte.getCochera().getCodigo().equals(codigoCochera)
                    && cte.getTipoEstadia() != null
                    && cte.getTipoEstadia().getNumero() == numeroTipoEstadia) {
                return cte;
            }
        }
        return null;
    }

    @Override
    public List<CocheraTipoEstadia> obtenerPorCochera(int codigoCochera) {
        return baseDeDatosMemoria.stream()
                .filter(cte -> cte.getCochera() != null
                        && cte.getCochera().getCodigo() != null
                        && cte.getCochera().getCodigo().equals(codigoCochera))
                .sorted(Comparator.comparingInt(cte -> cte.getTipoEstadia().getNumero()))
                .toList();
    }

    @Override
    public List<CocheraTipoEstadia> obtenerTodos() {
        return new ArrayList<>(baseDeDatosMemoria);
    }

    @Override
    public int sumarCuposPorCochera(int codigoCochera) {
        return baseDeDatosMemoria.stream()
                .filter(cte -> cte.getCochera() != null
                        && cte.getCochera().getCodigo() != null
                        && cte.getCochera().getCodigo().equals(codigoCochera))
                .mapToInt(CocheraTipoEstadia::getCupo)
                .sum();
    }

    @Override
    public int sumarCuposPorCocheraExcluyendoTipo(int codigoCochera, int numeroTipoEstadia) {
        return baseDeDatosMemoria.stream()
                .filter(cte -> cte.getCochera() != null
                        && cte.getCochera().getCodigo() != null
                        && cte.getCochera().getCodigo().equals(codigoCochera)
                        && cte.getTipoEstadia() != null
                        && cte.getTipoEstadia().getNumero() != numeroTipoEstadia)
                .mapToInt(CocheraTipoEstadia::getCupo)
                .sum();
    }

    @Override
    public boolean tieneCuposActivosPorTipoEstadia(int numeroTipoEstadia) {
        return baseDeDatosMemoria.stream()
                .anyMatch(cte -> cte.getTipoEstadia() != null
                        && cte.getTipoEstadia().getNumero() == numeroTipoEstadia
                        && cte.getCupo() > 0);
    }
}
