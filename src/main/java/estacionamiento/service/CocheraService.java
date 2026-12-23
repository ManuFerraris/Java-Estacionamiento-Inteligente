
package estacionamiento.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.dto.CupoCocheraDTO;
import estacionamiento.repository.CocheraRepository;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.TipoEstadiaRepository;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;

public class CocheraService {

    private final CocheraRepository cocheraRepository;
    private final CocheraRepositoryMySQL cocheraRepositoryMySQL;
    private final CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;
    private final LugarRepository lugarRepository;
    private final TipoEstadiaRepository tipoEstadiaRepository;

    public CocheraService(CocheraRepository cocheraRepository) {
        this(
            cocheraRepository,
            new CocheraTipoEstadiaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            new TipoEstadiaRepositoryMySQL()
        );
    }

    public CocheraService(
            CocheraRepository cocheraRepository,
            CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository,
            LugarRepository lugarRepository,
            TipoEstadiaRepository tipoEstadiaRepository) {
        this.cocheraRepository = cocheraRepository;
        this.cocheraTipoEstadiaRepository = cocheraTipoEstadiaRepository;
        this.lugarRepository = lugarRepository;
        this.tipoEstadiaRepository = tipoEstadiaRepository;

        this.cocheraRepositoryMySQL = (cocheraRepository instanceof CocheraRepositoryMySQL)
                ? (CocheraRepositoryMySQL) cocheraRepository
                : null;
    }

    private void validarDatos(Cochera cochera) {
        if (cochera == null) {
            throw new IllegalArgumentException(
                "La cochera no puede ser nula."
            );
        }

        if (cochera.getNombre() == null ||
            cochera.getNombre().trim().isEmpty()) {
            throw new IllegalArgumentException(
                "El nombre es obligatorio."
            );
        }

        if (cochera.getNombre().length() > 50) {
            throw new IllegalArgumentException(
                "El nombre no puede superar los 50 caracteres."
            );
        }

        if (cochera.getDireccion() == null ||
            cochera.getDireccion().trim().isEmpty()) {
            throw new IllegalArgumentException(
                "La dirección es obligatoria."
            );
        }

        if (cochera.getDireccion().length() > 50) {
            throw new IllegalArgumentException(
                "La dirección no puede superar los 50 caracteres."
            );
        }

        if (cochera.getDescripcion() == null ||
            cochera.getDescripcion().trim().isEmpty()) {
            throw new IllegalArgumentException(
                "La descripción es obligatoria."
            );
        }

        if (cochera.getDescripcion().length() > 255) {
            throw new IllegalArgumentException(
                "La descripción no puede superar los 255 caracteres."
            );
        }

        validarCoordenadas(cochera.getLatitud(), cochera.getLongitud());
    }

    private void validarCoordenadas(Double latitud, Double longitud) {
        if (latitud == null && longitud == null) {
            return;
        }
        if (latitud == null || longitud == null) {
            throw new IllegalArgumentException(
                "Debés indicar tanto la latitud como la longitud, o dejar ambos campos vacíos."
            );
        }
        if (Double.isNaN(latitud) || Double.isInfinite(latitud) || latitud < -90.0 || latitud > 90.0) {
            throw new IllegalArgumentException(
                "La latitud debe ser un número válido comprendido entre -90 y 90."
            );
        }
        if (Double.isNaN(longitud) || Double.isInfinite(longitud) || longitud < -180.0 || longitud > 180.0) {
            throw new IllegalArgumentException(
                "La longitud debe ser un número válido comprendido entre -180 y 180."
            );
        }
    }

    public void guardar(Cochera cochera) {
        validarDatos(cochera);

        cochera.setFechaBaja(null);
        cocheraRepository.guardar(cochera);
    }

    public void actualizar(Integer codigo, Cochera cocheraActualizada) {
        Cochera existente = buscarPorCodigo(codigo);

        if (existente.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "No se puede modificar una cochera inactiva."
            );
        }

        validarDatos(cocheraActualizada);

