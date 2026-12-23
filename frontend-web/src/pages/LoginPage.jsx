import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { obtenerRutaInicioPorRol } from '../components/RoleRoute';
import { useAuth } from '../context/AuthContext';

export default function LoginPage() {
  const { estaAutenticado, usuario, login } = useAuth();
  const navigate = useNavigate();

  const [nombreUsuario, setNombreUsuario] = useState('');
  const [contrasenia, setContrasenia] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');

  if (estaAutenticado) {
    return <Navigate to={obtenerRutaInicioPorRol(usuario?.rol)} replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setEnviando(true);

    try {
      const data = await login({ nombreUsuario: nombreUsuario.trim(), contrasenia });
      navigate(obtenerRutaInicioPorRol(data?.usuario?.rol), { replace: true });
    } catch (err) {
      if (err.status === 429) {
        setError(
          err.message ||
            'Demasiados intentos fallidos. Esperá unos minutos antes de reintentar.'
        );
      } else {
        setError(err.message || 'Credenciales incorrectas.');
      }
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="card auth-card mx-auto">
        <div className="card-body p-4 p-md-5">
          <div className="text-center mb-4">
            <div
              className="feature-icon-circle bg-primary bg-opacity-10 text-primary mb-3"
              aria-hidden="true"
            >
              <i className="bi bi-shield-lock-fill" />
            </div>
            <h2 className="fw-bold h4 mb-1">Ingresar al Portal Ciudadano</h2>
            <p className="text-muted small mb-0">
              Accedé a tus reservas, flota de vehículos y suscripción.
            </p>
          </div>

          {error && (
            <div className="alert alert-danger small rounded-3 py-2" role="alert">
              <i className="bi bi-exclamation-circle-fill me-2" />
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div className="mb-3">
              <label htmlFor="loginUsuario" className="form-label small fw-bold text-secondary">
                Nombre de usuario
              </label>
              <input
                id="loginUsuario"
                type="text"
                className="form-control"
                autoComplete="username"
                placeholder="Tu usuario"
                value={nombreUsuario}
                onChange={(e) => setNombreUsuario(e.target.value)}
                required
                autoFocus
              />
            </div>

            <div className="mb-4">
              <label htmlFor="loginPassword" className="form-label small fw-bold text-secondary">
                Contraseña
              </label>
              <input
                id="loginPassword"
                type="password"
                className="form-control"
                autoComplete="current-password"
                placeholder="••••••••"
                value={contrasenia}
                onChange={(e) => setContrasenia(e.target.value)}
                required
              />
            </div>

            <button
              type="submit"
              className="btn btn-primary w-100 py-2 fw-bold"
              disabled={enviando}
            >
              {enviando ? (
                <>
                  <span className="spinner-border spinner-border-sm me-2" role="status" />
                  Validando...
                </>
              ) : (
                <>
                  <i className="bi bi-box-arrow-in-right me-2" />
                  Iniciar Sesión
                </>
              )}
            </button>
          </form>

          <hr className="my-4" />

          <p className="text-center text-muted small mb-0">
            ¿Todavía no tenés cuenta?{' '}
            <Link to="/registro" className="fw-semibold text-decoration-none">
              Registrate gratis
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
