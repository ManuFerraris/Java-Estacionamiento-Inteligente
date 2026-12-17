
package estacionamiento.service;

import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.Lugar;
import estacionamiento.repository.CocheraRepository;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.repository.LugarRepository;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;

public class LugarService {

    private final LugarRepository lugarRepository;
    private final LugarRepositoryMySQL lugarRepositoryMySQL;
    private final CocheraRepository cocheraRepository;
    private final CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository;
    private final SuscripcionRepository suscripcionRepository;

    public LugarService(LugarRepositoryMySQL lugarRepository) {
        this(
            lugarRepository,
            new CocheraRepositoryMySQL(),
            new CocheraTipoEstadiaRepositoryMySQL(),
            new SuscripcionRepositoryMySQL()
        );
    }

    public LugarService(
            LugarRepositoryMySQL lugarRepository,
            CocheraRepositoryMySQL cocheraRepository,
            CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository) {
        this(
            lugarRepository,
            cocheraRepository,
            cocheraTipoEstadiaRepository,
            new SuscripcionRepositoryMySQL()
        );
    }

    public LugarService(
            LugarRepository lugarRepository,
            CocheraRepository cocheraRepository,
            CocheraTipoEstadiaRepository cocheraTipoEstadiaRepository,
            SuscripcionRepository suscripcionRepository) {
        this.lugarRepository = lugarRepository;
        this.lugarRepositoryMySQL = (lugarRepository instanceof LugarRepositoryMySQL)
                ? (LugarRepositoryMySQL) lugarRepository
                : null;
        this.cocheraRepository = cocheraRepository;
        this.cocheraTipoEstadiaRepository = cocheraTipoEstadiaRepository;
        this.suscripcionRepository = suscripcionRepository;
    }

