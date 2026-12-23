import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  actualizarUsuarioOficinaApi,
  asignarCocheraEncargadoApi,
  crearUsuarioOficinaApi,
  darDeBajaUsuarioOficinaApi,
  finalizarAsignacionEncargadoApi,
  obtenerCocherasOficinaApi,
  obtenerUsuariosOficinaApi,
  reactivarUsuarioOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';
import { useAuth } from '../../context/AuthContext';

const FORM_INICIAL = {
  nombre: '',
  apellido: '',
  nombreUsuario: '',
  mail: '',
  mailRecuperacion: '',
  numeroTelefono: '',
  direccion: '',
  rol: 'CLIENTE',
  contrasenia: '',
  confirmarContrasenia: '',
  codigoCocheraInicial: '',
};

export default function OficinaUsuariosPage() {
  const { usuario: actor } = useAuth();
  const esAdmin = actor?.rol === 'ADMIN';

  const [usuarios, setUsuarios] = useState([]);
  const [asignaciones, setAsignaciones] = useState([]);
  const [cocheras, setCocheras] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  // Filtros
  const [busqueda, setBusqueda] = useState('');
  const [filtroRol, setFiltroRol] = useState('TODOS');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Modal alta/edición
  const [modalAbierto, setModalAbierto] = useState(false);
  const [editandoNumero, setEditandoNumero] = useState(null);
  const [form, setForm] = useState(FORM_INICIAL);
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  // Modal asignar cochera a encargado
  const [modalAsigAbierto, setModalAsigAbierto] = useState(false);
  const [asigForm, setAsigForm] = useState({ numeroUsuario: '', codigoCochera: '' });
  const [guardandoAsig, setGuardandoAsig] = useState(false);

  const cargarDatos = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const [uData, cocherasData] = await Promise.all([
        obtenerUsuariosOficinaApi(),
        obtenerCocherasOficinaApi(),
      ]);
      setUsuarios(uData?.usuarios || []);
      setAsignaciones(uData?.asignacionesActivas || []);
      setCocheras((Array.isArray(cocherasData) ? cocherasData : []).filter((c) => c.activa));
    } catch (err) {
      setError(err.message || 'No se pudieron cargar los usuarios.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarDatos();
  }, [cargarDatos]);

  const filtrados = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return usuarios.filter((u) => {
      if (filtroRol !== 'TODOS' && u.rol !== filtroRol) return false;
      if (filtroEstado === 'ACTIVOS' && !u.activo) return false;
      if (filtroEstado === 'INACTIVOS' && u.activo) return false;
      if (!q) return true;
      return (
        `${u.nombre} ${u.apellido}`.toLowerCase().includes(q) ||
        (u.nombreUsuario || '').toLowerCase().includes(q) ||
        (u.mail || '').toLowerCase().includes(q)
      );
    });
  }, [usuarios, busqueda, filtroRol, filtroEstado]);

  const encargadosActivos = useMemo(
    () => usuarios.filter((u) => u.activo && u.rol === 'ENCARGADO'),
    [usuarios]
  );

  const abrirAlta = () => {
    setEditandoNumero(null);
    setForm(FORM_INICIAL);
    setErrorModal('');
    setModalAbierto(true);
  };

  const abrirEdicion = (u) => {
    setEditandoNumero(u.numero);
    setForm({
      nombre: u.nombre || '',
      apellido: u.apellido || '',
      nombreUsuario: u.nombreUsuario || '',
      mail: u.mail || '',
      mailRecuperacion: u.mailRecuperacion || '',
      numeroTelefono: u.numeroTelefono || '',
      direccion: u.direccion || '',
      rol: u.rol || 'CLIENTE',
      contrasenia: '',
      confirmarContrasenia: '',
      codigoCocheraInicial: '',
    });
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');

    if (form.contrasenia && form.contrasenia !== form.confirmarContrasenia) {
      setErrorModal('Las contraseñas no coinciden.');
      return;
    }

    setGuardando(true);
    try {
      const payload = {
        nombre: form.nombre.trim(),
        apellido: form.apellido.trim(),
        nombreUsuario: form.nombreUsuario.trim(),
        mail: form.mail.trim(),
        mailRecuperacion: form.mailRecuperacion.trim() || null,
        numeroTelefono: form.numeroTelefono.trim(),
        direccion: form.direccion.trim(),
        rol: form.rol,
      };
      if (form.contrasenia) {
        payload.contrasenia = form.contrasenia;
        payload.confirmarContrasenia = form.confirmarContrasenia;
      }
      if (!editandoNumero && form.rol === 'ENCARGADO' && form.codigoCocheraInicial) {
        payload.codigoCocheraInicial = Number(form.codigoCocheraInicial);
      }

      if (editandoNumero) {
        await actualizarUsuarioOficinaApi(editandoNumero, payload);
        setExito('Usuario actualizado correctamente.');
      } else {
        await crearUsuarioOficinaApi(payload);
        setExito('Usuario registrado correctamente.');
      }
      setModalAbierto(false);
      await cargarDatos();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo guardar el usuario.');
    } finally {
      setGuardando(false);
    }
  };

  const handleToggleEstado = async (u) => {
    const accionTxt = u.activo ? 'dar de baja' : 'reactivar';
    if (!window.confirm(`¿Confirmás ${accionTxt} a ${u.nombre} ${u.apellido} (@${u.nombreUsuario})?`)) {
      return;
    }
    setError('');
    setExito('');
    try {
      if (u.activo) {
        await darDeBajaUsuarioOficinaApi(u.numero);
        setExito('Usuario dado de baja correctamente.');
      } else {
        await reactivarUsuarioOficinaApi(u.numero);
        setExito('Usuario reactivado correctamente.');
      }
      await cargarDatos();
    } catch (err) {
      setError(err.message || 'No se pudo cambiar el estado del usuario.');
    }
  };

  const handleAsignarCochera = async (e) => {
    e.preventDefault();
    setError('');
    setExito('');
    setGuardandoAsig(true);
    try {
      await asignarCocheraEncargadoApi(Number(asigForm.numeroUsuario), Number(asigForm.codigoCochera));
      setModalAsigAbierto(false);
      setAsigForm({ numeroUsuario: '', codigoCochera: '' });
      setExito('Cochera asignada al encargado correctamente.');
      await cargarDatos();
    } catch (err) {
      setError(err.message || 'No se pudo asignar la cochera.');
    } finally {
      setGuardandoAsig(false);
    }
  };

  const handleFinalizarAsignacion = async (asig) => {
    if (!window.confirm(`¿Finalizar la asignación de ${asig.nombreCompletoUsuario} en ${asig.nombreCochera}?`)) {
      return;
    }
    setError('');
    setExito('');
    try {
      await finalizarAsignacionEncargadoApi(asig.numeroUsuario, asig.codigoCochera);
      setExito('Asignación finalizada correctamente.');
      await cargarDatos();
    } catch (err) {
      setError(err.message || 'No se pudo finalizar la asignación.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Usuarios"
      subtitulo="Alta, edición, baja lógica y asignación de encargados a cocheras."
      acciones={
        <>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm fw-semibold"
            onClick={() => setModalAsigAbierto(true)}
          >
            <i className="bi bi-link-45deg me-1" />
            Asignar Encargado
          </button>
          <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
            <i className="bi bi-person-plus-fill me-1" />
            Nuevo Usuario
          </button>
        </>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      {/* Filtros */}
      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <div className="row g-2">
            <div className="col-md-5">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar por nombre, usuario o correo..."
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
            <div className="col-6 col-md-3">
              <select
                className="form-select form-select-sm"
                value={filtroRol}
                onChange={(e) => setFiltroRol(e.target.value)}
              >
                <option value="TODOS">Todos los roles</option>
                <option value="CLIENTE">CLIENTE</option>
                <option value="TRABAJADOR">TRABAJADOR</option>
                <option value="ENCARGADO">ENCARGADO</option>
                <option value="ADMIN">ADMIN</option>
              </select>
            </div>
            <div className="col-6 col-md-4">
              <select
                className="form-select form-select-sm"
                value={filtroEstado}
                onChange={(e) => setFiltroEstado(e.target.value)}
              >
                <option value="TODOS">Todos los estados</option>
                <option value="ACTIVOS">Solo activos</option>
                <option value="INACTIVOS">Solo dados de baja</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      {/* Tabla usuarios */}
      <div className="card border-0 shadow-sm mb-4">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">#</th>
                <th>Nombre y Usuario</th>
                <th>Contacto</th>
                <th>Rol</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    Cargando usuarios...
                  </td>
                </tr>
              ) : filtrados.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    No se encontraron usuarios con esos filtros.
                  </td>
                </tr>
              ) : (
                filtrados.map((u) => {
                  const protegido = !esAdmin && u.rol === 'ADMIN';
                  const esMismoAdmin = esAdmin && u.numero === actor?.numero;
                  return (
                    <tr key={u.numero}>
                      <td className="ps-3 fw-bold text-secondary">{u.numero}</td>
                      <td>
                        <div className="fw-semibold">
                          {u.nombre} {u.apellido}
                        </div>
                        <div className="text-muted">@{u.nombreUsuario}</div>
                      </td>
                      <td>
                        <div>{u.mail}</div>
                        <div className="text-muted">{u.numeroTelefono}</div>
                      </td>
                      <td>
                        <span className="badge text-bg-secondary">{u.rol}</span>
                      </td>
                      <td>
                        <span className={`badge ${u.activo ? 'text-bg-success' : 'text-bg-danger'}`}>
                          {u.activo ? 'Activo' : 'Inactivo'}
                        </span>
                      </td>
                      <td className="text-end pe-3">
                        <div className="d-inline-flex gap-1">
                          <button
                            type="button"
                            className="btn btn-outline-warning btn-sm text-dark"
                            disabled={protegido}
                            title={protegido ? 'Solo ADMIN puede editar administradores' : 'Editar'}
                            onClick={() => abrirEdicion(u)}
                          >
                            <i className="bi bi-pencil-square" />
                          </button>
                          <button
                            type="button"
                            className={`btn btn-sm ${u.activo ? 'btn-outline-danger' : 'btn-outline-success'}`}
                            disabled={protegido || (u.activo && esMismoAdmin)}
                            title={u.activo ? 'Dar de baja' : 'Reactivar'}
                            onClick={() => handleToggleEstado(u)}
                          >
                            <i className={`bi ${u.activo ? 'bi-ban' : 'bi-arrow-counterclockwise'}`} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Asignaciones activas de encargados */}
      <div className="card border-0 shadow-sm">
        <div className="card-header bg-white fw-bold small">
          <i className="bi bi-building-check text-primary me-2" />
          Asignaciones Vigentes de Encargados ({asignaciones.length})
        </div>
        <div className="table-responsive">
          <table className="table table-sm align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Encargado</th>
                <th>Cochera</th>
                <th>Desde</th>
                <th className="text-end pe-3">Acción</th>
              </tr>
            </thead>
            <tbody>
              {asignaciones.length === 0 ? (
                <tr>
                  <td colSpan="4" className="text-center py-3 text-muted">
                    No hay asignaciones activas.
                  </td>
                </tr>
              ) : (
                asignaciones.map((a) => (
                  <tr key={`${a.numeroUsuario}-${a.codigoCochera}-${a.fechaDesde}`}>
                    <td className="ps-3 fw-semibold">
                      {a.nombreCompletoUsuario} <span className="text-muted">(@{a.nombreUsuario})</span>
                    </td>
                    <td>{a.nombreCochera}</td>
                    <td>{a.fechaDesde}</td>
                    <td className="text-end pe-3">
                      <button
                        type="button"
                        className="btn btn-outline-danger btn-sm"
                        onClick={() => handleFinalizarAsignacion(a)}
                      >
                        Finalizar
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Modal Alta/Edición Usuario */}
      <FormModal
        abierto={modalAbierto}
        titulo={editandoNumero ? `Editar Usuario #${editandoNumero}` : 'Registrar Nuevo Usuario'}
        tamano="modal-lg"
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="row g-3">
            <div className="col-md-6">
              <label className="form-label small fw-bold">Nombre *</label>
              <input
                type="text"
                className="form-control"
                value={form.nombre}
                onChange={(e) => setForm({ ...form, nombre: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Apellido *</label>
              <input
                type="text"
                className="form-control"
                value={form.apellido}
                onChange={(e) => setForm({ ...form, apellido: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Nombre de usuario *</label>
              <input
                type="text"
                className="form-control"
                value={form.nombreUsuario}
                onChange={(e) => setForm({ ...form, nombreUsuario: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Rol *</label>
              <select
                className="form-select"
                value={form.rol}
                onChange={(e) => setForm({ ...form, rol: e.target.value })}
              >
                <option value="CLIENTE">CLIENTE</option>
                <option value="TRABAJADOR">TRABAJADOR</option>
                <option value="ENCARGADO">ENCARGADO</option>
                {esAdmin && <option value="ADMIN">ADMIN</option>}
              </select>
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Correo electrónico *</label>
              <input
                type="email"
                className="form-control"
                value={form.mail}
                onChange={(e) => setForm({ ...form, mail: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Correo recuperación (opcional)</label>
              <input
                type="email"
                className="form-control"
                value={form.mailRecuperacion}
                onChange={(e) => setForm({ ...form, mailRecuperacion: e.target.value })}
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Teléfono *</label>
              <input
                type="text"
                className="form-control"
                value={form.numeroTelefono}
                onChange={(e) => setForm({ ...form, numeroTelefono: e.target.value })}
                required
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">Dirección *</label>
              <input
                type="text"
                className="form-control"
                value={form.direccion}
                onChange={(e) => setForm({ ...form, direccion: e.target.value })}
                required
              />
            </div>

            {!editandoNumero && form.rol === 'ENCARGADO' && (
              <div className="col-12">
                <label className="form-label small fw-bold">Cochera inicial asignada (opcional)</label>
                <select
                  className="form-select"
                  value={form.codigoCocheraInicial}
                  onChange={(e) => setForm({ ...form, codigoCocheraInicial: e.target.value })}
                >
                  <option value="">Sin asignación inicial</option>
                  {cocheras.map((c) => (
                    <option key={c.codigo} value={c.codigo}>
                      #{c.codigo} - {c.nombre} ({c.direccion})
                    </option>
                  ))}
                </select>
              </div>
            )}

            <div className="col-md-6">
              <label className="form-label small fw-bold">
                {editandoNumero ? 'Nueva contraseña (opcional)' : 'Contraseña * (mín. 8)'}
              </label>
              <input
                type="password"
                className="form-control"
                value={form.contrasenia}
                onChange={(e) => setForm({ ...form, contrasenia: e.target.value })}
                required={!editandoNumero}
                minLength={8}
              />
            </div>
            <div className="col-md-6">
              <label className="form-label small fw-bold">
                {editandoNumero ? 'Confirmar nueva contraseña' : 'Confirmar contraseña *'}
              </label>
              <input
                type="password"
                className="form-control"
                value={form.confirmarContrasenia}
                onChange={(e) => setForm({ ...form, confirmarContrasenia: e.target.value })}
                required={!editandoNumero || Boolean(form.contrasenia)}
              />
            </div>
          </div>

          <div className="d-flex justify-content-end gap-2 mt-4">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardando}>
              {guardando ? 'Guardando...' : editandoNumero ? 'Actualizar Usuario' : 'Crear Usuario'}
            </button>
          </div>
        </form>
      </FormModal>

      {/* Modal Asignar Encargado a Cochera */}
      <FormModal
        abierto={modalAsigAbierto}
        titulo="Asignar Encargado a Cochera"
        onCerrar={() => setModalAsigAbierto(false)}
      >
        <form onSubmit={handleAsignarCochera}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Encargado activo *</label>
            <select
              className="form-select"
              value={asigForm.numeroUsuario}
              onChange={(e) => setAsigForm({ ...asigForm, numeroUsuario: e.target.value })}
              required
            >
              <option value="">Seleccioná un encargado...</option>
              {encargadosActivos.map((e) => (
                <option key={e.numero} value={e.numero}>
                  {e.nombre} {e.apellido} (@{e.nombreUsuario})
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Cochera activa *</label>
            <select
              className="form-select"
              value={asigForm.codigoCochera}
              onChange={(e) => setAsigForm({ ...asigForm, codigoCochera: e.target.value })}
              required
            >
              <option value="">Seleccioná una cochera...</option>
              {cocheras.map((c) => (
                <option key={c.codigo} value={c.codigo}>
                  #{c.codigo} - {c.nombre}
                </option>
              ))}
            </select>
          </div>
          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAsigAbierto(false)}>
              Cancelar
            </button>
            <button type="submit" className="btn btn-primary fw-semibold" disabled={guardandoAsig}>
              {guardandoAsig ? 'Asignando...' : 'Asignar'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
