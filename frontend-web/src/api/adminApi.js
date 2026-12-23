import { apiFetch } from './httpClient';

export function obtenerCentroReportesApi({ desde, hasta, tipoVehiculo, estado, origenIngreso } = {}) {
  const params = new URLSearchParams();
  if (desde) params.set('desde', desde);
  if (hasta) params.set('hasta', hasta);
  if (tipoVehiculo) params.set('tipoVehiculo', tipoVehiculo);
  if (estado) params.set('estado', estado);
  if (origenIngreso) params.set('origenIngreso', origenIngreso);
  const qs = params.toString();
  return apiFetch(`/api/v1/admin/reportes${qs ? `?${qs}` : ''}`, { method: 'GET' });
}

export function obtenerReporteDemandaApi({ desde, hasta, tipoVehiculo, estado } = {}) {
  const params = new URLSearchParams();
  if (desde) params.set('desde', desde);
  if (hasta) params.set('hasta', hasta);
  if (tipoVehiculo) params.set('tipoVehiculo', tipoVehiculo);
  if (estado) params.set('estado', estado);
  const qs = params.toString();
  return apiFetch(`/api/v1/admin/reportes/demanda${qs ? `?${qs}` : ''}`, { method: 'GET' });
}

export function obtenerReporteFinancieroApi({ fechaDesde, fechaHasta, origenIngreso } = {}) {
  const params = new URLSearchParams();
  if (fechaDesde) params.set('fechaDesde', fechaDesde);
  if (fechaHasta) params.set('fechaHasta', fechaHasta);
  if (origenIngreso) params.set('origenIngreso', origenIngreso);
  const qs = params.toString();
  return apiFetch(`/api/v1/admin/reportes/financiero${qs ? `?${qs}` : ''}`, { method: 'GET' });
}

export function obtenerPadronMorosidadApi({ filtroSuscripcion, filtroPago } = {}) {
  const params = new URLSearchParams();
  if (filtroSuscripcion) params.set('filtroSuscripcion', filtroSuscripcion);
  if (filtroPago) params.set('filtroPago', filtroPago);
  const qs = params.toString();
  return apiFetch(`/api/v1/admin/padron-morosidad${qs ? `?${qs}` : ''}`, { method: 'GET' });
}
