import { useAuth } from '../context/AuthContext';

export default function EncargadoPlaceholderPage() {
  const { usuario } = useAuth();

  return (
    <div className="container py-4">
      <div className="mb-4">
        <span className="badge text-bg-warning text-dark mb-2">
          Operación en Cabina · {usuario?.rol}
        </span>
        <h1 className="h3 fw-bold mb-1">Panel del Encargado de Cochera</h1>
        <p className="text-muted small mb-0">
          Operador: {usuario?.nombre} {usuario?.apellido}. La API REST v1 de estado de boxes, ingresos/salidas, cobros y tótem de barrera ya está operativa.
        </p>
      </div>

      <div className="row g-3">
        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-grid-1x2-fill text-primary me-2" />
                Estado de Boxes en Tiempo Real
              </h2>
              <p className="text-muted small mb-2">
                Visualización de boxes libres, reservados, ocupados y mensualistas por cochera autorizada.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                GET /api/v1/encargado/panel
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-qr-code-scan text-success me-2" />
                Reservas del Día y Cobros
              </h2>
              <p className="text-muted small mb-2">
                Ingreso, salida parcial/definitiva, cobro manual en cabina y QR de Mercado Pago para excedentes.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                POST /api/v1/encargado/reservas/*
              </div>
            </div>
          </div>
        </div>

        <div className="col-md-4">
          <div className="card border-0 shadow-sm h-100">
            <div className="card-body">
              <h2 className="h6 fw-bold">
                <i className="bi bi-shield-check text-warning me-2" />
                Tótem / Control de Barrera
              </h2>
              <p className="text-muted small mb-2">
                Operación desatendida con Pase QR firmado HMAC-SHA256 y verificación de pago en línea.
              </p>
              <div className="small font-monospace bg-light rounded px-2 py-1">
                POST /api/v1/encargado/barrera
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
