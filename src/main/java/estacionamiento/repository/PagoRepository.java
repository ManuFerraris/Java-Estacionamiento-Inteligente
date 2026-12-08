package estacionamiento.repository;

import java.util.List;
import estacionamiento.domain.Pago;

public interface PagoRepository {
	void guardar(Pago pago);
    Pago buscarPorClave(Integer numero);
    boolean perteneceAlUsuario(Integer idPago, Integer idUsuario);
    List<Pago> obtenerTodos();
    void actualizar(Pago pago);
    void eliminar(Integer numero);

}
