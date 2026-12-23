import { useAuth } from '../context/AuthContext';

export default function AdminPlaceholderPage() {
  const { usuario } = useAuth();

  return (
    <div className="container py-4">
      <div className="mb-4">
        <span className="badge text-bg-dark mb-2">Exclusivo Administración</span>
        <h1 className="h3 fw-bold mb-1">Centro de Reportes y Auditoría</h1>
        <p className="text-muted small mb-0">
          Administrador: {usuario?.nombre} {usuario?.apellido}. Los endpoints de reportes gerenciales y padrón de morosidad ya están disponibles bajo <code>/api/v1/admin/*</code>.
        </p>
      </div>

      <div className="row g-3">
        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-bar-chart-line-fill text-primary me-2" />
                Centro de Reportes y Demanda
              </h2>
              <p className="text-muted small mb-2">
                Métricas de demanda por tipo de vehículo y estado de reservas.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                GET /api/v1/admin/reportes
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-cash-coin text-success me-2" />
                Reporte Financiero
              </h2>
              <p className="text-muted small mb-2">
                Recaudación unificada con precisión decimal por origen y fechas.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                GET /api/v1/admin/reportes/financiero
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-exclamation-triangle-fill text-danger me-2" />
                Padrón de Morosidad
              </h2>
              <p className="text-muted small mb-2">
                Cruce en tiempo real de suscripciones con último comprobante y filtros de estado.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                GET /api/v1/admin/padron-morosidad
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
