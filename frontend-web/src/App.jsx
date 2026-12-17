import { Navigate, Route, Routes } from 'react-router-dom';
import Navbar from './components/Navbar';
import ProtectedRoute from './components/ProtectedRoute';
import { AuthProvider } from './context/AuthContext';
import CocherasPage from './pages/CocherasPage';
import DashboardClientePage from './pages/DashboardClientePage';
import LoginPage from './pages/LoginPage';
import MiPlanPage from './pages/MiPlanPage';
import MisReservasPage from './pages/MisReservasPage';
import MisVehiculosPage from './pages/MisVehiculosPage';
import RegistroPage from './pages/RegistroPage';

export default function App() {
  return (
    <AuthProvider>
      <div className="min-vh-100 d-flex flex-column">
        <Navbar />
        <main className="flex-grow-1">
          <Routes>
            <Route path="/" element={<CocherasPage />} />
            <Route path="/cocheras" element={<CocherasPage />} />
            <Route path="/login" element={<LoginPage />} />
            <Route path="/registro" element={<RegistroPage />} />
            <Route
              path="/panel"
              element={
                <ProtectedRoute>
                  <DashboardClientePage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/reservas"
              element={
                <ProtectedRoute>
                  <MisReservasPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/vehiculos"
              element={
                <ProtectedRoute>
                  <MisVehiculosPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/mi-plan"
              element={
                <ProtectedRoute>
                  <MiPlanPage />
                </ProtectedRoute>
              }
            />
            <Route path="*" element={<Navigate to="/cocheras" replace />} />
          </Routes>
        </main>
        <footer className="bg-white border-top py-3 mt-5">
          <div className="container text-center text-muted small">
            Municipalidad de Rosario · Sistema de Estacionamiento Inteligente · Portal Ciudadano
          </div>
        </footer>
      </div>
    </AuthProvider>
  );
}
