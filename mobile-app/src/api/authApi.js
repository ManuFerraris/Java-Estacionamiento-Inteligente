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

export function actualizarPerfilApi(datosPerfil) {
  return apiFetch('/api/v1/auth/perfil', {
    method: 'PUT',
    auth: true,
    body: datosPerfil,
  });
}

export function cambiarContraseniaApi(datosPassword) {
  return apiFetch('/api/v1/auth/password', {
    method: 'PUT',
    auth: true,
    body: datosPassword,
  });
}
