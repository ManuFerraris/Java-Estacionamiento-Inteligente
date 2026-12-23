import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  obtenerCocherasOficinaApi,
  obtenerPagosSuscripcionesOficinaApi,
  obtenerSuscripcionesOficinaApi,
  obtenerUsuariosOficinaApi,
} from '../../api/oficinaApi';
import OficinaLayout from '../../components/OficinaLayout';
import { useAuth } from '../../context/AuthContext';

const ACCESOS = [
  {
    to: '/oficina/usuarios',
    titulo: 'Usuarios y Encargados',
    icono: 'bi-people-fill',
    color: 'primary',
    desc: 'Alta, edición, baja lógica y asignación de encargados a cocheras.',
  },
  {
    to: '/oficina/cocheras',
    titulo: 'Cocheras y Mapa GPS',
    icono: 'bi-building-fill-gear',
    color: 'success',
    desc: 'CRUD de cocheras con ubicación interactiva en Rosario (Leaflet).',
  },
  {
    to: '/oficina/lugares',
    titulo: 'Lugares / Boxes',
    icono: 'bi-grid-3x3-gap-fill',
    color: 'info',
    desc: 'Administración física por cochera, piso y activación/desactivación.',
  },
  {
    to: '/oficina/tipos-estadia',
    titulo: 'Tipos de Estadía',
    icono: 'bi-clock-history',
    color: 'secondary',
    desc: 'Modalidades de estadía disponibles para las cocheras.',
  },
  {
    to: '/oficina/tipos-vehiculo',
    titulo: 'Tipos de Vehículo',
    icono: 'bi-car-front-fill',
    color: 'secondary',
    desc: 'Categorías vehiculares habilitadas en el estacionamiento.',
  },
  {
    to: '/oficina/tipos-plan',
    titulo: 'Gestión de Planes',
    icono: 'bi-award-fill',
    color: 'warning',
    desc: 'Planes de suscripción, descuentos, anticipación y box mensual.',
  },
  {
    to: '/oficina/beneficios',
    titulo: 'Gestión de Beneficios',
    icono: 'bi-stars',
    color: 'warning',
    desc: 'Beneficios detallados vinculados a cada plan.',
  },
  {
    to: '/oficina/precios-historicos',
    titulo: 'Precios Históricos',
    icono: 'bi-currency-dollar',
    color: 'dark',
    desc: 'Tarifario vigente e historial por plan y por tipo de vehículo.',
  },
  {
    to: '/oficina/suscripciones',
    titulo: 'Suscripciones',
    icono: 'bi-card-checklist',
    color: 'primary',
    desc: 'Alta manual, mensualistas y control de estados/cancelaciones.',
  },
  {
    to: '/oficina/pagos-suscripciones',
    titulo: 'Caja / Pagos',
    icono: 'bi-receipt-cutoff',
    color: 'danger',
    desc: 'Comprobantes de suscripción y registro de cobro presencial.',
  },
];

export default function OficinaDashboardPage() {
  const { usuario } = useAuth();
  const [resumen, setResumen] = useState(null);

  useEffect(() => {
    let cancelado = false;
    Promise.all([
      obtenerUsuariosOficinaApi().catch(() => null),
      obtenerCocherasOficinaApi().catch(() => null),
      obtenerSuscripcionesOficinaApi().catch(() => null),
      obtenerPagosSuscripcionesOficinaApi().catch(() => null),
    ]).then(([uData, cocheras, suscripciones, pagos]) => {
      if (cancelado) return;
      const listaU = uData?.usuarios || [];
      const listaC = Array.isArray(cocheras) ? cocheras : [];
      const listaS = Array.isArray(suscripciones) ? suscripciones : [];
      const listaP = Array.isArray(pagos) ? pagos : [];
      setResumen({
        usuariosActivos: listaU.filter((u) => u.activo).length,
        cocherasActivas: listaC.filter((c) => c.activa).length,
        suscripcionesActivas: listaS.filter((s) => s.estado === 'ACTIVA').length,
        pagosPendientes: listaP.filter((p) => p.estado === 'PENDIENTE').length,
      });
    });
    return () => {
      cancelado = true;
    };
  }, []);

  return (
    <OficinaLayout
      titulo="Panel de Oficina Municipal"
      subtitulo={`Gestión integral del sistema · Operador: ${usuario?.nombre || ''} ${usuario?.apellido || ''}`}
      acciones={
        usuario?.rol === 'ADMIN' && (
          <>
            <Link to="/encargado" className="btn btn-outline-primary btn-sm fw-semibold">
              <i className="bi bi-door-open-fill me-1" />
              Panel Encargado
            </Link>
            <Link to="/admin" className="btn btn-dark btn-sm fw-semibold">
              <i className="bi bi-graph-up-arrow me-1" />
              Reportes Admin
            </Link>
          </>
        )
      }
    >
      {/* Métricas rápidas */}
      {resumen && (
        <div className="row g-3 mb-4">
          <div className="col-6 col-md-3">
            <div className="card border-0 shadow-sm">
              <div className="card-body">
                <div className="small text-muted fw-semibold">Usuarios activos</div>
                <div className="h4 fw-bold text-primary mb-0">{resumen.usuariosActivos}</div>
              </div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="card border-0 shadow-sm">
              <div className="card-body">
                <div className="small text-muted fw-semibold">Cocheras activas</div>
                <div className="h4 fw-bold text-success mb-0">{resumen.cocherasActivas}</div>
              </div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="card border-0 shadow-sm">
              <div className="card-body">
                <div className="small text-muted fw-semibold">Suscripciones activas</div>
                <div className="h4 fw-bold text-info mb-0">{resumen.suscripcionesActivas}</div>
              </div>
            </div>
          </div>
          <div className="col-6 col-md-3">
            <div className="card border-0 shadow-sm">
              <div className="card-body">
                <div className="small text-muted fw-semibold">Pagos pendientes</div>
                <div className="h4 fw-bold text-danger mb-0">{resumen.pagosPendientes}</div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Accesos rápidos */}
      <div className="row g-3">
        {ACCESOS.map((item) => (
          <div key={item.to} className="col-md-6 col-xl-4">
            <Link to={item.to} className="text-decoration-none">
              <div className="card border-0 shadow-sm h-100 hover-lift">
                <div className="card-body d-flex flex-column">
                  <div className="d-flex align-items-center gap-2 mb-2">
                    <span className={`badge text-bg-${item.color} p-2`}>
                      <i className={`bi ${item.icono}`} />
                    </span>
                    <h2 className="h6 fw-bold text-dark mb-0">{item.titulo}</h2>
                  </div>
                  <p className="text-muted small mb-3 flex-grow-1">{item.desc}</p>
                  <div className="small fw-semibold text-primary">
                    Abrir módulo <i className="bi bi-arrow-right ms-1" />
                  </div>
                </div>
              </div>
            </Link>
          </div>
        ))}
      </div>
    </OficinaLayout>
  );
}
