import { apiFetch } from './httpClient';

export function obtenerCocherasApi() {
  return apiFetch('/api/v1/cocheras', {
    method: 'GET',
    auth: false,
  });
}

export function consultarDisponibilidadApi({
  idCochera,
  idTipoEstadia,
  fechaDesde,
  fechaHasta,
}) {
  const params = new URLSearchParams({
    idCochera: String(idCochera),
    idTipoEstadia: String(idTipoEstadia),
    fechaDesde,
    fechaHasta,
  });
  return apiFetch(`/api/v1/cocheras?${params.toString()}`, {
    method: 'GET',
    auth: false,
  });
}
