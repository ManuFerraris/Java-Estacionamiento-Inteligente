import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { obtenerCocherasApi } from '../api/cocherasApi';
import { useAuth } from '../context/AuthContext';

export default function CocherasPage() {
  const { estaAutenticado } = useAuth();
  const [cocheras, setCocheras] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [busqueda, setBusqueda] = useState('');

  const cargarCocheras = async () => {
    setCargando(true);
    setError('');
    try {
      const data = await obtenerCocherasApi();
      setCocheras(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las cocheras activas.');
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    cargarCocheras();
  }, []);

  const cocherasFiltradas = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return cocheras;
    return cocheras.filter(
      (c) =>
        (c.nombre && c.nombre.toLowerCase().includes(q)) ||
        (c.direccion && c.direccion.toLowerCase().includes(q)) ||
        (c.descripcion && c.descripcion.toLowerCase().includes(q))
    );
  }, [cocheras, busqueda]);

  return (
    <div className="container py-4">
      <section className="hero-municipal p-4 p-md-5 mb-4 shadow-sm">
        <div className="row align-items-center g-4">
          <div className="col-lg-8">
            <span className="badge bg-warning text-dark fw-semibold mb-2">
              <i className="bi bi-geo-alt-fill me-1" />
              Red Municipal de Estacionamiento Inteligente
            </span>
            <h1 className="fw-bold display-6 mb-2">
              Consultá nuestras cocheras habilitadas
            </h1>
            <p className="text-white-50 mb-0">
              Visualizá la capacidad y modalidades habilitadas por cochera en tiempo real.
              Ingresá a tu cuenta para reservar tu lugar con Pase QR firmado digitalmente.
            </p>
          </div>
          <div className="col-lg-4 text-lg-end">
            {estaAutenticado ? (
              <Link to="/panel" className="btn btn-warning btn-lg fw-bold text-dark px-4">
                <i className="bi bi-grid-1x2-fill me-2" />
                Ir a Mi Panel
              </Link>
            ) : (
              <div className="d-flex flex-wrap gap-2 justify-content-lg-end">
                <Link to="/login" className="btn btn-warning fw-bold text-dark px-4">
                  <i className="bi bi-box-arrow-in-right me-2" />
                  Ingresar
                </Link>
                <Link to="/registro" className="btn btn-outline-light fw-semibold px-4">
                  Registrarme
                </Link>
              </div>
            )}
          </div>
        </div>
      </section>

      <div className="row align-items-center g-3 mb-4">
        <div className="col-md-6">
          <h2 className="h4 fw-bold mb-0">
            Cocheras Activas{' '}
            {!cargando && (
              <span className="badge rounded-pill bg-primary bg-opacity-10 text-primary fs-6">
                {cocherasFiltradas.length}
              </span>
            )}
          </h2>
        </div>
        <div className="col-md-6">
          <div className="input-group shadow-sm">
            <span className="input-group-text bg-white border-end-0 text-muted">
              <i className="bi bi-search" />
            </span>
            <input
              type="search"
              className="form-control border-start-0"
              placeholder="Buscar por nombre, dirección o descripción..."
              value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)}
            />
          </div>
        </div>
      </div>

      {cargando && (
        <div className="card card-modern p-5 text-center">
          <div className="spinner-border text-primary mx-auto" role="status" />
          <p className="text-muted mt-3 mb-0">Cargando catálogo de cocheras...</p>
        </div>
      )}

      {!cargando && error && (
        <div className="alert alert-danger d-flex align-items-center justify-content-between rounded-4 shadow-sm">
          <div>
            <i className="bi bi-exclamation-triangle-fill me-2" />
            {error}
          </div>
          <button
            type="button"
            className="btn btn-sm btn-outline-danger fw-semibold"
            onClick={cargarCocheras}
          >
            Reintentar
          </button>
        </div>
      )}

      {!cargando && !error && cocherasFiltradas.length === 0 && (
        <div className="card card-modern p-5 text-center text-muted">
          <i className="bi bi-inbox fs-1 mb-2 d-block" />
          <p className="mb-0">
            No encontramos cocheras que coincidan con tu búsqueda.
          </p>
        </div>
      )}

      {!cargando && !error && cocherasFiltradas.length > 0 && (
        <div className="row g-4">
          {cocherasFiltradas.map((cochera) => {
            const cupos = Array.isArray(cochera.cuposPorModalidad)
              ? cochera.cuposPorModalidad
              : [];

            return (
              <div className="col-md-6 col-lg-4" key={cochera.codigo}>
                <div className="card card-modern card-modern-hover h-100">
                  <div className="card-body p-4 d-flex flex-column">
                    <div className="d-flex justify-content-between align-items-start gap-2 mb-2">
                      <h5 className="fw-bold text-dark mb-0">{cochera.nombre}</h5>
                      <span className="badge bg-success bg-opacity-10 text-success border border-success-subtle">
                        <i className="bi bi-check-circle-fill me-1" />
                        Activa
                      </span>
                    </div>

                    <p className="text-muted small mb-2">
                      <i className="bi bi-geo-alt text-primary me-1" />
                      {cochera.direccion}
                    </p>

                    {cochera.descripcion && (
                      <p className="small text-secondary mb-3">{cochera.descripcion}</p>
                    )}

                    <div className="d-flex gap-2 flex-wrap mb-3">
                      <span className="badge bg-primary bg-opacity-10 text-primary px-2 py-1">
                        <i className="bi bi-p-circle me-1" />
                        {cochera.lugaresActivos} boxes activos
                      </span>
                      {cochera.cupoMensualistas > 0 && (
                        <span className="badge bg-dark bg-opacity-10 text-dark px-2 py-1">
                          <i className="bi bi-calendar-check me-1" />
                          {cochera.cupoMensualistas} cupo mensualistas
                        </span>
                      )}
                    </div>

                    <div className="mt-auto pt-3 border-top">
                      <div className="text-uppercase text-muted fw-bold small mb-2">
                        Cupos por modalidad
                      </div>
                      {cupos.length > 0 ? (
                        <div className="d-flex flex-column gap-2">
                          {cupos.map((item) => (
                            <div
                              key={item.numeroTipoEstadia}
                              className="cupo-pill d-flex justify-content-between align-items-center"
                            >
                              <span className="fw-medium text-dark">
                                {item.descripcionTipoEstadia}
                              </span>
                              <span
                                className={`badge ${
                                  item.cupo > 0 ? 'bg-primary' : 'bg-secondary'
                                }`}
                              >
                                {item.cupo > 0 ? `${item.cupo} cupos` : 'No habilitado'}
                              </span>
                            </div>
                          ))}
                        </div>
                      ) : (
                        <p className="small text-muted mb-0">
                          Sin modalidades eventuales configuradas.
                        </p>
                      )}
                    </div>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
