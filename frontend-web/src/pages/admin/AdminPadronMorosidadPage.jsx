import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { obtenerPadronMorosidadApi } from '../../api/adminApi';

function formatearFecha(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleDateString('es-AR');
}

function formatearMoneda(val) {
  if (val == null) return '-';
  const num = Number(val);
  if (Number.isNaN(num)) return `$${val}`;
  return `$${num.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function esFilaMorosa(f) {
  return (
    f.estadoSuscripcion === 'VENCIDA' ||
    f.estadoUltimoPago === 'VENCIDO' ||
    f.estadoUltimoPago === 'RECHAZADO' ||
    f.estadoUltimoPago === 'PENDIENTE'
  );
}

function esFilaAlDia(f) {
  return (
    f.estadoSuscripcion === 'ACTIVA' &&
    (f.estadoUltimoPago === 'APROBADO' || f.estadoUltimoPago === 'PAGADO')
  );
}

export default function AdminPadronMorosidadPage() {
  const [padron, setPadron] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  const [filtroSuscripcion, setFiltroSuscripcion] = useState('');
  const [filtroPago, setFiltroPago] = useState('');
  const [busqueda, setBusqueda] = useState('');

  const cargarPadron = useCallback(async (fSusc, fPago) => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerPadronMorosidadApi({
        filtroSuscripcion: fSusc || undefined,
        filtroPago: fPago || undefined,
      });
      setPadron(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudo consultar el padrón de morosidad.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarPadron(filtroSuscripcion, filtroPago);
  }, [cargarPadron, filtroSuscripcion, filtroPago]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return padron;
    return padron.filter(
      (p) =>
        (p.nombreCompleto || '').toLowerCase().includes(q) ||
        (p.mailUsuario || '').toLowerCase().includes(q) ||
        String(p.numeroUsuario).includes(q)
    );
  }, [padron, busqueda]);

  const resumen = useMemo(() => {
    const total = filtrados.length;
    const alDia = filtrados.filter(esFilaAlDia).length;
    const morosos = filtrados.filter(esFilaMorosa).length;
    return { total, alDia, morosos };
  }, [filtrados]);

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <span className="badge text-bg-danger mb-1">Auditoría de Cartera · ADMIN</span>
          <h1 className="h3 fw-bold mb-1">Padrón de Morosidad</h1>
          <p className="text-muted small mb-0">
            Cruce en tiempo real de cada suscripción con su último comprobante emitido.
          </p>
        </div>

        <div className="d-flex flex-wrap gap-2 no-print">
          <Link to="/admin/reportes" className="btn btn-outline-dark btn-sm fw-semibold">
            <i className="bi bi-bar-chart-line-fill me-1" />
            Centro de Reportes
          </Link>
          <Link to="/oficina/suscripciones" className="btn btn-primary btn-sm fw-semibold">
            <i className="bi bi-card-checklist me-1" />
            Ir a Suscripciones
          </Link>
          <button
            type="button"
            className="btn btn-outline-secondary btn-sm fw-semibold"
            onClick={() => window.print()}
          >
            <i className="bi bi-printer-fill me-1" />
            Imprimir / PDF
          </button>
        </div>
      </div>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}

      {/* 3 tarjetas de resumen en vivo */}
      <div className="row g-3 mb-4">
        <div className="col-md-4">
          <div className="card border-0 shadow-sm border-start border-4 border-primary">
            <div className="card-body">
              <div className="small text-muted fw-semibold">Total en Padrón</div>
              <div className="h3 fw-bold text-primary mb-0">{resumen.total}</div>
            </div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card border-0 shadow-sm border-start border-4 border-success">
            <div className="card-body">
              <div className="small text-muted fw-semibold">Suscriptores Al Día</div>
              <div className="h3 fw-bold text-success mb-0">{resumen.alDia}</div>
            </div>
          </div>
        </div>
        <div className="col-md-4">
          <div className="card border-0 shadow-sm border-start border-4 border-danger">
            <div className="card-body">
              <div className="small text-muted fw-semibold">Morosos / Con Comprobante Impago</div>
              <div className="h3 fw-bold text-danger mb-0">{resumen.morosos}</div>
            </div>
          </div>
        </div>
      </div>

      {/* Filtros combinables */}
      <div className="card border-0 shadow-sm mb-3 no-print">
        <div className="card-body py-3">
          <div className="row g-2 align-items-end">
            <div className="col-md-4">
              <label className="form-label small fw-bold mb-1">Estado de Suscripción</label>
              <select
                className="form-select form-select-sm"
                value={filtroSuscripcion}
                onChange={(e) => setFiltroSuscripcion(e.target.value)}
              >
                <option value="">Todos los estados</option>
                <option value="ACTIVA">ACTIVA</option>
                <option value="VENCIDA">VENCIDA</option>
                <option value="PAUSADA">PAUSADA</option>
                <option value="CANCELADA">CANCELADA</option>
              </select>
            </div>
            <div className="col-md-4">
              <label className="form-label small fw-bold mb-1">Estado de Último Pago</label>
              <select
                className="form-select form-select-sm"
                value={filtroPago}
                onChange={(e) => setFiltroPago(e.target.value)}
              >
                <option value="">Todos los pagos</option>
                <option value="APROBADO">APROBADO</option>
                <option value="PENDIENTE">PENDIENTE</option>
                <option value="VENCIDO">VENCIDO</option>
                <option value="RECHAZADO">RECHAZADO</option>
                <option value="SIN_PAGO">SIN_PAGO</option>
              </select>
            </div>
            <div className="col-md-4">
              <label className="form-label small fw-bold mb-1">Buscar cliente</label>
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Nombre, correo o # usuario..."
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
          </div>
        </div>
      </div>

      {/* Tabla imprimible */}
      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Usuario</th>
                <th>Plan</th>
                <th>Vencimiento</th>
                <th>Suscripción</th>
                <th>Último Comprobante</th>
                <th>Emisión</th>
                <th className="text-end pe-3">Importe</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="7" className="text-center py-4 text-muted">
                    Consultando padrón de morosidad...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="7" className="text-center py-4 text-muted">
                    No se encontraron registros para los filtros seleccionados.
                  </td>
                </tr>
              ) : (
                filtrados.map((p) => (
                  <tr
                    key={`${p.numeroUsuario}-${p.codigoPlan}-${p.fechaHasta}`}
                    className={esFilaMorosa(p) ? 'table-danger' : ''}
                  >
                    <td className="ps-3">
                      <div className="fw-semibold">
                        #{p.numeroUsuario} · {p.nombreCompleto}
                      </div>
                      <div className="text-muted">{p.mailUsuario}</div>
                    </td>
                    <td>Plan #{p.codigoPlan}</td>
                    <td>{formatearFecha(p.fechaHasta)}</td>
                    <td>
                      <span
                        className={`badge ${
                          p.estadoSuscripcion === 'ACTIVA'
                            ? 'text-bg-success'
                            : p.estadoSuscripcion === 'VENCIDA'
                              ? 'text-bg-danger'
                              : 'text-bg-secondary'
                        }`}
                      >
                        {p.estadoSuscripcion}
                      </span>
                    </td>
                    <td>
                      {p.estadoUltimoPago ? (
                        <span
                          className={`badge ${
                            p.estadoUltimoPago === 'APROBADO' || p.estadoUltimoPago === 'PAGADO'
                              ? 'text-bg-success'
                              : p.estadoUltimoPago === 'PENDIENTE'
                                ? 'text-bg-warning text-dark'
                                : 'text-bg-danger'
                          }`}
                        >
                          {p.estadoUltimoPago}
                        </span>
                      ) : (
                        <span className="badge text-bg-light border text-muted">SIN PAGO</span>
                      )}
                    </td>
                    <td>{formatearFecha(p.fechaEmisionUltimoPago)}</td>
                    <td className="text-end pe-3 fw-bold">{formatearMoneda(p.montoUltimoPago)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
