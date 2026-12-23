import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const MODULOS_OFICINA = [
  {
    titulo: 'Usuarios y Encargados',
    icono: 'bi-people-fill',
    color: 'primary',
    desc: 'Alta, edición, baja lógica y asignación de encargados a cocheras.',
    endpoint: '/api/v1/oficina/usuarios',
  },
  {
    titulo: 'Cocheras y Geolocalización',
    icono: 'bi-building-fill-gear',
    color: 'success',
    desc: 'ABM de cocheras con coordenadas GPS (latitud y longitud).',
    endpoint: '/api/v1/oficina/cocheras',
  },
  {
    titulo: 'Lugares / Boxes',
    icono: 'bi-grid-3x3-gap-fill',
    color: 'info',
    desc: 'Gestión física por cochera, piso, activación y baja lógica.',
    endpoint: '/api/v1/oficina/lugares',
  },
  {
    titulo: 'Catálogos',
    icono: 'bi-tags-fill',
    color: 'secondary',
    desc: 'Tipos de estadía, tipos de vehículo, planes y beneficios.',
    endpoint: '/api/v1/oficina/tipos-plan',
  },
  {
    titulo: 'Precios Históricos',
    icono: 'bi-currency-dollar',
    color: 'warning',
    desc: 'Tarifario histórico por plan de suscripción y tipo de vehículo.',
    endpoint: '/api/v1/oficina/precios-historicos',
  },
  {
    titulo: 'Suscripciones y Caja',
    icono: 'bi-receipt-cutoff',
    color: 'danger',
    desc: 'Gestión manual de suscripciones y cobro presencial de comprobantes.',
    endpoint: '/api/v1/oficina/pagos-suscripciones',
  },
];

export default function OficinaPlaceholderPage() {
  const { usuario } = useAuth();

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <span className="badge text-bg-primary mb-2">
            Back-Office Municipal · {usuario?.rol}
          </span>
          <h1 className="h3 fw-bold mb-1">Panel de Oficina</h1>
          <p className="text-muted small mb-0">
            Bienvenido, {usuario?.nombre} {usuario?.apellido}. Los endpoints REST v1 ya están activos y listos para las vistas operativas de la Tanda 2.
          </p>
        </div>
        {usuario?.rol === 'ADMIN' && (
          <div className="d-flex gap-2">
            <Link to="/encargado" className="btn btn-outline-primary btn-sm fw-semibold">
              <i className="bi bi-door-open-fill me-1" />
              Ir a Encargado
            </Link>
            <Link to="/admin" className="btn btn-dark btn-sm fw-semibold">
              <i className="bi bi-graph-up-arrow me-1" />
              Reportes Admin
            </Link>
          </div>
        )}
      </div>

      <div className="row g-3">
        {MODULOS_OFICINA.map((mod) => (
          <div key={mod.titulo} className="col-md-6 col-lg-4">
            <div className="card border-0 shadow-sm h-100">
              <div className="card-body">
                <div className="d-flex align-items-center gap-2 mb-2">
                  <span className={`badge text-bg-${mod.color} p-2`}>
                    <i className={`bi ${mod.icono}`} />
                  </span>
                  <h2 className="h6 fw-bold mb-0">{mod.titulo}</h2>
                </div>
                <p className="text-muted small mb-3">{mod.desc}</p>
                <div className="small text-secondary font-monospace bg-light rounded px-2 py-1">
                  {mod.endpoint}
                </div>
              </div>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}
