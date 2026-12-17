
package estacionamiento.service;

import estacionamiento.domain.TipoPlan;
import estacionamiento.repository.TipoPlanRepository;

import java.time.LocalDate;
import java.util.List;

public class TipoPlanService {

    private final TipoPlanRepository tipoPlanRepository;

    public TipoPlanService(TipoPlanRepository tipoPlanRepository) {
        this.tipoPlanRepository = tipoPlanRepository;
    }

    private boolean esNuloOBlanco(String valor) {
        return valor == null || valor.trim().isEmpty();
    }

    private void validarYNormalizarReglas(TipoPlan plan) {
        if (plan.getPorcentajeDescuento() == null) {
            plan.setPorcentajeDescuento(0);
        }
        if (plan.getPorcentajeDescuento() < 0 || plan.getPorcentajeDescuento() > 100) {
            throw new IllegalArgumentException("El porcentaje de descuento debe estar entre 0 y 100.");
        }

        if (plan.getDiasAnticipacionMax() == null) {
            plan.setDiasAnticipacionMax(7);
        }
        if (plan.getDiasAnticipacionMax() < 1 || plan.getDiasAnticipacionMax() > 365) {
            throw new IllegalArgumentException("Los días máximos de anticipación deben estar entre 1 y 365.");
        }

        if (plan.getReembolsoCancelacion24h() == null) {
            plan.setReembolsoCancelacion24h(Boolean.TRUE);
        }

        if (plan.getIncluyeBoxMensual() == null) {
            plan.setIncluyeBoxMensual(Boolean.FALSE);
        }
    }

    public void registrarTipoPlan(TipoPlan nuevoTipoPlan) {
        if (nuevoTipoPlan == null) {
            throw new IllegalArgumentException("No se puede registrar un tipo de plan nulo.");
        }

        if (esNuloOBlanco(nuevoTipoPlan.getNombre())) {
            throw new IllegalArgumentException("El nombre del tipo de plan es obligatorio.");
        }

        if (esNuloOBlanco(nuevoTipoPlan.getDetalle())) {
            throw new IllegalArgumentException("El detalle del tipo de plan es obligatorio.");
        }

        if (nuevoTipoPlan.getFechaBaja() != null) {
            throw new IllegalArgumentException("Un plan nuevo no puede registrarse con una fecha de baja.");
        }

        validarYNormalizarReglas(nuevoTipoPlan);

        tipoPlanRepository.guardar(nuevoTipoPlan);
    }

    public List<TipoPlan> obtenerTodosLosTiposDePlan() {
        return tipoPlanRepository.obtenerTodos();
    }

    public TipoPlan buscarTipoPlanPorCodigo(Integer codigo) {
        if (codigo == null || codigo <= 0) {
            throw new IllegalArgumentException("El código del tipo de plan debe ser válido.");
        }

        TipoPlan tipoPlan = tipoPlanRepository.buscarPorClave(codigo);

        if (tipoPlan == null) {
            throw new IllegalArgumentException(
                "No existe un tipo de plan con el código " + codigo + ".");
        }

        return tipoPlan;
    }

    public void actualizarTipoPlan(Integer codigo, TipoPlan planAActualizar) {
        if (planAActualizar == null) {
            throw new IllegalArgumentException("El plan a actualizar no puede ser nulo.");
        }

        TipoPlan planExistente = buscarTipoPlanPorCodigo(codigo);

        if (esNuloOBlanco(planAActualizar.getNombre())) {
            throw new IllegalArgumentException("El nombre del plan es obligatorio.");
        }

        if (esNuloOBlanco(planAActualizar.getDetalle())) {
            throw new IllegalArgumentException("El detalle del plan es obligatorio.");
        }

        if (planAActualizar.getPorcentajeDescuento() == null) {
            planAActualizar.setPorcentajeDescuento(planExistente.getPorcentajeDescuento());
        }
        if (planAActualizar.getDiasAnticipacionMax() == null) {
            planAActualizar.setDiasAnticipacionMax(planExistente.getDiasAnticipacionMax());
        }
        if (planAActualizar.getReembolsoCancelacion24h() == null) {
            planAActualizar.setReembolsoCancelacion24h(planExistente.getReembolsoCancelacion24h());
        }
        if (planAActualizar.getIncluyeBoxMensual() == null) {
            planAActualizar.setIncluyeBoxMensual(planExistente.getIncluyeBoxMensual());
        }
        validarYNormalizarReglas(planAActualizar);

        planAActualizar.setFechaBaja(planExistente.getFechaBaja());

        tipoPlanRepository.actualizar(codigo, planAActualizar);
    }

    public void eliminarTipoPlan(Integer codigo) {
        darDeBaja(codigo);
    }

    public void darDeBaja(Integer codigo) {
        TipoPlan tp = buscarTipoPlanPorCodigo(codigo);

        if (tp.getFechaBaja() == null) {
            tp.setFechaBaja(LocalDate.now());
            tipoPlanRepository.actualizar(codigo, tp);
        }
    }

    public void darDeAltaPostBaja(Integer codigo) {
        TipoPlan tp = buscarTipoPlanPorCodigo(codigo);

        if (tp.getFechaBaja() != null) {
            tp.setFechaBaja(null);
            tipoPlanRepository.actualizar(codigo, tp);
        }
    }
}
