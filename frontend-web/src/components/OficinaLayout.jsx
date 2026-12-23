import { NavLink } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const ITEMS_OFICINA = [
  { to: '/oficina', label: 'Resumen', icon: 'bi-speedometer2', end: true },
  { to: '/oficina/usuarios', label: 'Usuarios', icon: 'bi-people-fill' },
  { to: '/oficina/cocheras', label: 'Cocheras', icon: 'bi-building-fill-gear' },
  { to: '/oficina/lugares', label: 'Lugares / Boxes', icon: 'bi-grid-3x3-gap-fill' },
  { to: '/oficina/tipos-estadia', label: 'Tipos de Estadía', icon: 'bi-clock-history' },
  { to: '/oficina/tipos-vehiculo', label: 'Tipos de Vehículo', icon: 'bi-car-front-fill' },
  { to: '/oficina/tipos-plan', label: 'Planes', icon: 'bi-award-fill' },
  { to: '/oficina/beneficios', label: 'Beneficios', icon: 'bi-stars' },
  { to: '/oficina/precios-historicos', label: 'Precios Históricos', icon: 'bi-currency-dollar' },
  { to: '/oficina/suscripciones', label: 'Suscripciones', icon: 'bi-card-checklist' },
  { to: '/oficina/pagos-suscripciones', label: 'Caja / Pagos', icon: 'bi-receipt-cutoff' },
];

export default function OficinaLayout({ titulo, subtitulo, acciones, children }) {
  const { usuario } = useAuth();

  return (
    <div className="container-fluid py-4 px-3 px-lg-4">
      <div className="row g-4">
        {/* Sidebar de navegación Back-Office */}
        <aside className="col-lg-3 col-xl-2">
          <div className="card border-0 shadow-sm">
            <div className="card-header bg-white border-bottom py-3">
              <div className="small text-uppercase fw-bold text-primary">Back-Office</div>
              <div className="small text-muted">
                {usuario?.nombre} · <span className="fw-semibold">{usuario?.rol}</span>
              </div>
            </div>
            <div className="list-group list-group-flush">
              {ITEMS_OFICINA.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) =>
                    `list-group-item list-group-item-action d-flex align-items-center gap-2 py-2 small fw-semibold ${
                      isActive ? 'active' : ''
                    }`
                  }
                >
                  <i className={`bi ${item.icon}`} />
                  <span>{item.label}</span>
                </NavLink>
              ))}
            </div>
          </div>
        </aside>

        {/* Contenido principal */}
        <section className="col-lg-9 col-xl-10">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
            <div>
              <h1 className="h3 fw-bold mb-1">{titulo}</h1>
              {subtitulo && <p className="text-muted small mb-0">{subtitulo}</p>}
            </div>
            {acciones && <div className="d-flex flex-wrap gap-2">{acciones}</div>}
          </div>
          {children}
        </section>
      </div>
    </div>
  );
}
