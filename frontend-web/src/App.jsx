import { Navigate, Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar';
import RoleRoute from './components/RoleRoute';
import { AuthProvider } from './context/AuthContext';
import CocherasPage from './pages/CocherasPage';
import DashboardClientePage from './pages/DashboardClientePage';
import LoginPage from './pages/LoginPage';
import MiPlanPage from './pages/MiPlanPage';
import MisReservasPage from './pages/MisReservasPage';
import MisVehiculosPage from './pages/MisVehiculosPage';
import RegistroPage from './pages/RegistroPage';
import AdminPadronMorosidadPage from './pages/admin/AdminPadronMorosidadPage';
import AdminReportesPage from './pages/admin/AdminReportesPage';
import EncargadoPanelPage from './pages/encargado/EncargadoPanelPage';
import TerminalBarreraPage from './pages/encargado/TerminalBarreraPage';
import OficinaBeneficiosPage from './pages/oficina/OficinaBeneficiosPage';
import OficinaCocherasPage from './pages/oficina/OficinaCocherasPage';
import OficinaDashboardPage from './pages/oficina/OficinaDashboardPage';
import OficinaLugaresPage from './pages/oficina/OficinaLugaresPage';
import OficinaPagosSuscripcionesPage from './pages/oficina/OficinaPagosSuscripcionesPage';
import OficinaPreciosHistoricosPage from './pages/oficina/OficinaPreciosHistoricosPage';
import OficinaSuscripcionesPage from './pages/oficina/OficinaSuscripcionesPage';
import OficinaTiposEstadiaPage from './pages/oficina/OficinaTiposEstadiaPage';
import OficinaTiposPlanPage from './pages/oficina/OficinaTiposPlanPage';
import OficinaTiposVehiculoPage from './pages/oficina/OficinaTiposVehiculoPage';
import OficinaUsuariosPage from './pages/oficina/OficinaUsuariosPage';

export default function App() {
  return (
    <AuthProvider>
      <div className="min-vh-100 d-flex flex-column">
        <Navbar />
        <main className="flex-grow-1">
          <Routes>
            {/* Rutas públicas */}
            <Route path="/" element={<CocherasPage />} />
            <Route path="/cocheras" element={<CocherasPage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/registro" element={<RegistroPage />} />

            {/* Portal Ciudadano (CLIENTE) */}
            <Route
              path="/inicio"
              element={
                <RoleRoute allowedRoles={['CLIENTE']}>
                  <DashboardClientePage />
                </RoleRoute>
              }
            />
            <Route
              path="/panel"
              element={
                <RoleRoute allowedRoles={['CLIENTE']}>
                  <DashboardClientePage />
                </RoleRoute>
              }
            />
            <Route
              path="/reservas"
              element={
                <RoleRoute allowedRoles={['CLIENTE']}>
                  <MisReservasPage />
                </RoleRoute>
              }
            />
            <Route
              path="/vehiculos"
              element={
                <RoleRoute allowedRoles={['CLIENTE']}>
                  <MisVehiculosPage />
                </RoleRoute>
              }
            />
            <Route
              path="/mi-plan"
              element={
                <RoleRoute allowedRoles={['CLIENTE']}>
                  <MiPlanPage />
                </RoleRoute>
              }
            />

            {/* Back-Office Municipal (ADMIN, TRABAJADOR) */}
            <Route
              path="/oficina"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaDashboardPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/usuarios"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaUsuariosPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/cocheras"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaCocherasPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/lugares"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaLugaresPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/tipos-estadia"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaTiposEstadiaPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/tipos-vehiculo"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaTiposVehiculoPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/tipos-plan"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaTiposPlanPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/beneficios"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaBeneficiosPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/precios-historicos"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaPreciosHistoricosPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/suscripciones"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaSuscripcionesPage />
                </RoleRoute>
              }
            />
            <Route
              path="/oficina/pagos-suscripciones"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'TRABAJADOR']}>
                  <OficinaPagosSuscripcionesPage />
                </RoleRoute>
              }
            />

            {/* Operación de Cochera y Barrera (ADMIN, ENCARGADO) */}
            <Route
              path="/encargado"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'ENCARGADO']}>
                  <EncargadoPanelPage />
                </RoleRoute>
              }
            />
            <Route
              path="/terminal-barrera"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'ENCARGADO']}>
                  <TerminalBarreraPage />
                </RoleRoute>
              }
            />
            <Route
              path="/encargado/barrera"
              element={
                <RoleRoute allowedRoles={['ADMIN', 'ENCARGADO']}>
                  <TerminalBarreraPage />
                </RoleRoute>
              }
            />

            {/* Reportes y Auditoría (ADMIN) */}
            <Route
              path="/admin"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <Navigate to="/admin/reportes" replace />
                </RoleRoute>
              }
            />
            <Route
              path="/admin/reportes"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <AdminReportesPage />
                </RoleRoute>
              }
            />
            <Route
              path="/admin/padron-morosidad"
              element={
                <RoleRoute allowedRoles={['ADMIN']}>
                  <AdminPadronMorosidadPage />
                </RoleRoute>
              }
            />

            <Route path="*" element={<Navigate to="/cocheras" replace />} />
          </Routes>
        </main>
        <footer className="bg-white border-top py-3 mt-5 no-print">
          <div className="container text-center text-muted small">
            Municipalidad de Rosario · Sistema de Estacionamiento Inteligente
          </div>
        </footer>
      </div>
    </AuthProvider>
  );
}
