import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function DashboardClientePage() {
  const { usuario } = useAuth();

  return (
    <div className="container py-4">
      <div className="card card-modern p-4 p-md-5 mb-4">
        <div className="row align-items-center g-3">
          <div className="col-md-8">
            <span className="badge bg-primary bg-opacity-10 text-primary fw-semibold mb-2">
              <i className="bi bi-person-badge me-1" />
              Rol: {usuario?.rol || 'CLIENTE'}
            </span>
            <h1 className="h3 fw-bold mb-1">
              ¡Hola, {usuario?.nombre} {usuario?.apellido}!
            </h1>
            <p className="text-muted mb-0">
              Sesión autenticada con JWT como <strong>@{usuario?.nombreUsuario}</strong> ·{' '}
              {usuario?.mail}
            </p>
          </div>
          <div className="col-md-4 text-md-end">
            <Link to="/cocheras" className="btn btn-outline-primary fw-semibold">
              <i className="bi bi-building me-2" />
              Ver Cocheras
            </Link>
          </div>
        </div>
      </div>

      <h2 className="h5 fw-bold text-secondary mb-3">Módulos del Portal Ciudadano</h2>

      <div className="row g-4">
        <div className="col-md-4">
          <div className="card card-modern h-100">
            <div className="card-body p-4 d-flex flex-column">
              <div className="feature-icon-circle bg-primary bg-opacity-10 text-primary mb-3">
                <i className="bi bi-calendar2-check-fill" />
              </div>
              <h5 className="fw-bold">Mis Reservas</h5>
              <p className="text-muted small mb-3">
                Creá nuevas reservas, accedé a tus Pases QR firmados digitalmente y gestioná
                cancelaciones o pagos en Mercado Pago.
              </p>
              <div className="mt-auto">
                <span className="badge bg-light text-secondary border">
                  <i className="bi bi-hourglass-split me-1" />
                  Próximo en Iteración 2 · <code>/api/v1/reservas</code>
                </span>
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card card-modern h-100">
            <div className="card-body p-4 d-flex flex-column">
              <div className="feature-icon-circle bg-success bg-opacity-10 text-success mb-3">
                <i className="bi bi-car-front-fill" />
              </div>
              <h5 className="fw-bold">Mis Vehículos</h5>
              <p className="text-muted small mb-3">
                Administrá las patentes registradas en tu cuenta para agilizar tus ingresos y
                reservas eventuales.
              </p>
              <div className="mt-auto">
                <span className="badge bg-light text-secondary border">
                  <i className="bi bi-hourglass-split me-1" />
                  Próximo en Iteración 2 · <code>/api/v1/vehiculos</code>
                </span>
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card card-modern h-100">
            <div className="card-body p-4 d-flex flex-column">
              <div className="feature-icon-circle bg-warning bg-opacity-25 text-warning mb-3">
                <i className="bi bi-award-fill" />
              </div>
              <h5 className="fw-bold">Mi Plan y Suscripción</h5>
              <p className="text-muted small mb-3">
                Consultá tu plan vigente, beneficios de descuento/anticipación y tu Pase QR
                Mensualista si poseés box fijo asignado.
              </p>
              <div className="mt-auto">
                <span className="badge bg-light text-secondary border">
                  <i className="bi bi-hourglass-split me-1" />
                  Próximo en Iteración 2 · <code>/api/v1/suscripciones/mi-plan</code>
                </span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div className="card card-modern mt-4">
        <div className="card-body p-4">
          <h6 className="fw-bold text-secondary mb-3">
            <i className="bi bi-person-lines-fill me-2 text-primary" />
            Datos de tu perfil (obtenidos vía <code>GET /api/v1/auth/me</code>)
          </h6>
          <div className="row g-3 small">
            <div className="col-sm-6 col-md-3">
              <div className="text-muted">ID de Usuario</div>
              <div className="fw-semibold">#{usuario?.numero}</div>
            </div>
            <div className="col-sm-6 col-md-3">
              <div className="text-muted">Correo</div>
              <div className="fw-semibold">{usuario?.mail || '-'}</div>
            </div>
            <div className="col-sm-6 col-md-3">
              <div className="text-muted">Teléfono</div>
              <div className="fw-semibold">{usuario?.numeroTelefono || '-'}</div>
            </div>
            <div className="col-sm-6 col-md-3">
              <div className="text-muted">Dirección</div>
              <div className="fw-semibold">{usuario?.direccion || '-'}</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
