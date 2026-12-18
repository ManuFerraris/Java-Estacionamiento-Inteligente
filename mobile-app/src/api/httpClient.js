import { Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';

export const TOKEN_STORAGE_KEY = 'sp_jwt_token';

const RAW_BASE_URL =
  process.env.EXPO_PUBLIC_API_BASE_URL || 'http://192.168.1.100:8080/backend-estacionamiento';

export const API_BASE_URL = RAW_BASE_URL.replace(/\/+$/, '');

let memoryTokenFallback = null;
let unauthorizedHandler = null;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = typeof handler === 'function' ? handler : null;
}

export async function getStoredToken() {
  if (Platform.OS === 'web') {
    return memoryTokenFallback;
  }
  try {
    return await SecureStore.getItemAsync(TOKEN_STORAGE_KEY);
  } catch {
    return memoryTokenFallback;
  }
}

export async function setStoredToken(token) {
  memoryTokenFallback = token || null;
  if (Platform.OS === 'web') {
    return;
  }
  try {
    if (token) {
      await SecureStore.setItemAsync(TOKEN_STORAGE_KEY, token);
    } else {
      await SecureStore.deleteItemAsync(TOKEN_STORAGE_KEY);
    }
  } catch {
    // Fallback en memoria si SecureStore no está disponible en el entorno actual
  }
}

export async function clearStoredToken() {
  await setStoredToken(null);
}

export class ApiError extends Error {
  constructor(status, message, retryAfter = null) {
    super(message || 'Ocurrió un error al comunicarse con el servidor.');
    this.name = 'ApiError';
    this.status = status;
    this.retryAfter = retryAfter;
  }
}

/**
 * Cliente HTTP centralizado para consumir /api/v1/* desde React Native.
 * Adjunta Authorization: Bearer <jwt> leído desde expo-secure-store y
 * limpia la sesión automáticamente ante respuestas 401.
 */
export async function apiFetch(path, options = {}) {
  const { method = 'GET', body, auth = true, headers = {} } = options;

  const finalHeaders = {
    Accept: 'application/json',
    ...headers,
  };

  if (body !== undefined) {
    finalHeaders['Content-Type'] = 'application/json';
  }

  if (auth) {
    const token = await getStoredToken();
    if (token) {
      finalHeaders.Authorization = `Bearer ${token}`;
    }
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers: finalHeaders,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(
      0,
      `No se pudo conectar con ${API_BASE_URL}. Verificá que tu celular y la PC estén en el mismo Wi-Fi y que Tomcat esté corriendo.`
    );
  }

  const retryAfter = response.headers.get('Retry-After');
  let payload = null;
  const contentType = response.headers.get('Content-Type') || '';
  if (contentType.includes('application/json')) {
    try {
      payload = await response.json();
    } catch {
      payload = null;
    }
  }

  if (response.status === 401 && auth) {
    await clearStoredToken();
    if (unauthorizedHandler) {
      unauthorizedHandler();
    }
  }

  if (!response.ok || (payload && payload.ok === false)) {
    const mensajeError =
      payload?.error ||
      (response.status === 429
        ? 'Demasiados intentos. Esperá unos minutos antes de reintentar.'
        : response.status === 401
          ? 'Tu sesión expiró o no estás autenticado.'
          : `Error HTTP ${response.status}.`);
    throw new ApiError(response.status, mensajeError, retryAfter);
  }

  return payload ? payload.data : null;
}