    // Validar los datos del lugar
    private void validarDatos(Lugar lugar) {

        if (lugar == null) {
            throw new IllegalArgumentException(
                "El lugar no puede ser nulo."
            );
        }

        if (lugar.getDescripcion() == null ||
            lugar.getDescripcion().trim().isEmpty()) {
            throw new IllegalArgumentException(
                "La descripción del lugar es obligatoria."
            );
        }

        if (lugar.getNumeroPiso() < 0) {
            throw new IllegalArgumentException(
                "El número de piso no puede ser negativo."
            );
        }

        if (lugar.getCochera() == null ||
            lugar.getCochera().getCodigo() == null) {
            throw new IllegalArgumentException(
                "El lugar debe pertenecer a una cochera válida."
            );
        }

        Cochera cochera = cocheraRepository.buscarPorClave(
            lugar.getCochera().getCodigo()
        );

        if (cochera == null) {
            throw new IllegalArgumentException(
                "La cochera seleccionada no existe."
            );
        }

        if (cochera.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "No se pueden asignar lugares a una cochera inactiva."
            );
        }
    }

    // ALTA
    public void registrarLugar(Lugar nuevoLugar) {

        validarDatos(nuevoLugar);

        nuevoLugar.setFechaBaja(null);

        lugarRepository.guardar(nuevoLugar);
    }

    // CONSULTA GENERAL
    public List<Lugar> obtenerTodosLosLugares() {
        return lugarRepository.obtenerTodos();
    }

    // CONSULTA POR CÓDIGO
    public Lugar buscarLugarPorCodigo(Integer codigo) {

        if (codigo == null || codigo <= 0) {
            throw new IllegalArgumentException(
                "El código debe ser un número positivo válido."
            );
        }

        Lugar lugar = lugarRepository.buscarPorClave(codigo);

        if (lugar == null) {
            throw new IllegalArgumentException(
                "No se encontró el lugar con código: " + codigo
            );
        }

        return lugar;
    }

    /**
     * Valida que el lugar físico pertenezca a la cochera autorizada (anti-IDOR SEC-05).
     */
    public void validarPertenenciaACochera(Integer codigoLugar, Integer codigoCocheraAutorizada) {
        if (codigoCocheraAutorizada == null) {
            throw new SecurityException("No se especificó una cochera autorizada.");
        }
        Lugar lugar = buscarLugarPorCodigo(codigoLugar);
        if (lugar.getCochera() == null
                || !codigoCocheraAutorizada.equals(lugar.getCochera().getCodigo())) {
            throw new SecurityException("No tenés autorización para operar sobre un lugar físico de otra cochera.");
        }
    }

    public void actualizarLugarEnCochera(Integer codigoLugar, Lugar lugarActualizado, Integer codigoCocheraAutorizada) {
        validarPertenenciaACochera(codigoLugar, codigoCocheraAutorizada);
        if (lugarActualizado != null && lugarActualizado.getCochera() != null
                && !codigoCocheraAutorizada.equals(lugarActualizado.getCochera().getCodigo())) {
            throw new SecurityException("No podés reasignar un lugar físico hacia una cochera no autorizada.");
        }
        actualizarLugar(codigoLugar, lugarActualizado);
    }

    public void darDeBajaLugarEnCochera(Integer codigoLugar, Integer codigoCocheraAutorizada) {
        validarPertenenciaACochera(codigoLugar, codigoCocheraAutorizada);
        darDeBajaLugar(codigoLugar);
    }

    // MODIFICACIÓN
    public void actualizarLugar(Integer codigo, Lugar lugarActualizado) {

        Lugar lugarExistente = buscarLugarPorCodigo(codigo);

        if (lugarExistente.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "No se puede modificar un lugar inactivo."
            );
        }

        validarDatos(lugarActualizado);

        // Si el lugar se reasigna a otra cochera, validamos que la cochera origen no quede con más cupos que lugares activos
        Integer cocheraOrigen = (lugarExistente.getCochera() != null) ? lugarExistente.getCochera().getCodigo() : null;
        Integer cocheraDestino = (lugarActualizado.getCochera() != null) ? lugarActualizado.getCochera().getCodigo() : null;
        if (cocheraOrigen != null && !cocheraOrigen.equals(cocheraDestino)) {
            if (suscripcionRepository != null && suscripcionRepository.estaLugarAsignadoAMensualistaActivo(codigo)) {
                throw new IllegalArgumentException(
                    "No se puede mover el lugar a otra cochera porque está asignado como box fijo a un mensualista activo."
                );
            }
            validarCapacidadCuposTrasPerderLugar(cocheraOrigen);
        }

        lugarExistente.setNumeroPiso(lugarActualizado.getNumeroPiso());
        lugarExistente.setDescripcion(
            lugarActualizado.getDescripcion().trim()
        );
        lugarExistente.setCochera(lugarActualizado.getCochera());

        lugarRepository.actualizar(codigo, lugarExistente);
    }

    // BAJA LÓGICA
    public void darDeBajaLugar(Integer codigo) {

        Lugar lugar = buscarLugarPorCodigo(codigo);

        if (lugar.getFechaBaja() != null) {
            throw new IllegalArgumentException(
                "El lugar ya se encuentra inactivo."
            );
        }

        if (lugarRepository.tieneReservasActivasPorLugar(codigo)) {
            throw new IllegalArgumentException(
                "No se puede dar de baja el lugar porque tiene reservas activas."
            );
        }

        if (suscripcionRepository != null && suscripcionRepository.estaLugarAsignadoAMensualistaActivo(codigo)) {
            throw new IllegalArgumentException(
                "No se puede dar de baja el lugar porque está asignado como box fijo a un mensualista activo."
            );
        }

        if (lugar.getCochera() != null && lugar.getCochera().getCodigo() != null) {
            validarCapacidadCuposTrasPerderLugar(lugar.getCochera().getCodigo());
        }

        lugarRepository.darDeBajaLugar(codigo);
    }

    private void validarCapacidadCuposTrasPerderLugar(Integer codigoCochera) {
        long lugaresActivosActuales = lugarRepository.contarLugaresActivosPorCochera(codigoCochera);
        long lugaresDisponiblesEventualesActuales = lugarRepository.contarLugaresActivosDisponiblesParaEventuales(codigoCochera);
        long mensualistasActivos = Math.max(0L, lugaresActivosActuales - lugaresDisponiblesEventualesActuales);

        Cochera cochera = (cocheraRepository != null) ? cocheraRepository.buscarPorClave(codigoCochera) : null;
        int cupoMensualistasConfigurado = (cochera != null) ? cochera.getCupoMensualistas() : 0;
        long cupoReservadoMensual = Math.max(cupoMensualistasConfigurado, mensualistasActivos);

        long lugaresActivosRestantes = Math.max(0L, lugaresActivosActuales - 1);
        int sumaCuposEventuales = cocheraTipoEstadiaRepository.sumarCuposPorCochera(codigoCochera);

        if (sumaCuposEventuales + cupoReservadoMensual > lugaresActivosRestantes) {
            throw new IllegalArgumentException(
                "No se puede dar de baja o mover el lugar porque la cochera tiene " + sumaCuposEventuales +
                " cupo(s) eventual(es) y " + cupoReservadoMensual + " cupo(s) de mensualistas (" +
                (sumaCuposEventuales + cupoReservadoMensual) + " en total), y quedarían solo " +
                lugaresActivosRestantes + " lugar(es) físico(s) activo(s). Reduzca primero los cupos de la cochera."
            );
        }
    }

    // REACTIVACIÓN
    public void reactivarLugar(Integer codigo) {

        Lugar lugar = buscarLugarPorCodigo(codigo);

        if (lugar.getFechaBaja() == null) {
            throw new IllegalArgumentException(
                "El lugar ya se encuentra activo."
            );
        }

        validarDatos(lugar);

        if (lugarRepositoryMySQL == null) {
            throw new IllegalArgumentException("Se requiere LugarRepositoryMySQL para reactivar un lugar.");
        }
        lugarRepositoryMySQL.reactivar(codigo);
    }

    // CONSULTA POR COCHERA
    public List<Lugar> obtenerLugaresPorCochera(int codigoCochera) {
        return lugarRepository.obtenerPorCochera(codigoCochera);
    }
}
