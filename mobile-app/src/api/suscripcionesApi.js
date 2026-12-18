import { apiFetch } from './httpClient';

export function obtenerMiPlanApi() {
  return apiFetch('/api/v1/suscripciones/mi-plan', {
    method: 'GET',
    auth: true,
  });
}
