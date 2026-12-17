import { useEffect, useState } from 'react';
import {
  eliminarVehiculoApi,
  obtenerVehiculosApi,
  registrarVehiculoApi,
} from '../api/vehiculosApi';

const PATENTE_REGEX = /^[A-Z0-9]{6,8}$/;
const MAX_DESC_LEN = 100;

export default function MisVehiculosPage() {
  const [vehiculos, setVehiculos] = useState([]);
  const [tiposVehiculo, setTiposVehiculo] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [errorCarga, setErrorCarga] = useState('');

  const [patente, setPatente] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [idTipoVehiculo, setIdTipoVehiculo] = useState('');
  const [guardando, setGuardando] = useState(false);
  const [eliminandoPatente, setEliminandoPatente] = useState(null);
  const [alerta, setAlerta] = useState(null);

  const cargarDatos = async () => {
    setCargando(true);
    setErrorCarga('');
    try {
      const data = await obtenerVehiculosApi({ incluirTipos: true });
      const listaVehiculos = Array.isArray(data?.vehiculos) ? data.vehiculos : [];
      const listaTipos = Array.isArray(data?.tiposVehiculo) ? data.tiposVehiculo : [];
      setVehiculos(listaVehiculos);
      setTiposVehiculo(listaTipos);
      if (listaTipos.length > 0 && !idTipoVehiculo) {
        setIdTipoVehiculo(String(listaTipos[0].numero));
      }
    } catch (err) {
      setErrorCarga(err.message || 'No se pudo cargar tu flota de vehículos.');
    } finally {
      setCargando(false);
    }
  };

  useEffect(() => {
    cargarDatos();
  }, []);

  const patenteNormalizada = patente.trim().toUpperCase();
  const patenteEsValida = PATENTE_REGEX.test(patenteNormalizada);

  const handleRegistrar = async (e) => {
    e.preventDefault();
    setAlerta(null);

    if (!patenteEsValida) {
      setAlerta({
        tipo: 'danger',
        texto:
          'Formato de patente inválido. Debe tener entre 6 y 8 caracteres alfanuméricos sin espacios ni guiones (ej. ABC123 o AB123CD).',
      });
      return;
    }

    if (descripcion.trim().length > MAX_DESC_LEN) {
      setAlerta({
        tipo: 'danger',
        texto: `La descripción no puede superar los ${MAX_DESC_LEN} caracteres.`,
      });
      return;
    }

    if (!idTipoVehiculo) {
      setAlerta({ tipo: 'danger', texto: 'Seleccioná un tipo de vehículo.' });
      return;
    }

    setGuardando(true);
    try {
      await registrarVehiculoApi({
        patente: patenteNormalizada,
        descripcion: descripcion.trim(),
        idTipoVehiculo: Number(idTipoVehiculo),
      });
      setPatente('');
      setDescripcion('');
      setAlerta({
        tipo: 'success',
        texto: `Vehículo ${patenteNormalizada} registrado correctamente en tu flota.`,
      });
      await cargarDatos();
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto: err.message || 'No se pudo registrar el vehículo.',
      });
    } finally {
      setGuardando(false);
    }
  };

  const handleEliminar = async (patenteAEliminar) => {
    const confirmado = window.confirm(
      `¿Seguro que querés eliminar el vehículo ${patenteAEliminar} de tu cuenta?`
    );
    if (!confirmado) return;

    setAlerta(null);
    setEliminandoPatente(patenteAEliminar);
    try {
      await eliminarVehiculoApi(patenteAEliminar);
      setAlerta({
        tipo: 'success',
        texto: `Vehículo ${patenteAEliminar} eliminado de tu flota.`,
      });
      await cargarDatos();
    } catch (err) {
      setAlerta({
        tipo: 'danger',
        texto:
          err.message ||
          'No se pudo eliminar el vehículo. Verificá si tiene reservas asociadas.',
      });
    } finally {
      setEliminandoPatente(null);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-4">
        <div>
          <h1 className="h3 fw-bold mb-1">
            <i className="bi bi-car-front-fill text-success me-2" />
            Mis Vehículos
          </h1>
          <p className="text-muted small mb-0">
            Registrá y administrá las patentes autorizadas en tu cuenta para reservar cocheras.
          </p>
        </div>
        <span className="badge bg-success bg-opacity-10 text-success fs-6 px-3 py-2">
          {vehiculos.length} {vehiculos.length === 1 ? 'vehículo' : 'vehículos'}
        </span>
      </div>

      {alerta && (
        <div
          className={`alert alert-${alerta.tipo} alert-dismissible fade show rounded-4 shadow-sm`}
          role="alert"
        >
          <i
            className={`bi ${
              alerta.tipo === 'success'
                ? 'bi-check-circle-fill'
                : 'bi-exclamation-triangle-fill'
            } me-2`}
          />
          {alerta.texto}
          <button
            type="button"
            className="btn-close"
            aria-label="Cerrar"
            onClick={() => setAlerta(null)}
          />
        </div>
      )}

      <div className="row g-4">
        {/* Formulario de alta */}
        <div className="col-lg-4">
          <div className="card card-modern">
            <div className="card-header bg-white border-bottom py-3 rounded-top-4">
              <h5 className="mb-0 fw-bold text-dark">
                <i className="bi bi-plus-circle-fill text-success me-2" />
                Registrar Vehículo
              </h5>
            </div>
            <div className="card-body p-4">
              <form onSubmit={handleRegistrar}>
                <div className="mb-3">
                  <label htmlFor="inputPatente" className="form-label small fw-bold text-secondary">
                    Patente (sin espacios ni guiones)
                  </label>
                  <input
                    id="inputPatente"
                    type="text"
                    className={`form-control font-monospace text-uppercase ${
                      patente.length > 0
                        ? patenteEsValida
                          ? 'is-valid'
                          : 'is-invalid'
                        : ''
                    }`}
                    placeholder="Ej. AB123CD o ABC123"
                    maxLength={8}
                    value={patente}
                    onChange={(e) => setPatente(e.target.value.toUpperCase().replace(/\s+/g, ''))}
                    required
                  />
                  <div className="form-text">Entre 6 y 8 caracteres alfanuméricos (A-Z, 0-9).</div>
                </div>

                <div className="mb-3">
                  <label htmlFor="selectTipoVeh" className="form-label small fw-bold text-secondary">
                    Tipo de Vehículo
                  </label>
                  <select
                    id="selectTipoVeh"
                    className="form-select"
                    value={idTipoVehiculo}
                    onChange={(e) => setIdTipoVehiculo(e.target.value)}
                    disabled={cargando || tiposVehiculo.length === 0}
                    required
                  >
                    {tiposVehiculo.length === 0 ? (
                      <option value="">Sin categorías disponibles</option>
                    ) : (
                      tiposVehiculo.map((tv) => (
                        <option key={tv.numero} value={tv.numero}>
                          {tv.nombre}
                        </option>
                      ))
                    )}
                  </select>
                </div>

                <div className="mb-4">
                  <div className="d-flex justify-content-between">
                    <label
                      htmlFor="inputDescripcion"
                      className="form-label small fw-bold text-secondary"
                    >
                      Descripción / Modelo (opcional)
                    </label>
                    <span className="small text-muted">
                      {descripcion.length}/{MAX_DESC_LEN}
                    </span>
                  </div>
                  <input
                    id="inputDescripcion"
                    type="text"
                    className="form-control"
                    placeholder="Ej. Fiat Cronos Gris"
                    maxLength={MAX_DESC_LEN}
                    value={descripcion}
                    onChange={(e) => setDescripcion(e.target.value)}
                  />
                </div>

                <button
                  type="submit"
                  className="btn btn-success w-100 fw-bold py-2"
                  disabled={guardando || cargando}
                >
                  {guardando ? (
                    <>
                      <span className="spinner-border spinner-border-sm me-2" role="status" />
                      Registrando...
                    </>
                  ) : (
                    <>
                      <i className="bi bi-save me-2" />
                      Agregar a mi Flota
                    </>
                  )}
                </button>
              </form>
            </div>
          </div>
        </div>

        {/* Listado de vehículos */}
        <div className="col-lg-8">
          <div className="card card-modern">
            <div className="card-header bg-white border-bottom py-3 rounded-top-4">
              <h5 className="mb-0 fw-bold text-dark">
                <i className="bi bi-list-ul text-primary me-2" />
                Vehículos Registrados
              </h5>
            </div>
            <div className="card-body p-0">
              {cargando ? (
                <div className="p-5 text-center">
                  <div className="spinner-border text-primary" role="status" />
                  <p className="small text-muted mt-3 mb-0">Cargando tu flota...</p>
                </div>
              ) : errorCarga ? (
                <div className="p-4">
                  <div className="alert alert-danger mb-0 d-flex justify-content-between align-items-center">
                    <span>{errorCarga}</span>
                    <button
                      type="button"
                      className="btn btn-sm btn-outline-danger"
                      onClick={cargarDatos}
                    >
                      Reintentar
                    </button>
                  </div>
                </div>
              ) : vehiculos.length === 0 ? (
                <div className="p-5 text-center text-muted">
                  <i className="bi bi-car-front fs-1 d-block mb-2 opacity-50" />
                  <p className="mb-0">
                    Todavía no registraste vehículos. Agregá tu primera patente para poder reservar.
                  </p>
                </div>
              ) : (
                <div className="table-responsive">
                  <table className="table table-hover align-middle mb-0">
                    <thead className="table-light small text-muted">
                      <tr>
                        <th className="ps-4">Patente</th>
                        <th>Categoría</th>
                        <th>Descripción</th>
                        <th className="text-end pe-4">Acciones</th>
                      </tr>
                    </thead>
                    <tbody>
                      {vehiculos.map((v) => (
                        <tr key={v.patente}>
                          <td className="ps-4">
                            <span className="badge bg-dark font-monospace fs-6 px-3 py-2">
                              {v.patente}
                            </span>
                          </td>
                          <td>
                            <span className="badge bg-primary bg-opacity-10 text-primary">
                              {v.tipoVehiculo || `Tipo #${v.idTipoVehiculo}`}
                            </span>
                          </td>
                          <td className="text-secondary">
                            {v.descripcion && v.descripcion.trim() !== '' ? v.descripcion : '-'}
                          </td>
                          <td className="text-end pe-4">
                            <button
                              type="button"
                              className="btn btn-outline-danger btn-sm fw-semibold"
                              disabled={eliminandoPatente === v.patente}
                              onClick={() => handleEliminar(v.patente)}
                            >
                              {eliminandoPatente === v.patente ? (
                                <span className="spinner-border spinner-border-sm" role="status" />
                              ) : (
                                <>
                                  <i className="bi bi-trash me-1" />
                                  Eliminar
                                </>
                              )}
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
