package estacionamiento.repository;

import java.time.LocalDateTime;
import java.util.List;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.claves.SuscripcionId;

public interface PagoSuscripcionRepository {
    void guardar(PagoSuscripcion pago);
    void actualizar(PagoSuscripcion pago);
    PagoSuscripcion buscarPorClave(Integer id);
    List<PagoSuscripcion> obtenerTodos();
    List<PagoSuscripcion> buscarPorSuscripcionYEstado(SuscripcionId suscripcionId, EstadoPago estado);
    boolean existeComprobanteEmitidoDesde(SuscripcionId suscripcionId, LocalDateTime desde);
}
