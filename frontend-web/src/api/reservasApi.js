import { apiFetch } from './httpClient';

export function obtenerReservasApi() {
  return apiFetch('/api/v1/reservas', {
    method: 'GET',
    auth: true,
  });
}

export function crearReservaApi({ patente, idCochera, idTipoEstadia, fechaDesde, fechaHasta }) {
  return apiFetch('/api/v1/reservas', {
    method: 'POST',
    auth: true,
    body: {
      patente,
      idCochera: Number(idCochera),
      idTipoEstadia: Number(idTipoEstadia),
      fechaDesde,
      fechaHasta,
    },
  });
}

export function cancelarReservaApi({ patente, idTipoEstadia, fechaDesde }) {
  return apiFetch('/api/v1/reservas/cancelar', {
    method: 'POST',
    auth: true,
    body: {
      patente,
      idTipoEstadia: Number(idTipoEstadia),
      fechaDesde,
    },
  });
}

export function pagarPendienteApi(idPago) {
  return apiFetch('/api/v1/reservas/pagar-pendiente', {
    method: 'POST',
    auth: true,
    body: {
      idPago: Number(idPago),
    },
  });
}
