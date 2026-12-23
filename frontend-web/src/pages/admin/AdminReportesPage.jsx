import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  obtenerCentroReportesApi,
  obtenerReporteFinancieroApi,
} from '../../api/adminApi';

function formatearMoneda(val) {
  const num = Number(val);
  if (Number.isNaN(num)) return `$${val}`;
  return `$${num.toLocaleString('es-AR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

function formatearFechaHora(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString('es-AR');
}

export default function AdminReportesPage() {
  const [reportes, setReportes] = useState(null);
  const [financiero, setFinanciero] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');

  // Filtros
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');
  const [origenIngreso, setOrigenIngreso] = useState('TODOS');
  const [estado, setEstado] = useState('');

  const cargarReportes = useCallback(async (filtros = {}) => {
    setCargando(true);
    setError('');
    try {
      const [repData, finData] = await Promise.all([
        obtenerCentroReportesApi({
          desde: filtros.desde || undefined,
          hasta: filtros.hasta || undefined,
          estado: filtros.estado || undefined,
          origenIngreso: filtros.origenIngreso || 'TODOS',
        }),
        obtenerReporteFinancieroApi({
          fechaDesde: filtros.desde || undefined,
          fechaHasta: filtros.hasta || undefined,
          origenIngreso: filtros.origenIngreso || 'TODOS',
        }),
      ]);
      setReportes(repData);
      setFinanciero(finData);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los reportes administrativos.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarReportes({});
  }, [cargarReportes]);

  const handleAplicarFiltros = (e) => {
    e.preventDefault();
    cargarReportes({ desde, hasta, origenIngreso, estado });
  };

  const handleLimpiar = () => {
    setDesde('');
    setHasta('');
    setOrigenIngreso('TODOS');
    setEstado('');
    cargarReportes({});
  };

  const demandaPorVehiculo = reportes?.demandaPorVehiculo || [];
  const demandaPorEstado = reportes?.demandaPorEstado || [];
  const maxVehiculo = useMemo(
    () => Math.max(1, ...demandaPorVehiculo.map((x) => Number(x.cantidadReservas) || 0)),
    [demandaPorVehiculo]
  );
  const maxEstado = useMemo(
    () => Math.max(1, ...demandaPorEstado.map((x) => Number(x.cantidadReservas) || 0)),
    [demandaPorEstado]
  );

  const resumen = reportes?.demandaResumen;
  const filasFinanciero = financiero?.filas || [];

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <span className="badge text-bg-dark mb-1">Exclusivo Administración</span>
          <h1 className="h3 fw-bold mb-1">Centro de Reportes Gerenciales</h1>
          <p className="text-muted small mb-0">
            Indicadores de demanda, ratio de concreción y consolidado financiero en tiempo real.
          </p>
        </div>
        <div className="d-flex gap-2 no-print">
          <Link to="/admin/padron-morosidad" className="btn btn-outline-danger btn-sm fw-semibold">
            <i className="bi bi-exclamation-triangle-fill me-1" />
            Padrón de Morosidad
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

      {/* Filtros */}
      <form className="card border-0 shadow-sm mb-4 no-print" onSubmit={handleAplicarFiltros}>
        <div className="card-body py-3">
          <div className="row g-2 align-items-end">
            <div className="col-6 col-md-2">
              <label className="form-label small fw-bold mb-1">Desde</label>
              <input
                type="date"
                className="form-control form-control-sm"
                value={desde}
                onChange={(e) => setDesde(e.target.value)}
              />
            </div>
            <div className="col-6 col-md-2">
              <label className="form-label small fw-bold mb-1">Hasta</label>
              <input
                type="date"
                className="form-control form-control-sm"
                value={hasta}
                onChange={(e) => setHasta(e.target.value)}
              />
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label small fw-bold mb-1">Origen financiero</label>
              <select
                className="form-select form-select-sm"
                value={origenIngreso}
                onChange={(e) => setOrigenIngreso(e.target.value)}
              >
                <option value="TODOS">Todos los orígenes</option>
                <option value="RESERVA">Solo Reservas</option>
                <option value="SUSCRIPCION">Solo Suscripciones</option>
              </select>
            </div>
            <div className="col-6 col-md-2">
              <label className="form-label small fw-bold mb-1">Estado reserva</label>
              <select
                className="form-select form-select-sm"
                value={estado}
                onChange={(e) => setEstado(e.target.value)}
              >
                <option value="">Todos</option>
                <option value="PENDIENTE">PENDIENTE</option>
                <option value="EN_CURSO">EN_CURSO</option>
                <option value="FINALIZADA">FINALIZADA</option>
                <option value="CANCELADA">CANCELADA</option>
                <option value="NO_PRESENTADO">NO_PRESENTADO</option>
              </select>
            </div>
            <div className="col-md-3 d-flex gap-2">
              <button type="submit" className="btn btn-primary btn-sm flex-fill fw-semibold">
                <i className="bi bi-funnel-fill me-1" />
                Aplicar
              </button>
              <button
                type="button"
                className="btn btn-outline-secondary btn-sm"
                onClick={handleLimpiar}
              >
                Limpiar
              </button>
            </div>
          </div>
        </div>
      </form>

      {cargando ? (
        <div className="text-center py-5">
          <div className="spinner-border text-primary" role="status" />
          <p className="text-muted small mt-2">Calculando indicadores...</p>
        </div>
      ) : (
        <>
          {/* KPIs principales */}
          <div className="row g-3 mb-4">
            <div className="col-6 col-lg-3">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="small text-muted fw-semibold">Total Recaudado (Aprobado)</div>
                  <div className="h4 fw-bold text-success mb-0">
                    {formatearMoneda(financiero?.totalRecaudado ?? reportes?.totalRecaudado ?? 0)}
                  </div>
                  <div className="small text-muted mt-1">
                    {filasFinanciero.length} movimiento(s)
                  </div>
                </div>
              </div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="small text-muted fw-semibold">Total Reservas</div>
                  <div className="h4 fw-bold text-primary mb-0">
                    {resumen?.totalReservas ?? 0}
                  </div>
                  <div className="small text-muted mt-1">
                    Finalizadas: {resumen?.reservasFinalizadas ?? 0} · Canceladas:{' '}
                    {resumen?.reservasCanceladas ?? 0}
                  </div>
                </div>
              </div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="small text-muted fw-semibold">Ratio de Concreción</div>
                  <div className="h4 fw-bold text-info mb-0">
                    {Number(resumen?.ratioConcrecion ?? 0).toFixed(1)}%
                  </div>
                  <div className="small text-muted mt-1">
                    No presentados: {resumen?.reservasNoPresentadas ?? 0}
                  </div>
                </div>
              </div>
            </div>
            <div className="col-6 col-lg-3">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-body">
                  <div className="small text-muted fw-semibold">Suscripciones / Mora</div>
                  <div className="h4 fw-bold text-dark mb-0">
                    {reportes?.suscriptoresActivos ?? 0}{' '}
                    <span className="fs-6 text-muted">activas</span>
                  </div>
                  <div className="small text-danger fw-semibold mt-1">
                    {reportes?.comprobantesConDeuda ?? 0} con comprobante pendiente/vencido
                  </div>
                </div>
              </div>
            </div>
          </div>

          {/* Gráficos de barras horizontales */}
          <div className="row g-4 mb-4">
            <div className="col-lg-6">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small py-3">
                  <i className="bi bi-car-front-fill text-primary me-2" />
                  Demanda por Tipo de Vehículo
                </div>
                <div className="card-body">
                  {demandaPorVehiculo.length === 0 ? (
                    <p className="text-muted small mb-0">Sin datos en el rango seleccionado.</p>
                  ) : (
                    <div className="d-flex flex-column gap-3">
                      {demandaPorVehiculo.map((item) => {
                        const cant = Number(item.cantidadReservas) || 0;
                        const pct = Math.round((cant / maxVehiculo) * 100);
                        return (
                          <div key={item.tipoVehiculo}>
                            <div className="d-flex justify-content-between small fw-semibold mb-1">
                              <span>{item.tipoVehiculo}</span>
                              <span>{cant} reservas</span>
                            </div>
                            <div className="progress" style={{ height: 10 }}>
                              <div
                                className="progress-bar bg-primary"
                                role="progressbar"
                                style={{ width: `${pct}%` }}
                              />
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              </div>
            </div>

            <div className="col-lg-6">
              <div className="card border-0 shadow-sm h-100">
                <div className="card-header bg-white fw-bold small py-3">
                  <i className="bi bi-pie-chart-fill text-success me-2" />
                  Distribución por Estado de Reserva
                </div>
                <div className="card-body">
                  {demandaPorEstado.length === 0 ? (
                    <p className="text-muted small mb-0">Sin datos en el rango seleccionado.</p>
                  ) : (
                    <div className="d-flex flex-column gap-3">
                      {demandaPorEstado.map((item) => {
                        const cant = Number(item.cantidadReservas) || 0;
                        const pct = Math.round((cant / maxEstado) * 100);
                        const color =
                          item.estado === 'FINALIZADA'
                            ? 'bg-success'
                            : item.estado === 'CANCELADA' || item.estado === 'NO_PRESENTADO'
                              ? 'bg-danger'
                              : item.estado === 'EN_CURSO'
                                ? 'bg-primary'
                                : 'bg-warning';
                        return (
                          <div key={item.estado}>
                            <div className="d-flex justify-content-between small fw-semibold mb-1">
                              <span>{item.estado}</span>
                              <span>{cant}</span>
                            </div>
                            <div className="progress" style={{ height: 10 }}>
                              <div
                                className={`progress-bar ${color}`}
                                role="progressbar"
                                style={{ width: `${pct}%` }}
                              />
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>

          {/* Tabla financiera */}
          <div className="card border-0 shadow-sm">
            <div className="card-header bg-white d-flex justify-content-between align-items-center py-3">
              <h2 className="h6 fw-bold mb-0">
                <i className="bi bi-cash-coin text-success me-2" />
                Detalle de Movimientos Financieros ({filasFinanciero.length})
              </h2>
              <span className="fw-bold text-success small">
                Total Aprobado: {formatearMoneda(financiero?.totalRecaudado ?? 0)}
              </span>
            </div>
            <div className="table-responsive">
              <table className="table table-hover align-middle mb-0 small">
                <thead className="table-light">
                  <tr>
                    <th className="ps-3">Fecha</th>
                    <th>Origen</th>
                    <th>Concepto</th>
                    <th>Estado Pago</th>
                    <th className="text-end pe-3">Monto</th>
                  </tr>
                </thead>
                <tbody>
                  {filasFinanciero.length === 0 ? (
                    <tr>
                      <td colSpan="5" className="text-center py-4 text-muted">
                        No hay movimientos financieros para los filtros seleccionados.
                      </td>
                    </tr>
                  ) : (
                    filasFinanciero.map((f, idx) => (
                      <tr key={`${f.fechaOperacion}-${f.concepto}-${idx}`}>
                        <td className="ps-3">{formatearFechaHora(f.fechaOperacion)}</td>
                        <td>
                          <span className="badge text-bg-light border text-dark">
                            {f.origenIngreso}
                          </span>
                        </td>
                        <td>{f.concepto}</td>
                        <td>
                          <span
                            className={`badge ${
                              f.estadoPago === 'APROBADO'
                                ? 'text-bg-success'
                                : f.estadoPago === 'PENDIENTE'
                                  ? 'text-bg-warning text-dark'
                                  : 'text-bg-danger'
                            }`}
                          >
                            {f.estadoPago}
                          </span>
                        </td>
                        <td className="text-end pe-3 fw-bold">{formatearMoneda(f.monto)}</td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