        cocheraActualizada.setFechaBaja(null);
        cocheraRepository.actualizar(codigo, cocheraActualizada);
    }

    public List<Cochera> obtenerTodas() {
        return cocheraRepository.obtenerTodos();
    }

    public Cochera buscarPorCodigo(Integer codigo) {
        if (codigo == null || codigo <= 0) {
            throw new IllegalArgumentException(
                "El código de búsqueda debe ser válido."
            );
        }

        Cochera cochera = cocheraRepository.buscarPorClave(codigo);

        if (cochera == null) {
            throw new IllegalArgumentException(
                "No se encontró ninguna cochera con el código "
                + codigo + "."
            );
        }

        return cochera;
    }

    public void eliminar(Integer codigo) {
        darDeBaja(codigo);
    }

    public void darDeBaja(Integer codigo) {
        Cochera cochera = buscarPorCodigo(codigo);

        if (cochera.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "La cochera ya se encuentra inactiva."
            );
        }

        cocheraRepository.eliminar(codigo);
    }

    public void darDeAltaPostBaja(Integer codigo) {
        Cochera cochera = buscarPorCodigo(codigo);

        if (cochera.getFechaBaja() == null) {
            throw new IllegalArgumentException(
                "La cochera ya se encuentra activa."
            );
        }

        if (cocheraRepositoryMySQL == null) {
            throw new IllegalArgumentException(
                "Se requiere CocheraRepositoryMySQL para reactivar cocheras."
            );
        }
        cocheraRepositoryMySQL.reactivar(codigo);
    }

    public List<Cochera> obtenerTodasActivas() {
        return cocheraRepository.obtenerTodos().stream()
                .filter(c -> c.getFechaBaja() == null)
                .toList();
    }

    public long obtenerLugaresActivosPorCochera(Integer codigoCochera) {
        buscarPorCodigo(codigoCochera);
        return lugarRepository.contarLugaresActivosPorCochera(codigoCochera);
    }

    public long obtenerLugaresDisponiblesParaCupos(Integer codigoCochera) {
        buscarPorCodigo(codigoCochera);
        return lugarRepository.contarLugaresActivosDisponiblesParaEventuales(codigoCochera);
    }

    public List<CupoCocheraDTO> obtenerConfiguracionCupos(Integer codigoCochera) {
        buscarPorCodigo(codigoCochera);

        List<TipoEstadia> todosLosTipos = tipoEstadiaRepository.obtenerTodos();
        List<CocheraTipoEstadia> configurados = cocheraTipoEstadiaRepository.obtenerPorCochera(codigoCochera);

        Map<Integer, Integer> mapaCupos = new HashMap<>();
        for (CocheraTipoEstadia cte : configurados) {
            if (cte.getTipoEstadia() != null) {
                mapaCupos.put(cte.getTipoEstadia().getNumero(), cte.getCupo());
            }
        }

        List<CupoCocheraDTO> resultado = new ArrayList<>();
        for (TipoEstadia te : todosLosTipos) {
            int cupoActual = mapaCupos.getOrDefault(te.getNumero(), 0);
            resultado.add(new CupoCocheraDTO(
                codigoCochera,
                te.getNumero(),
                te.getDescripcion(),
                cupoActual
            ));
        }

        return resultado;
    }

    public void configurarCuposPorCochera(Integer codigoCochera, Map<Integer, Integer> cuposPorTipoEstadia) {
        Cochera cochera = buscarPorCodigo(codigoCochera);
        configurarCuposPorCochera(codigoCochera, cuposPorTipoEstadia, cochera.getCupoMensualistas());
    }

    public void configurarCuposPorCochera(
            Integer codigoCochera,
            Map<Integer, Integer> cuposPorTipoEstadia,
            int cupoMensualistas) {
        Cochera cochera = buscarPorCodigo(codigoCochera);

        if (cochera.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "No se pueden configurar cupos en una cochera inactiva."
            );
        }

        if (cupoMensualistas < 0) {
            throw new IllegalArgumentException(
                "El cupo destinado a mensualistas debe ser mayor o igual a cero."
            );
        }

        if (cuposPorTipoEstadia == null || cuposPorTipoEstadia.isEmpty()) {
            throw new IllegalArgumentException(
                "Debe indicar al menos un cupo de tipo de estadía para configurar."
            );
        }

        int sumaTotalCupos = 0;
        List<CocheraTipoEstadia> entidades = new ArrayList<>();

        for (Map.Entry<Integer, Integer> entry : cuposPorTipoEstadia.entrySet()) {
            Integer idTipoEstadia = entry.getKey();
            Integer cupo = entry.getValue();

            if (idTipoEstadia == null || idTipoEstadia <= 0) {
                throw new IllegalArgumentException("El identificador de tipo de estadía no es válido.");
            }
            if (cupo == null || cupo < 0) {
                throw new IllegalArgumentException("El cupo por tipo de estadía debe ser mayor o igual a cero.");
            }

            TipoEstadia tipoEstadia = tipoEstadiaRepository.buscarPorNumero(idTipoEstadia);
            if (tipoEstadia == null) {
                throw new IllegalArgumentException("No existe el tipo de estadía #" + idTipoEstadia + ".");
            }

            sumaTotalCupos += cupo;
            entidades.add(new CocheraTipoEstadia(cochera, tipoEstadia, cupo));
        }

        long lugaresActivos = lugarRepository.contarLugaresActivosPorCochera(codigoCochera);
        long lugaresDisponiblesEventuales = lugarRepository.contarLugaresActivosDisponiblesParaEventuales(codigoCochera);
        long mensualistasActivos = Math.max(0L, lugaresActivos - lugaresDisponiblesEventuales);

        if (cupoMensualistas < mensualistasActivos) {
            throw new IllegalArgumentException(
                "El cupo de mensualistas (" + cupoMensualistas +
                ") no puede ser menor a la cantidad de boxes actualmente asignados a mensualistas activos (" +
                mensualistasActivos + ")."
            );
        }

        if (sumaTotalCupos + cupoMensualistas > lugaresActivos) {
            throw new IllegalArgumentException(
                "La suma de cupos eventuales (" + sumaTotalCupos +
                ") más el cupo de mensualistas (" + cupoMensualistas +
                ") excede la cantidad de lugares físicos activos de la cochera (" + lugaresActivos + ")."
            );
        }

        cocheraTipoEstadiaRepository.guardarConfiguracionCochera(codigoCochera, entidades);
        cocheraRepository.actualizarCupoMensualistas(codigoCochera, cupoMensualistas);
        cochera.setCupoMensualistas(cupoMensualistas);
    }
}
