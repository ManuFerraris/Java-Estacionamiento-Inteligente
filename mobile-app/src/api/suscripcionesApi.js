import { apiFetch } from './httpClient';

export function obtenerMiPlanApi() {
  return apiFetch('/api/v1/suscripciones/mi-plan', {
    method: 'GET',
    auth: true,
  });
}

export function obtenerPlanesDisponiblesApi() {
  return apiFetch('/api/v1/suscripciones/planes', {
    method: 'GET',
    auth: true,
  });
}

export function cambiarPlanApi(codigoPlan) {
  return apiFetch('/api/v1/suscripciones/cambiar-plan', {
    method: 'POST',
    auth: true,
    body: {
      codigoPlan: Number(codigoPlan),
    },
  });
}

export function cancelarDowngradeApi() {
  return apiFetch('/api/v1/suscripciones/cancelar-downgrade', {
    method: 'POST',
    auth: true,
    body: {},
  });
}

export function pagarSuscripcionPendienteApi(idPagoSuscripcion) {
  return apiFetch('/api/v1/suscripciones/pagar-pendiente', {
    method: 'POST',
    auth: true,
    body: {
      idPagoSuscripcion: Number(idPagoSuscripcion),
    },
  });
}
