import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  cancelarDowngradeOficinaApi,
  cancelarSuscripcionOficinaApi,
  gestionarSuscripcionOficinaApi,
  obtenerCocherasOficinaApi,
  obtenerLugaresOficinaApi,
  obtenerSuscripcionesOficinaApi,
  obtenerTiposPlanOficinaApi,
  obtenerUsuariosOficinaApi,
} from '../../api/oficinaApi';
import FormModal from '../../components/FormModal';
import OficinaLayout from '../../components/OficinaLayout';
import { useAuth } from '../../context/AuthContext';

function formatearFecha(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleDateString('es-AR');
}

function badgeEstado(estado) {
  switch (estado) {
    case 'ACTIVA':
      return 'text-bg-success';
    case 'VENCIDA':
      return 'text-bg-warning text-dark';
    case 'CANCELADA':
      return 'text-bg-danger';
    case 'PAUSADA':
      return 'text-bg-secondary';
    default:
      return 'text-bg-light text-dark';
  }
}

export default function OficinaSuscripcionesPage() {
  const { usuario: actor } = useAuth();
  const esAdmin = actor?.rol === 'ADMIN';

  const [suscripciones, setSuscripciones] = useState([]);
  const [usuarios, setUsuarios] = useState([]);
  const [planes, setPlanes] = useState([]);
  const [cocheras, setCocheras] = useState([]);
  const [lugares, setLugares] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [error, setError] = useState('');
  const [exito, setExito] = useState('');

  // Filtros
  const [busqueda, setBusqueda] = useState('');
  const [filtroEstado, setFiltroEstado] = useState('TODOS');

  // Modal alta / cambio manual
  const [modalAbierto, setModalAbierto] = useState(false);
  const [form, setForm] = useState({
    numeroUsuario: '',
    codigoPlan: '',
    codigoCochera: '',
    codigoLugar: '',
  });
  const [guardando, setGuardando] = useState(false);
  const [errorModal, setErrorModal] = useState('');

  const cargarTodo = useCallback(async () => {
    setCargando(true);
    setError('');
    try {
      const [sData, uData, pData, cData, lData] = await Promise.all([
        obtenerSuscripcionesOficinaApi(),
        obtenerUsuariosOficinaApi(),
        obtenerTiposPlanOficinaApi(),
        obtenerCocherasOficinaApi(),
        obtenerLugaresOficinaApi(),
      ]);
      setSuscripciones(Array.isArray(sData) ? sData : []);
      setUsuarios((uData?.usuarios || []).filter((u) => u.activo && u.rol === 'CLIENTE'));
      setPlanes((Array.isArray(pData) ? pData : []).filter((p) => p.activo));
      setCocheras((Array.isArray(cData) ? cData : []).filter((c) => c.activa));
      setLugares((Array.isArray(lData) ? lData : []).filter((l) => l.activo));
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las suscripciones.');
    } finally {
      setCargando(false);
    }
  }, []);

  useEffect(() => {
    cargarTodo();
  }, [cargarTodo]);

  const filtradas = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    return suscripciones.filter((s) => {
      if (filtroEstado !== 'TODOS' && s.estado !== filtroEstado) return false;
      if (!q) return true;
      return (
        (s.nombreCompletoUsuario || '').toLowerCase().includes(q) ||
        (s.mailUsuario || '').toLowerCase().includes(q) ||
        (s.nombrePlan || '').toLowerCase().includes(q)
      );
    });
  }, [suscripciones, busqueda, filtroEstado]);

  const planSeleccionado = useMemo(
    () => planes.find((p) => String(p.codigo) === String(form.codigoPlan)) || null,
    [planes, form.codigoPlan]
  );

  const lugaresDeCochera = useMemo(() => {
    if (!form.codigoCochera) return [];
    return lugares.filter((l) => String(l.codigoCochera) === String(form.codigoCochera));
  }, [lugares, form.codigoCochera]);

  const abrirAlta = () => {
    setForm({ numeroUsuario: '', codigoPlan: '', codigoCochera: '', codigoLugar: '' });
    setErrorModal('');
    setModalAbierto(true);
  };

  const handleGuardar = async (e) => {
    e.preventDefault();
    setErrorModal('');
    setExito('');
    setGuardando(true);
    try {
      const payload = {
        numeroUsuario: Number(form.numeroUsuario),
        codigoPlan: Number(form.codigoPlan),
        codigoCochera:
          planSeleccionado?.incluyeBoxMensual && form.codigoCochera
            ? Number(form.codigoCochera)
            : null,
        codigoLugar:
          planSeleccionado?.incluyeBoxMensual && form.codigoLugar
            ? Number(form.codigoLugar)
            : null,
      };
      const res = await gestionarSuscripcionOficinaApi(payload);
      setModalAbierto(false);
      setExito(res?.mensaje || 'Suscripción procesada correctamente.');
      await cargarTodo();
    } catch (err) {
      setErrorModal(err.message || 'No se pudo procesar la suscripción.');
    } finally {
      setGuardando(false);
    }
  };

  const handleCancelar = async (s) => {
    if (
      !window.confirm(
        `¿Cancelar la suscripción de ${s.nombreCompletoUsuario} (${s.nombrePlan})?`
      )
    ) {
      return;
    }
    setError('');
    setExito('');
    try {
      await cancelarSuscripcionOficinaApi({
        numeroUsuario: s.numeroUsuario,
        codigoPlan: s.codigoPlan,
        fechaDesde: s.fechaDesde,
      });
      setExito('Suscripción cancelada correctamente.');
      await cargarTodo();
    } catch (err) {
      setError(err.message || 'No se pudo cancelar la suscripción.');
    }
  };

  const handleCancelarDowngrade = async (s) => {
    if (
      !window.confirm(
        `¿Cancelar el downgrade programado de ${s.nombreCompletoUsuario} hacia ${s.planSiguiente}?`
      )
    ) {
      return;
    }
    setError('');
    setExito('');
    try {
      await cancelarDowngradeOficinaApi(s.numeroUsuario);
      setExito('Cambio programado cancelado correctamente.');
      await cargarTodo();
    } catch (err) {
      setError(err.message || 'No se pudo cancelar el cambio programado.');
    }
  };

  return (
    <OficinaLayout
      titulo="Gestión de Suscripciones"
      subtitulo="Alta manual, upgrades/downgrades, asignación de mensualistas y cancelaciones."
      acciones={
        <button type="button" className="btn btn-primary btn-sm fw-semibold" onClick={abrirAlta}>
          <i className="bi bi-plus-circle-fill me-1" />
          Nueva / Cambiar Suscripción
        </button>
      }
    >
      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {exito && <div className="alert alert-success py-2 small">{exito}</div>}

      <div className="card border-0 shadow-sm mb-3">
        <div className="card-body py-3">
          <div className="row g-2">
            <div className="col-md-8">
              <input
                type="text"
                className="form-control form-control-sm"
                placeholder="Buscar por cliente, correo o plan..."
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
            </div>
            <div className="col-md-4">
              <select
                className="form-select form-select-sm"
                value={filtroEstado}
                onChange={(e) => setFiltroEstado(e.target.value)}
              >
                <option value="TODOS">Todos los estados</option>
                <option value="ACTIVA">ACTIVA</option>
                <option value="VENCIDA">VENCIDA</option>
                <option value="CANCELADA">CANCELADA</option>
                <option value="PAUSADA">PAUSADA</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      <div className="card border-0 shadow-sm">
        <div className="table-responsive">
          <table className="table table-hover align-middle mb-0 small">
            <thead className="table-light">
              <tr>
                <th className="ps-3">Cliente</th>
                <th>Plan</th>
                <th>Vigencia</th>
                <th>Box Fijo</th>
                <th>Estado</th>
                <th className="text-end pe-3">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {cargando ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    Cargando suscripciones...
                  </td>
                </tr>
              ) : filtradas.length === 0 ? (
                <tr>
                  <td colSpan="6" className="text-center py-4 text-muted">
                    No se encontraron suscripciones.
                  </td>
                </tr>
              ) : (
                filtradas.map((s) => (
                  <tr key={`${s.numeroUsuario}-${s.codigoPlan}-${s.fechaDesde}`}>
                    <td className="ps-3">
                      <div className="fw-semibold">{s.nombreCompletoUsuario}</div>
                      <div className="text-muted">{s.mailUsuario}</div>
                    </td>
                    <td>
                      <div className="fw-semibold">{s.nombrePlan}</div>
                      {s.planSiguiente && (
                        <small className="text-primary fw-semibold">
                          Próx. ciclo: {s.planSiguiente}
                        </small>
                      )}
                    </td>
                    <td>
                      {formatearFecha(s.fechaDesde)} → {formatearFecha(s.fechaHasta)}
                    </td>
                    <td>
                      {s.codigoLugarFijo ? (
                        <span className="badge text-bg-dark">
                          {s.nombreCocheraFija || `#${s.codigoCocheraFija}`} · Box #{s.codigoLugarFijo}
                        </span>
                      ) : (
                        <span className="text-muted">-</span>
                      )}
                    </td>
                    <td>
                      <span className={`badge ${badgeEstado(s.estado)}`}>{s.estado}</span>
                    </td>
                    <td className="text-end pe-3">
                      <div className="d-inline-flex gap-1">
                        {s.estado === 'ACTIVA' && s.planSiguiente && (
                          <button
                            type="button"
                            className="btn btn-outline-primary btn-sm"
                            title="Cancelar downgrade programado"
                            onClick={() => handleCancelarDowngrade(s)}
                          >
                            Quitar cambio
                          </button>
                        )}
                        {(s.estado === 'ACTIVA' || s.estado === 'VENCIDA') && (
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-sm"
                            title="Cancelar suscripción"
                            onClick={() => handleCancelar(s)}
                          >
                            <i className="bi bi-x-circle" />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <FormModal
        abierto={modalAbierto}
        titulo="Alta / Cambio de Plan Manual"
        onCerrar={() => setModalAbierto(false)}
      >
        {errorModal && <div className="alert alert-danger py-2 small">{errorModal}</div>}
        <form onSubmit={handleGuardar}>
          <div className="mb-3">
            <label className="form-label small fw-bold">Cliente *</label>
            <select
              className="form-select"
              value={form.numeroUsuario}
              onChange={(e) => setForm({ ...form, numeroUsuario: e.target.value })}
              required
            >
              <option value="">Seleccioná un cliente...</option>
              {usuarios.map((u) => (
                <option key={u.numero} value={u.numero}>
                  {u.nombre} {u.apellido} ({u.mail})
                </option>
              ))}
            </select>
          </div>
          <div className="mb-3">
            <label className="form-label small fw-bold">Plan destino *</label>
            <select
              className="form-select"
              value={form.codigoPlan}
              onChange={(e) =>
                setForm({ ...form, codigoPlan: e.target.value, codigoCochera: '', codigoLugar: '' })
              }
              required
            >
              <option value="">Seleccioná un plan...</option>
              {planes.map((p) => (
                <option key={p.codigo} value={p.codigo}>
                  {p.nombre} {p.incluyeBoxMensual ? '(Mensualista - Box Fijo)' : ''}
                </option>
              ))}
            </select>
          </div>

          {planSeleccionado?.incluyeBoxMensual && (
            <div className="border rounded p-3 bg-light mb-3">
              {!esAdmin ? (
                <div className="text-warning-emphasis small fw-semibold">
                  <i className="bi bi-info-circle me-1" />
                  Los planes mensualistas con box físico solo pueden ser asignados por un ADMIN o el ENCARGADO de la cochera.
                </div>
              ) : (
                <>
                  <div className="small fw-bold text-primary mb-2">
                    Asignación de Box Fijo (Mensualista)
                  </div>
                  <div className="mb-2">
                    <label className="form-label small fw-bold">Cochera *</label>
                    <select
                      className="form-select form-select-sm"
                      value={form.codigoCochera}
                      onChange={(e) =>
                        setForm({ ...form, codigoCochera: e.target.value, codigoLugar: '' })
                      }
                      required
                    >
                      <option value="">Seleccioná cochera...</option>
                      {cocheras.map((c) => (
                        <option key={c.codigo} value={c.codigo}>
                          #{c.codigo} - {c.nombre}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label className="form-label small fw-bold">Box específico (opcional)</label>
                    <select
                      className="form-select form-select-sm"
                      value={form.codigoLugar}
                      onChange={(e) => setForm({ ...form, codigoLugar: e.target.value })}
                    >
                      <option value="">Asignar primer box libre</option>
                      {lugaresDeCochera.map((l) => (
                        <option key={l.codigo} value={l.codigo}>
                          Box #{l.codigo} · Piso {l.numeroPiso} ({l.descripcion})
                        </option>
                      ))}
                    </select>
                  </div>
                </>
              )}
            </div>
          )}

          <div className="d-flex justify-content-end gap-2">
            <button type="button" className="btn btn-light" onClick={() => setModalAbierto(false)}>
              Cancelar
            </button>
            <button
              type="submit"
              className="btn btn-primary fw-semibold"
              disabled={guardando || (planSeleccionado?.incluyeBoxMensual && !esAdmin)}
            >
              {guardando ? 'Procesando...' : 'Confirmar'}
            </button>
          </div>
        </form>
      </FormModal>
    </OficinaLayout>
  );
}
