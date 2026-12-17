package estacionamiento.repository;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.PadronMorosidadDTO;

import java.time.LocalDateTime;
import java.util.List;

public interface SuscripcionRepository {
	Suscripcion buscarPorClave(SuscripcionId id);
    void guardar(Suscripcion suscripcion);
    List<Suscripcion> obtenerTodas();
    void actualizar(Suscripcion suscripcion);
    void eliminar(int codigoTP, int numeroUsuario, LocalDateTime fechaDesde);
    Suscripcion buscarActivaPorUsuario(int numeroUsuario);
    Suscripcion buscarUltimaPorUsuario(int numeroUsuario);
    List<Suscripcion> obtenerPorEstado(EstadoSuscripcion estado);
    boolean estaLugarAsignadoAMensualistaActivo(int codigoLugar);
    List<Suscripcion> obtenerMensualistasActivosPorCochera(int codigoCochera);
    List<PadronMorosidadDTO> filtrarPadronMorosidad(EstadoSuscripcion estadoSub, EstadoPago estadoPago, boolean soloSinPagos);
}
