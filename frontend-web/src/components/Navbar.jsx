import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export default function Navbar() {
  const { estaAutenticado, usuario, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <nav className="navbar navbar-expand-lg navbar-dark bg-municipal shadow-sm sticky-top">
      <div className="container">
        <Link className="navbar-brand fw-bold d-flex align-items-center gap-2" to="/cocheras">
          <span className="brand-badge">
            <i className="bi bi-p-square-fill" />
          </span>
          <span>MR Estacionamiento</span>
        </Link>

        <button
          className="navbar-toggler border-0"
          type="button"
          data-bs-toggle="collapse"
          data-bs-target="#navbarCiudadano"
          aria-controls="navbarCiudadano"
          aria-expanded="false"
          aria-label="Abrir navegación"
        >
          <span className="navbar-toggler-icon" />
        </button>

        <div className="collapse navbar-collapse" id="navbarCiudadano">
          <ul className="navbar-nav me-auto mb-2 mb-lg-0">
            <li className="nav-item">
              <NavLink className="nav-link" to="/cocheras">
                <i className="bi bi-building me-1" />
                Cocheras
              </NavLink>
            </li>
            {estaAutenticado && (
              <>
                <li className="nav-item">
                  <NavLink className="nav-link" to="/panel">
                    <i className="bi bi-grid-1x2-fill me-1" />
                    Mi Panel
                  </NavLink>
                </li>
                <li className="nav-item">
                  <NavLink className="nav-link" to="/reservas">
                    <i className="bi bi-calendar2-check-fill me-1" />
                    Mis Reservas
                  </NavLink>
                </li>
                <li className="nav-item">
                  <NavLink className="nav-link" to="/vehiculos">
                    <i className="bi bi-car-front-fill me-1" />
                    Mis Vehículos
                  </NavLink>
                </li>
                <li className="nav-item">
                  <NavLink className="nav-link" to="/mi-plan">
                    <i className="bi bi-award-fill me-1" />
                    Mi Plan
                  </NavLink>
                </li>
              </>
            )}
          </ul>

          <div className="d-flex align-items-center gap-2">
            {estaAutenticado ? (
              <>
                <span className="text-white-50 small d-none d-md-inline me-1">
                  <i className="bi bi-person-circle text-white me-1" />
                  <strong className="text-white">
                    {usuario?.nombre} {usuario?.apellido}
                  </strong>
                </span>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="btn btn-outline-light btn-sm fw-semibold"
                >
                  <i className="bi bi-box-arrow-right me-1" />
                  Salir
                </button>
              </>
            ) : (
              <>
                <Link className="btn btn-outline-light btn-sm fw-semibold" to="/login">
                  <i className="bi bi-box-arrow-in-right me-1" />
                  Ingresar
                </Link>
                <Link className="btn btn-warning btn-sm fw-bold text-dark" to="/registro">
                  <i className="bi bi-person-plus-fill me-1" />
                  Crear Cuenta
                </Link>
              </>
            )}
          </div>
        </div>
      </div>
    </nav>
  );
}
