import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function RegistroPage() {
  const { estaAutenticado, registro } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    nombre: '',
    apellido: '',
    nombreUsuario: '',
    mail: '',
    direccion: '',
    numeroTelefono: '',
    contrasenia: '',
    confirmarContrasenia: '',
  });
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');

  if (estaAutenticado) {
    return <Navigate to="/panel" replace />;
  }

  const handleChange = (e) => {
    const { name, value } = e.target;
    setForm((prev) => ({ ...prev, [name]: value }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (form.contrasenia.length < 8) {
      setError('La contraseña debe tener al menos 8 caracteres.');
      return;
    }
    if (form.contrasenia !== form.confirmarContrasenia) {
      setError('Las contraseñas ingresadas no coinciden.');
      return;
    }

    setEnviando(true);
    try {
      await registro({
        nombre: form.nombre.trim(),
        apellido: form.apellido.trim(),
        nombreUsuario: form.nombreUsuario.trim(),
        mail: form.mail.trim(),
        direccion: form.direccion.trim(),
        numeroTelefono: form.numeroTelefono.trim(),
        contrasenia: form.contrasenia,
      });
      navigate('/panel', { replace: true });
    } catch (err) {
      setError(err.message || 'No se pudo completar el registro.');
    } finally {
      setEnviando(false);
    }
  };

  return (
    <div className="container py-5">
      <div className="card auth-card auth-card-wide mx-auto">
        <div className="card-body p-4 p-md-5">
          <div className="text-center mb-4">
            <div
              className="feature-icon-circle bg-success bg-opacity-10 text-success mb-3"
              aria-hidden="true"
            >
              <i className="bi bi-person-plus-fill" />
            </div>
            <h2 className="fw-bold h4 mb-1">Crear Cuenta Ciudadana</h2>
            <p className="text-muted small mb-0">
              Registrate para gestionar tus vehículos y reservar en las cocheras municipales.
            </p>
          </div>

          {error && (
            <div className="alert alert-danger small rounded-3 py-2" role="alert">
              <i className="bi bi-exclamation-circle-fill me-2" />
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div className="row g-3">
              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Nombre</label>
                <input
                  type="text"
                  name="nombre"
                  className="form-control"
                  value={form.nombre}
                  onChange={handleChange}
                  required
                />
              </div>
              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Apellido</label>
                <input
                  type="text"
                  name="apellido"
                  className="form-control"
                  value={form.apellido}
                  onChange={handleChange}
                  required
                />
              </div>

              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Nombre de usuario</label>
                <input
                  type="text"
                  name="nombreUsuario"
                  className="form-control"
                  autoComplete="username"
                  value={form.nombreUsuario}
                  onChange={handleChange}
                  required
                />
              </div>
              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Correo electrónico</label>
                <input
                  type="email"
                  name="mail"
                  className="form-control"
                  autoComplete="email"
                  value={form.mail}
                  onChange={handleChange}
                  required
                />
              </div>

              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Dirección</label>
                <input
                  type="text"
                  name="direccion"
                  className="form-control"
                  value={form.direccion}
                  onChange={handleChange}
                  required
                />
              </div>
              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Teléfono</label>
                <input
                  type="tel"
                  name="numeroTelefono"
                  className="form-control"
                  value={form.numeroTelefono}
                  onChange={handleChange}
                  required
                />
              </div>

              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">Contraseña</label>
                <input
                  type="password"
                  name="contrasenia"
                  className="form-control"
                  autoComplete="new-password"
                  minLength={8}
                  value={form.contrasenia}
                  onChange={handleChange}
                  required
                />
                <div className="form-text">Mínimo 8 caracteres.</div>
              </div>
              <div className="col-md-6">
                <label className="form-label small fw-bold text-secondary">
                  Confirmar contraseña
                </label>
                <input
                  type="password"
                  name="confirmarContrasenia"
                  className="form-control"
                  autoComplete="new-password"
                  minLength={8}
                  value={form.confirmarContrasenia}
                  onChange={handleChange}
                  required
                />
              </div>
            </div>

            <button
              type="submit"
              className="btn btn-success w-100 py-2 fw-bold mt-4"
              disabled={enviando}
            >
              {enviando ? (
                <>
                  <span className="spinner-border spinner-border-sm me-2" role="status" />
                  Creando cuenta...
                </>
              ) : (
                <>
                  <i className="bi bi-check2-circle me-2" />
                  Registrarme
                </>
              )}
            </button>
          </form>

          <hr className="my-4" />

          <p className="text-center text-muted small mb-0">
            ¿Ya tenés una cuenta?{' '}
            <Link to="/login" className="fw-semibold text-decoration-none">
              Iniciá sesión
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
