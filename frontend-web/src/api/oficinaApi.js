import { apiFetch } from './httpClient';

// --- Usuarios y Asignaciones ---
export function obtenerUsuariosOficinaApi() {
  return apiFetch('/api/v1/oficina/usuarios', { method: 'GET' });
}

export function crearUsuarioOficinaApi(payload) {
  return apiFetch('/api/v1/oficina/usuarios', { method: 'POST', body: payload });
}

export function actualizarUsuarioOficinaApi(numero, payload) {
  return apiFetch(`/api/v1/oficina/usuarios/${numero}`, { method: 'PUT', body: payload });
}

export function darDeBajaUsuarioOficinaApi(numero) {
  return apiFetch(`/api/v1/oficina/usuarios/${numero}/baja`, { method: 'POST' });
}

export function reactivarUsuarioOficinaApi(numero) {
  return apiFetch(`/api/v1/oficina/usuarios/${numero}/alta`, { method: 'POST' });
}

export function asignarCocheraEncargadoApi(numeroUsuario, codigoCochera) {
  return apiFetch('/api/v1/oficina/usuarios/asignaciones', {
    method: 'POST',
    body: { numeroUsuario, codigoCochera },
  });
}

export function finalizarAsignacionEncargadoApi(numeroUsuario, codigoCochera) {
  return apiFetch('/api/v1/oficina/usuarios/asignaciones/finalizar', {
    method: 'POST',
    body: { numeroUsuario, codigoCochera },
  });
}

// --- Cocheras ---
export function obtenerCocherasOficinaApi() {
  return apiFetch('/api/v1/oficina/cocheras', { method: 'GET' });
}

export function crearCocheraOficinaApi(payload) {
  return apiFetch('/api/v1/oficina/cocheras', { method: 'POST', body: payload });
}

export function actualizarCocheraOficinaApi(codigo, payload) {
  return apiFetch(`/api/v1/oficina/cocheras/${codigo}`, { method: 'PUT', body: payload });
}

export function darDeBajaCocheraOficinaApi(codigo) {
  return apiFetch(`/api/v1/oficina/cocheras/${codigo}/baja`, { method: 'POST' });
}

export function reactivarCocheraOficinaApi(codigo) {
  return apiFetch(`/api/v1/oficina/cocheras/${codigo}/alta`, { method: 'POST' });
}

// --- Lugares ---
export function obtenerLugaresOficinaApi({ codigoCochera, numeroPiso } = {}) {
  const params = new URLSearchParams();
  if (codigoCochera != null && codigoCochera !== '') params.set('codigoCochera', String(codigoCochera));
  if (numeroPiso != null && numeroPiso !== '') params.set('numeroPiso', String(numeroPiso));
  const qs = params.toString();
  return apiFetch(`/api/v1/oficina/lugares${qs ? `?${qs}` : ''}`, { method: 'GET' });
}

export function crearLugarOficinaApi(payload) {
  return apiFetch('/api/v1/oficina/lugares', { method: 'POST', body: payload });
}

export function actualizarLugarOficinaApi(codigo, payload) {
  return apiFetch(`/api/v1/oficina/lugares/${codigo}`, { method: 'PUT', body: payload });
}

export function darDeBajaLugarOficinaApi(codigo) {
  return apiFetch(`/api/v1/oficina/lugares/${codigo}/baja`, { method: 'POST' });
}

export function reactivarLugarOficinaApi(codigo) {
  return apiFetch(`/api/v1/oficina/lugares/${codigo}/alta`, { method: 'POST' });
}

// --- Catálogos ---
export function obtenerTiposEstadiaApi() {
  return apiFetch('/api/v1/oficina/tipos-estadia', { method: 'GET' });
}

export function crearTipoEstadiaApi(descripcion) {
  return apiFetch('/api/v1/oficina/tipos-estadia', { method: 'POST', body: { descripcion } });
}

export function actualizarTipoEstadiaApi(numero, descripcion) {
  return apiFetch(`/api/v1/oficina/tipos-estadia/${numero}`, { method: 'PUT', body: { descripcion } });
}

export function eliminarTipoEstadiaApi(numero) {
  return apiFetch(`/api/v1/oficina/tipos-estadia/${numero}`, { method: 'DELETE' });
}

export function obtenerTiposVehiculoOficinaApi() {
  return apiFetch('/api/v1/oficina/tipos-vehiculo', { method: 'GET' });
}

export function crearTipoVehiculoApi(nombre) {
  return apiFetch('/api/v1/oficina/tipos-vehiculo', { method: 'POST', body: { nombre } });
}

export function actualizarTipoVehiculoApi(numero, nombre) {
  return apiFetch(`/api/v1/oficina/tipos-vehiculo/${numero}`, { method: 'PUT', body: { nombre } });
}

export function eliminarTipoVehiculoApi(numero) {
  return apiFetch(`/api/v1/oficina/tipos-vehiculo/${numero}`, { method: 'DELETE' });
}

export function obtenerTiposPlanOficinaApi() {
  return apiFetch('/api/v1/oficina/tipos-plan', { method: 'GET' });
}

