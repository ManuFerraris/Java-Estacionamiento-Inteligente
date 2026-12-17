package estacionamiento.repository;

import java.time.LocalDateTime;
import java.util.List;
import estacionamiento.domain.Lugar;

public interface LugarRepository {
    Lugar guardar(Lugar lugar);
    Lugar buscarPorClave(int codigo); 
    List<Lugar> obtenerTodos();
    void actualizar(int codigoEditar, Lugar lugar);
    void darDeBajaLugar(int codigo);
    Lugar obtenerPrimerLugarLibre(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta);
    Long contarLugaresLibres(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta);
    List<Lugar> obtenerPorCochera(int codigoCochera);
    boolean tieneReservasActivasPorLugar(Integer codigoLugar);
    long contarLugaresActivosPorCochera(int codigoCochera);
    long contarLugaresActivosDisponiblesParaEventuales(int codigoCochera);
    Lugar obtenerPrimerLugarDisponibleParaMensualista(int codigoCochera);
}
