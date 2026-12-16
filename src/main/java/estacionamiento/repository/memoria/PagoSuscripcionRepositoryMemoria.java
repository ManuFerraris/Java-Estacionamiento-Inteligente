package estacionamiento.repository.memoria;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.repository.PagoSuscripcionRepository;


public class PagoSuscripcionRepositoryMemoria implements PagoSuscripcionRepository {
    
    private final List<PagoSuscripcion> baseDeDatosMemoria;
    private int secuenciaId = 1;

    public PagoSuscripcionRepositoryMemoria() {
        this.baseDeDatosMemoria = new ArrayList<>();
    }

    @Override
    public List<PagoSuscripcion> obtenerTodos() {
        return this.baseDeDatosMemoria;
    }

    @Override
    public PagoSuscripcion buscarPorClave(Integer id) {
        if (id == null) {
            return null;
        }
        for (PagoSuscripcion ps : this.baseDeDatosMemoria) {
            if (Objects.equals(ps.getId(), id)) {
                return ps;
            }
        }
        return null;
    }

    @Override
    public void guardar(PagoSuscripcion pagoSuscripcion) {
        if (pagoSuscripcion.getId() == null) {
            pagoSuscripcion.setId(secuenciaId++);
        } else if (buscarPorClave(pagoSuscripcion.getId()) != null) {
            throw new IllegalArgumentException("Ya existe un Pago idéntico para esta suscripción en el sistema.");
        }
        
        this.baseDeDatosMemoria.add(pagoSuscripcion);
        System.out.println("Memoria: Pago guardado con éxito. Cliente ID: " + 
            pagoSuscripcion.getSuscripcion().getUsuario().getNumero() + " | Plan: " +
            pagoSuscripcion.getSuscripcion().getTipoPlan().getNombre()
        );
    }

    @Override
    public void actualizar(PagoSuscripcion pago) {
        PagoSuscripcion psExistente = buscarPorClave(pago.getId());

        if (psExistente != null) {
            System.out.println("Memoria: Pago actualizado con éxito a estado: " + pago.getEstado());
        } else {
            throw new IllegalArgumentException("No se puede actualizar. No se encontró el pago en memoria.");
        }
    }

    @Override
    public List<PagoSuscripcion> buscarPorSuscripcionYEstado(SuscripcionId suscripcionId, EstadoPago estado) {
        if (suscripcionId == null || estado == null) {
            return List.of();
        }
        return this.baseDeDatosMemoria.stream()
                .filter(p -> p.getSuscripcion() != null
                        && Objects.equals(p.getSuscripcion().getId(), suscripcionId)
                        && p.getEstado() == estado)
                .toList();
    }

    @Override
    public boolean existeComprobanteEmitidoDesde(SuscripcionId suscripcionId, LocalDateTime desde) {
        if (suscripcionId == null || desde == null) {
            return false;
        }
        return this.baseDeDatosMemoria.stream()
                .anyMatch(p -> p.getSuscripcion() != null
                        && Objects.equals(p.getSuscripcion().getId(), suscripcionId)
                        && p.getFechaHoraEmision() != null
                        && !p.getFechaHoraEmision().isBefore(desde)
                        && p.getEstado() != EstadoPago.CANCELADO);
    }

}
