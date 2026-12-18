import { apiFetch } from './httpClient';

export function loginApi({ nombreUsuario, contrasenia }) {
  return apiFetch('/api/v1/auth/login', {
    method: 'POST',
    auth: false,
    body: { nombreUsuario, contrasenia },
  });
}

export function registroApi(datosRegistro) {
  return apiFetch('/api/v1/auth/registro', {
    method: 'POST',
    auth: false,
    body: datosRegistro,
  });
}

export function obtenerPerfilMeApi() {
  return apiFetch('/api/v1/auth/me', {
    method: 'GET',
    auth: true,
  });
}
