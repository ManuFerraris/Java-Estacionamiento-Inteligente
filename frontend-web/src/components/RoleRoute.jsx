import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function obtenerRutaInicioPorRol(rol) {
  switch (rol) {
    case 'CLIENTE':
      return '/inicio';
    case 'TRABAJADOR':
      return '/oficina';
    case 'ENCARGADO':
      return '/encargado';
    case 'ADMIN':
      return '/oficina';
    default:
      return '/cocheras';
  }
}

export default function RoleRoute({ allowedRoles, children }) {
  const { estaAutenticado, cargando, usuario } = useAuth();
  const location = useLocation();

  if (cargando) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-primary" role="status" aria-label="Cargando sesión" />
        <p className="text-muted small mt-3 mb-0">Verificando permisos de acceso...</p>
      </div>
    );
  }

  if (!estaAutenticado) {
    return <Navigate to="/login" replace state={{ from: location }} />;
  }

  if (Array.isArray(allowedRoles) && allowedRoles.length > 0 && !allowedRoles.includes(usuario?.rol)) {
    return <Navigate to={obtenerRutaInicioPorRol(usuario?.rol)} replace />;
  }

  return children;
}