export function crearTipoPlanApi(payload) {
  return apiFetch('/api/v1/oficina/tipos-plan', { method: 'POST', body: payload });
}

export function actualizarTipoPlanApi(codigo, payload) {
  return apiFetch(`/api/v1/oficina/tipos-plan/${codigo}`, { method: 'PUT', body: payload });
}

export function darDeBajaTipoPlanApi(codigo) {
  return apiFetch(`/api/v1/oficina/tipos-plan/${codigo}/baja`, { method: 'POST' });
}

export function reactivarTipoPlanApi(codigo) {
  return apiFetch(`/api/v1/oficina/tipos-plan/${codigo}/alta`, { method: 'POST' });
}

export function obtenerBeneficiosOficinaApi() {
  return apiFetch('/api/v1/oficina/beneficios', { method: 'GET' });
}

export function crearBeneficioApi(codigoPlan, descripcion) {
  return apiFetch('/api/v1/oficina/beneficios', { method: 'POST', body: { codigoPlan, descripcion } });
}

export function actualizarBeneficioApi(codigoPlan, numero, descripcion) {
  return apiFetch(`/api/v1/oficina/beneficios/${codigoPlan}/${numero}`, {
    method: 'PUT',
    body: { descripcion },
  });
}

export function darDeBajaBeneficioApi(codigoPlan, numero) {
  return apiFetch(`/api/v1/oficina/beneficios/${codigoPlan}/${numero}/baja`, { method: 'POST' });
}

export function reactivarBeneficioApi(codigoPlan, numero) {
  return apiFetch(`/api/v1/oficina/beneficios/${codigoPlan}/${numero}/alta`, { method: 'POST' });
}

// --- Precios Históricos ---
export function obtenerPreciosHistoricosApi() {
  return apiFetch('/api/v1/oficina/precios-historicos', { method: 'GET' });
}

export function crearPrecioPlanApi(codigoPlan, precio) {
  return apiFetch('/api/v1/oficina/precios-historicos/planes', {
    method: 'POST',
    body: { codigoPlan, precio },
  });
}

export function actualizarPrecioPlanApi(codigoPlan, fechaDesde, precio) {
  return apiFetch('/api/v1/oficina/precios-historicos/planes', {
    method: 'PUT',
    body: { codigoPlan, fechaDesde, precio },
  });
}

export function eliminarPrecioPlanApi(codigoPlan, fechaDesde) {
  const qs = new URLSearchParams({ codigoPlan: String(codigoPlan), fechaDesde }).toString();
  return apiFetch(`/api/v1/oficina/precios-historicos/planes?${qs}`, { method: 'DELETE' });
}

export function crearPrecioVehiculoApi(numeroTipoVehiculo, precio) {
  return apiFetch('/api/v1/oficina/precios-historicos/vehiculos', {
    method: 'POST',
    body: { numeroTipoVehiculo, precio },
  });
}

export function actualizarPrecioVehiculoApi(numeroTipoVehiculo, fechaDesde, precio) {
  return apiFetch('/api/v1/oficina/precios-historicos/vehiculos', {
    method: 'PUT',
    body: { numeroTipoVehiculo, fechaDesde, precio },
  });
}

export function eliminarPrecioVehiculoApi(numeroTipoVehiculo, fechaDesde) {
  const qs = new URLSearchParams({
    numeroTipoVehiculo: String(numeroTipoVehiculo),
    fechaDesde,
  }).toString();
  return apiFetch(`/api/v1/oficina/precios-historicos/vehiculos?${qs}`, { method: 'DELETE' });
}

// --- Suscripciones y Pagos de Suscripciones ---
export function obtenerSuscripcionesOficinaApi() {
  return apiFetch('/api/v1/oficina/suscripciones', { method: 'GET' });
}

export function gestionarSuscripcionOficinaApi(payload) {
  return apiFetch('/api/v1/oficina/suscripciones', { method: 'POST', body: payload });
}

export function cancelarSuscripcionOficinaApi(payload) {
  return apiFetch('/api/v1/oficina/suscripciones/cancelar', { method: 'POST', body: payload });
}

export function cancelarDowngradeOficinaApi(numeroUsuario) {
  return apiFetch('/api/v1/oficina/suscripciones/cancelar-downgrade', {
    method: 'POST',
    body: { numeroUsuario },
  });
}

export function obtenerPagosSuscripcionesOficinaApi() {
  return apiFetch('/api/v1/oficina/pagos-suscripciones', { method: 'GET' });
}

export function cobrarPagoSuscripcionApi(idPagoSuscripcion, tipoPago) {
  return apiFetch(`/api/v1/oficina/pagos-suscripciones/${idPagoSuscripcion}/cobrar`, {
    method: 'POST',
    body: { tipoPago },
  });
}

export function anularPagoSuscripcionApi(idPagoSuscripcion) {
  return apiFetch(`/api/v1/oficina/pagos-suscripciones/${idPagoSuscripcion}/anular`, {
    method: 'POST',
  });
}
