import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { loginApi, obtenerPerfilMeApi, registroApi } from '../api/authApi';
import {
  clearStoredToken,
  getStoredToken,
  setStoredToken,
  setUnauthorizedHandler,
} from '../api/httpClient';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => getStoredToken());
  const [usuario, setUsuario] = useState(null);
  const [cargando, setCargando] = useState(() => Boolean(getStoredToken()));

  const logout = useCallback(() => {
    clearStoredToken();
    setToken(null);
    setUsuario(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  const refrescarPerfil = useCallback(async () => {
    const tokenActual = getStoredToken();
    if (!tokenActual) {
      setUsuario(null);
      setCargando(false);
      return null;
    }
    setCargando(true);
    try {
      const perfil = await obtenerPerfilMeApi();
      setUsuario(perfil);
      setToken(tokenActual);
      return perfil;
    } catch {
      clearStoredToken();
      setToken(null);
      setUsuario(null);
      return null;
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    if (getStoredToken()) {
      refrescarPerfil();
    } else {
      setCargando(false);
    }
  }, [refrescarPerfil]);

  const login = useCallback(async (credenciales) => {
    const data = await loginApi(credenciales);
    setStoredToken(data.token);
    setToken(data.token);
    setUsuario(data.usuario);
    return data;
  }, []);

  const registro = useCallback(async (datos) => {
    const data = await registroApi(datos);
    setStoredToken(data.token);
    setToken(data.token);
    setUsuario(data.usuario);
    return data;
  }, []);

  const value = useMemo(
    () => ({
      usuario,
      token,
      cargando,
      estaAutenticado: Boolean(token && usuario),
      login,
      registro,
      logout,
      refrescarPerfil,
    }),
    [usuario, token, cargando, login, registro, logout, refrescarPerfil]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth debe utilizarse dentro de un AuthProvider.');
  }
  return ctx;
}
