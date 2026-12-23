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
  const [token, setToken] = useState(null);
  const [usuario, setUsuario] = useState(null);
  const [cargando, setCargando] = useState(true);

  const logout = useCallback(async () => {
    await clearStoredToken();
    setToken(null);
    setUsuario(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      setToken(null);
      setUsuario(null);
    });
    return () => setUnauthorizedHandler(null);
  }, []);

  const hidratarSesion = useCallback(async () => {
    setCargando(true);
    try {
      const tokenGuardado = await getStoredToken();
      if (!tokenGuardado) {
        setToken(null);
        setUsuario(null);
        return;
      }
      const perfil = await obtenerPerfilMeApi();
      setToken(tokenGuardado);
      setUsuario(perfil);
    } catch {
      await clearStoredToken();
      setToken(null);
      setUsuario(null);
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    hidratarSesion();
  }, [hidratarSesion]);

  const login = useCallback(async (credenciales) => {
    const data = await loginApi(credenciales);
    await setStoredToken(data.token);
    setToken(data.token);
    setUsuario(data.usuario);
    return data;
  }, []);

  const registro = useCallback(async (datos) => {
    const data = await registroApi(datos);
    await setStoredToken(data.token);
    setToken(data.token);
    setUsuario(data.usuario);
    return data;
  }, []);

  const actualizarUsuario = useCallback(async (usuarioActualizado) => {
    if (usuarioActualizado) {
      setUsuario(usuarioActualizado);
      return usuarioActualizado;
    }
    const perfil = await obtenerPerfilMeApi();
    setUsuario(perfil);
    return perfil;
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
      hidratarSesion,
      actualizarUsuario,
    }),
    [usuario, token, cargando, login, registro, logout, hidratarSesion, actualizarUsuario]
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
