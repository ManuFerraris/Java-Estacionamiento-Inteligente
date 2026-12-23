export const TOKEN_STORAGE_KEY = 'sp_jwt_token';

const RAW_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/backend-estacionamiento';

export const API_BASE_URL = RAW_BASE_URL.replace(/\/+$/, '');

let unauthorizedHandler = null;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = typeof handler === 'function' ? handler : null;
}

export function getStoredToken() {
  try {
    return localStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token) {
  try {
    if (token) {
      localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
  } catch {
    // Entorno sin almacenamiento local disponible
  }
}

export function clearStoredToken() {
  setStoredToken(null);
}

export class ApiError extends Error {
  constructor(status, message, retryAfter = null, data = null) {
    super(message || 'Ocurrió un error al comunicarse con el servidor.');
    this.name = 'ApiError';
    this.status = status;
    this.retryAfter = retryAfter;
    this.data = data;
  }
}

/**
 * Wrapper centralizado de fetch para la API REST v1 ({ ok, data, error }).
 *
 * @param {string} path Ruta relativa comenzando con /api/v1/...
 * @param {object} [options]
 * @param {string} [options.method='GET']
 * @param {object} [options.body] Objeto JS a serializar como JSON
 * @param {boolean} [options.auth=true] Si adjunta Authorization: Bearer y dispara logout en 401
 * @param {object} [options.headers] Headers adicionales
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
    const token = getStoredToken();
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
      'No se pudo conectar con el servidor. Verificá que el backend en Tomcat esté encendido.'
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
    clearStoredToken();
    if (unauthorizedHandler) {
      unauthorizedHandler();
    }
  }

  if (!response.ok || (payload && payload.ok === false)) {
    const mensajeError =
      payload?.error ||
      (response.status === 429
        ? 'Demasiados intentos. Esperá unos minutos antes de volver a intentarlo.'
        : response.status === 401
          ? 'Tu sesión expiró o no estás autenticado.'
          : `Error HTTP ${response.status}.`);
    throw new ApiError(response.status, mensajeError, retryAfter, payload?.data ?? null);
  }

  return payload ? payload.data : null;
}
