package estacionamiento.service;

import java.util.List;
import java.util.regex.Pattern;

import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.repository.TipoVehiculoRepository;
import estacionamiento.repository.VehiculoRepository;
import estacionamiento.util.AppLogger;

public class VehiculoService {

    public static final Pattern PATENTE_PATTERN = Pattern.compile("^[A-Z0-9]{6,8}$");
    public static final int MAX_DESCRIPCION_LENGTH = 100;

    private final VehiculoRepository vehiculoRepository;
    private final TipoVehiculoRepository tipoVehiculoRepository;

    public VehiculoService(VehiculoRepository vehiculoRepository) {
        this(vehiculoRepository, null);
    }

    public VehiculoService(VehiculoRepository vehiculoRepository, TipoVehiculoRepository tipoVehiculoRepository) {
        this.vehiculoRepository = vehiculoRepository;
        this.tipoVehiculoRepository = tipoVehiculoRepository;
    }

    public static String normalizarYValidarPatente(String patente) {
        if (patente == null || patente.trim().isEmpty()) {
            throw new IllegalArgumentException("La patente del vehículo es obligatoria.");
        }
        String normalizada = patente.trim().toUpperCase();
        if (!PATENTE_PATTERN.matcher(normalizada).matches()) {
            throw new IllegalArgumentException(
                "Formato de patente inválido. Debe contener entre 6 y 8 caracteres alfanuméricos sin espacios ni símbolos (ej. ABC123 o AB123CD)."
            );
        }
        return normalizada;
    }

    public static String normalizarYValidarDescripcion(String descripcion) {
        if (descripcion == null) {
            return "";
        }
        String limpia = descripcion.trim();
        if (limpia.length() > MAX_DESCRIPCION_LENGTH) {
            throw new IllegalArgumentException(
                "La descripción del vehículo no puede superar los " + MAX_DESCRIPCION_LENGTH + " caracteres."
            );
        }
        return limpia;
    }

    public void registrarVehiculo(Vehiculo nuevoVehiculo) {
        if (nuevoVehiculo == null) {
            throw new IllegalArgumentException("No se puede registrar un vehículo nulo.");
        }

        String patenteValida = normalizarYValidarPatente(nuevoVehiculo.getPatente());
        String descValida = normalizarYValidarDescripcion(nuevoVehiculo.getDescripcion());
        nuevoVehiculo.setPatente(patenteValida);
        nuevoVehiculo.setDescripcion(descValida);

        if (nuevoVehiculo.getTipoVehiculo() == null) {
            throw new IllegalArgumentException("El vehículo debe tener un tipo asignado (moto, auto, utilitario, etc.).");
        }

        if (vehiculoRepository.buscarPorPatente(patenteValida) != null) {
            throw new IllegalArgumentException("La patente " + patenteValida + " ya se encuentra registrada en el sistema.");
        }

        vehiculoRepository.guardar(nuevoVehiculo);
        AppLogger.info("Vehículo registrado correctamente: " + patenteValida);
    }

    public void registrarVehiculoCliente(Usuario cliente, String patente, String descripcion, Integer idTipoVehiculo) {
        if (cliente == null || cliente.getNumero() == null) {
            throw new IllegalArgumentException("Usuario autenticado inválido.");
        }
        if (idTipoVehiculo == null) {
            throw new IllegalArgumentException("Debe seleccionar un tipo de vehículo.");
        }
        if (tipoVehiculoRepository == null) {
            throw new IllegalStateException("Repositorio de tipos de vehículo no disponible.");
        }

        String patenteValida = normalizarYValidarPatente(patente);
        String descValida = normalizarYValidarDescripcion(descripcion);

        if (vehiculoRepository.buscarPorPatente(patenteValida) != null) {
            throw new IllegalArgumentException("La patente " + patenteValida + " ya se encuentra registrada en el sistema.");
        }

        TipoVehiculo tipoSeleccionado = tipoVehiculoRepository.buscarPorClave(idTipoVehiculo);
        if (tipoSeleccionado == null) {
            throw new IllegalArgumentException("El tipo de vehículo seleccionado no es válido.");
        }

        Vehiculo nuevoVehiculo = new Vehiculo(patenteValida, descValida, tipoSeleccionado);
        nuevoVehiculo.setUsuario(cliente);
        vehiculoRepository.guardar(nuevoVehiculo);
        AppLogger.info("Vehículo " + patenteValida + " registrado para cliente #" + cliente.getNumero());
    }

    public void eliminarVehiculoCliente(Usuario cliente, String patente) {
        if (cliente == null || cliente.getNumero() == null) {
            throw new IllegalArgumentException("Usuario autenticado inválido.");
        }
        String patenteValida = normalizarYValidarPatente(patente);
        Vehiculo v = vehiculoRepository.buscarPorPatente(patenteValida);
        if (v == null || v.getUsuario() == null || !cliente.getNumero().equals(v.getUsuario().getNumero())) {
            throw new IllegalArgumentException("No tienes permisos para eliminar este vehículo.");
        }
        vehiculoRepository.eliminar(patenteValida);
        AppLogger.info("Vehículo " + patenteValida + " eliminado por cliente #" + cliente.getNumero());
    }

    public List<TipoVehiculo> obtenerTiposVehiculoDisponibles() {
        if (tipoVehiculoRepository == null) {
            throw new IllegalStateException("Repositorio de tipos de vehículo no disponible.");
        }
        return tipoVehiculoRepository.obtenerTodos();
    }

    public List<Vehiculo> obtenerTodosLosVehiculos() {
        return vehiculoRepository.obtenerTodos();
    }

    public List<Vehiculo> obtenerVehiculosPorUsuario(Integer numeroUsuario) {
        if (numeroUsuario == null) {
            throw new IllegalArgumentException("El usuario es obligatorio para consultar sus vehículos.");
        }
        return vehiculoRepository.buscarPorUsuario(numeroUsuario);
    }

    public Vehiculo buscarVehiculoPorPatente(String patente) throws Exception {
        if (patente == null || patente.trim().isEmpty()) {
            throw new IllegalArgumentException("La patente a buscar no puede estar vacía.");
        }

        Vehiculo vehiculo = vehiculoRepository.buscarPorPatente(patente.trim().toUpperCase());
        
        if (vehiculo != null) {
            return vehiculo;
        } else {
            throw new Exception("No se encontró ningún vehículo con la patente: " + patente);
        }
    }

    public void actualizarVehiculo(String patente, Vehiculo vehiculoNuevosDatos) {
        String patenteValida = normalizarYValidarPatente(patente);
        if (vehiculoNuevosDatos == null) {
            throw new IllegalArgumentException("Los nuevos datos del vehículo son obligatorios.");
        }
        vehiculoNuevosDatos.setDescripcion(normalizarYValidarDescripcion(vehiculoNuevosDatos.getDescripcion()));

        vehiculoRepository.actualizar(patenteValida, vehiculoNuevosDatos);
    }

    public void eliminarVehiculo(String patente) {
        if (patente == null || patente.trim().isEmpty()) {
            throw new IllegalArgumentException("La patente no puede estar vacía para eliminar.");
        }
        
        vehiculoRepository.eliminar(patente.trim().toUpperCase());
    }
}
