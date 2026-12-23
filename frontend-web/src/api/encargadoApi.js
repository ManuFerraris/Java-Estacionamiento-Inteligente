import { apiFetch } from './httpClient';

export function obtenerPanelEncargadoApi(idCochera) {
  const qs = idCochera != null ? `?idCochera=${encodeURIComponent(idCochera)}` : '';
  return apiFetch(`/api/v1/encargado/panel${qs}`, { method: 'GET' });
}

export function configurarCuposEncargadoApi({ codigoCochera, cuposPorTipoEstadia, cupoMensualistas }) {
  return apiFetch('/api/v1/encargado/cupos', {
    method: 'POST',
    body: { codigoCochera, cuposPorTipoEstadia, cupoMensualistas },
  });
}

export function asignarMensualistaEncargadoApi({ codigoCochera, numeroUsuario, codigoPlan, codigoLugar }) {
  return apiFetch('/api/v1/encargado/mensualistas', {
    method: 'POST',
    body: { codigoCochera, numeroUsuario, codigoPlan, codigoLugar },
  });
}

export function crearLugarEncargadoApi({ codigoCochera, numeroPiso, descripcion }) {
  return apiFetch('/api/v1/encargado/lugares', {
    method: 'POST',
    body: { codigoCochera, numeroPiso, descripcion },
  });
}

export function actualizarLugarEncargadoApi(codigoLugar, { codigoCochera, numeroPiso, descripcion }) {
  return apiFetch(`/api/v1/encargado/lugares/${codigoLugar}`, {
    method: 'PUT',
    body: { codigoCochera, numeroPiso, descripcion },
  });
}

export function darDeBajaLugarEncargadoApi(codigoLugar, codigoCochera) {
  return apiFetch(`/api/v1/encargado/lugares/${codigoLugar}/baja`, {
    method: 'POST',
    body: { codigoCochera },
  });
}

export function registrarIngresoReservaApi(payload) {
  return apiFetch('/api/v1/encargado/reservas/ingreso', { method: 'POST', body: payload });
}

export function procesarSalidaReservaApi(payload) {
  return apiFetch('/api/v1/encargado/reservas/salida', { method: 'POST', body: payload });
}

export function cobrarReservaManualApi(payload) {
  return apiFetch('/api/v1/encargado/reservas/cobrar-manual', { method: 'POST', body: payload });
}

export function generarQrMpExcedenteApi(payload) {
  return apiFetch('/api/v1/encargado/reservas/qr-mp', { method: 'POST', body: payload });
}

export function liberarBarreraPorMpApi(payload) {
  return apiFetch('/api/v1/encargado/reservas/liberar-mp', { method: 'POST', body: payload });
}

export function consultarEstadoPagoEncargadoApi(idPago) {
  return apiFetch(`/api/v1/encargado/pagos/${idPago}/estado`, { method: 'GET' });
}

export function operarBarreraTotemApi(payload) {
  return apiFetch('/api/v1/encargado/barrera', { method: 'POST', body: payload });
}

export function verificarPagoBarreraApi(idPago) {
  return apiFetch(`/api/v1/encargado/barrera/verificar-pago?idPago=${encodeURIComponent(idPago)}`, {
    method: 'GET',
  });
}
