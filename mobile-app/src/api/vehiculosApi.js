import { apiFetch } from './httpClient';

export function obtenerVehiculosApi({ incluirTipos = true } = {}) {
  const query = incluirTipos ? '?incluirTipos=true' : '';
  return apiFetch(`/api/v1/vehiculos${query}`, {
    method: 'GET',
    auth: true,
  });
}

export function registrarVehiculoApi({ patente, descripcion, idTipoVehiculo }) {
  return apiFetch('/api/v1/vehiculos', {
    method: 'POST',
    auth: true,
    body: {
      patente,
      descripcion,
      idTipoVehiculo: Number(idTipoVehiculo),
    },
  });
}

export function eliminarVehiculoApi(patente) {
  return apiFetch(`/api/v1/vehiculos/${encodeURIComponent(patente)}`, {
    method: 'DELETE',
    auth: true,
  });
}
