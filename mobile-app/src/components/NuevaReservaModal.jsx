import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Linking,
  Modal,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import * as WebBrowser from 'expo-web-browser';
import { Ionicons } from '@expo/vector-icons';
import { consultarDisponibilidadApi, obtenerCocherasApi } from '../api/cocherasApi';
import { crearReservaApi } from '../api/reservasApi';
import { obtenerMiPlanApi } from '../api/suscripcionesApi';
import { obtenerVehiculosApi } from '../api/vehiculosApi';
import { COLORS } from '../theme/colors';

const HORAS_EN_PUNTO = Array.from({ length: 24 }, (_, h) => String(h).padStart(2, '0'));
const DIAS_SEMANA = ['Dom', 'Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb'];

function formatearFechaInput(date) {
  const yyyy = date.getFullYear();
  const mm = String(date.getMonth() + 1).padStart(2, '0');
  const dd = String(date.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

function generarOpcionesDias(cantidadDias) {
  const total = Math.max(2, Math.min(35, cantidadDias + 1));
  const hoy = new Date();
  hoy.setHours(0, 0, 0, 0);
  const lista = [];
  for (let i = 0; i < total; i += 1) {
    const d = new Date(hoy.getTime());
    d.setDate(hoy.getDate() + i);
    const iso = formatearFechaInput(d);
    const ddmm = `${String(d.getDate()).padStart(2, '0')}/${String(d.getMonth() + 1).padStart(2, '0')}`;
    const etiqueta =
      i === 0 ? `Hoy ${ddmm}` : i === 1 ? `Mañana ${ddmm}` : `${DIAS_SEMANA[d.getDay()]} ${ddmm}`;
    lista.push({ iso, etiqueta });
  }
  return lista;
}

function construirIsoHoraEnPunto(dia, hora) {
  if (!dia || hora === '') return '';
  return `${dia}T${hora}:00:00`;
}

function sumarHorasEnPunto(dia, hora, horasASumar) {
  if (!dia || hora === '') return { dia: '', hora: '00' };
  const [y, m, d] = dia.split('-').map(Number);
  const dt = new Date(y, m - 1, d, Number(hora), 0, 0, 0);
  dt.setHours(dt.getHours() + horasASumar);
  return {
    dia: formatearFechaInput(dt),
    hora: String(dt.getHours()).padStart(2, '0'),
  };
}

function obtenerHorasFijasModalidad(descripcion) {
  const norm = (descripcion || '').toLowerCase();
  if (norm.includes('media')) return 12;
  if (norm.includes('completa') || norm.includes('24')) return 24;
  return null;
}

export default function NuevaReservaModal({
  visible,
  onClose,
  onReservaCreada,
  onIrAVehiculos,
  cocheraInicialId = null,
}) {
  const [cocheras, setCocheras] = useState([]);
  const [vehiculos, setVehiculos] = useState([]);
  const [politica, setPolitica] = useState(null);
  const [cargandoDatos, setCargandoDatos] = useState(true);
  const [errorCarga, setErrorCarga] = useState('');

  const [patente, setPatente] = useState('');
  const [idCochera, setIdCochera] = useState(null);
  const [idTipoEstadia, setIdTipoEstadia] = useState(null);
  const [diaDesde, setDiaDesde] = useState('');
  const [horaDesde, setHoraDesde] = useState('10');
  const [diaHasta, setDiaHasta] = useState('');
  const [horaHasta, setHoraHasta] = useState('12');

  const [disponibilidad, setDisponibilidad] = useState({
    cargando: false,
    habilitado: true,
    disponibles: 0,
    valido: false,
    mensaje: '',
  });
  const [enviando, setEnviando] = useState(false);
  const [errorEnvio, setErrorEnvio] = useState('');

  const inicializarFechas = useCallback(() => {
    const inicio = new Date();
    inicio.setMinutes(0, 0, 0);
    inicio.setHours(inicio.getHours() + 1);
    const fin = new Date(inicio.getTime());
    fin.setHours(fin.getHours() + 2);

    setDiaDesde(formatearFechaInput(inicio));
    setHoraDesde(String(inicio.getHours()).padStart(2, '0'));
    setDiaHasta(formatearFechaInput(fin));
    setHoraHasta(String(fin.getHours()).padStart(2, '0'));
  }, []);

  const cargarDatosIniciales = useCallback(async () => {
    setCargandoDatos(true);
    setErrorCarga('');
    setErrorEnvio('');
    inicializarFechas();

    try {
      const [cocherasData, vehiculosData, planData] = await Promise.all([
        obtenerCocherasApi(),
        obtenerVehiculosApi({ incluirTipos: false }),
        obtenerMiPlanApi(),
      ]);

      const listaCocheras = Array.isArray(cocherasData) ? cocherasData : [];
      const listaVehiculos = Array.isArray(vehiculosData) ? vehiculosData : [];
      const pol = planData?.politicaReserva || null;

      setCocheras(listaCocheras);
      setVehiculos(listaVehiculos);
      setPolitica(pol);

      setPatente(listaVehiculos.length > 0 ? listaVehiculos[0].patente : '');

      if (listaCocheras.length > 0) {
        const encontrada =
          cocheraInicialId != null
            ? listaCocheras.find((c) => Number(c.codigo) === Number(cocheraInicialId))
            : null;
        const cocheraObj = encontrada || listaCocheras[0];
        setIdCochera(cocheraObj.codigo);

        const modalidades = (cocheraObj.cuposPorModalidad || []).filter((m) => m.cupo > 0);
        setIdTipoEstadia(modalidades.length > 0 ? modalidades[0].numeroTipoEstadia : null);
      } else {
        setIdCochera(null);
        setIdTipoEstadia(null);
      }
    } catch (err) {
      setErrorCarga(err.message || 'No se pudieron cargar los datos para reservar.');
    } finally {
      setCargandoDatos(false);
    }
  }, [cocheraInicialId, inicializarFechas]);

  useEffect(() => {
    if (visible) {
      cargarDatosIniciales();
    }
  }, [visible, cargarDatosIniciales]);

  const cocheraActual = useMemo(
    () => cocheras.find((c) => Number(c.codigo) === Number(idCochera)) || null,
    [cocheras, idCochera]
  );

  const modalidadesHabilitadas = useMemo(
    () => (cocheraActual?.cuposPorModalidad || []).filter((m) => m.cupo > 0),
    [cocheraActual]
  );

  const modalidadActual = useMemo(
    () =>
      modalidadesHabilitadas.find((m) => Number(m.numeroTipoEstadia) === Number(idTipoEstadia)) ||
      null,
    [modalidadesHabilitadas, idTipoEstadia]
  );

  const horasFijas = obtenerHorasFijasModalidad(modalidadActual?.descripcionTipoEstadia);

  const opcionesDiasIngreso = useMemo(
    () => generarOpcionesDias(politica?.diasAnticipacionMax || 2),
    [politica]
  );

  const opcionesDiasSalida = useMemo(
    () => generarOpcionesDias((politica?.diasAnticipacionMax || 2) + 2),
    [politica]
  );

  const handleSeleccionarCochera = (codigoCochera) => {
    setIdCochera(codigoCochera);
    const obj = cocheras.find((c) => Number(c.codigo) === Number(codigoCochera));
    const hab = (obj?.cuposPorModalidad || []).filter((m) => m.cupo > 0);
    setIdTipoEstadia(hab.length > 0 ? hab[0].numeroTipoEstadia : null);
  };

  // Auto-cálculo de salida (+12h / +24h) para Media Estadía o Estadía Completa
  useEffect(() => {
    if (!visible || !diaDesde || horaDesde === '') return;
    if (horasFijas) {
      const fin = sumarHorasEnPunto(diaDesde, horaDesde, horasFijas);
      setDiaHasta(fin.dia);
      setHoraHasta(fin.hora);
    }
  }, [visible, horasFijas, diaDesde, horaDesde]);

  const fechaDesdeIso = construirIsoHoraEnPunto(diaDesde, horaDesde);
  const fechaHastaIso = construirIsoHoraEnPunto(diaHasta, horaHasta);

  // Consulta automática de disponibilidad en tiempo real
  useEffect(() => {
    if (!visible || cargandoDatos || !idCochera || !idTipoEstadia || !fechaDesdeIso || !fechaHastaIso) {
      return;
    }

    const dtDesde = new Date(fechaDesdeIso);
    const dtHasta = new Date(fechaHastaIso);

    if (dtDesde.getTime() < Date.now() - 5 * 60 * 1000) {
      setDisponibilidad({
        cargando: false,
        habilitado: true,
        disponibles: 0,
        valido: false,
        mensaje: 'El horario de ingreso debe ser igual o posterior a la hora actual.',
      });
      return;
    }

    const diffHorasEstadia = (dtHasta.getTime() - dtDesde.getTime()) / (1000 * 60 * 60);
    if (diffHorasEstadia < 1) {
      setDisponibilidad({
        cargando: false,
        habilitado: true,
        disponibles: 0,
        valido: false,
        mensaje: 'La salida debe ser al menos 1 hora posterior al ingreso.',
      });
      return;
    }

    if (politica?.horasAnticipacionMax) {
      const diffAnticipacionHoras = (dtDesde.getTime() - Date.now()) / (1000 * 60 * 60);
      if (diffAnticipacionHoras > politica.horasAnticipacionMax) {
        setDisponibilidad({
          cargando: false,
          habilitado: true,
          disponibles: 0,
          valido: false,
          mensaje: `Tu plan permite reservar con hasta ${politica.diasAnticipacionMax} día(s) (${politica.horasAnticipacionMax} hs) de anticipación.`,
        });
        return;
      }
    }

    let cancelado = false;
    setDisponibilidad((prev) => ({ ...prev, cargando: true }));

    consultarDisponibilidadApi({
      idCochera,
      idTipoEstadia,
      fechaDesde: fechaDesdeIso,
      fechaHasta: fechaHastaIso,
    })
      .then((res) => {
        if (cancelado) return;
        const habilitado = Boolean(res?.habilitado);
        const disponibles = Number(res?.disponibles ?? 0);
        if (!habilitado) {
          setDisponibilidad({
            cargando: false,
            habilitado: false,
            disponibles: 0,
            valido: false,
            mensaje: 'Esta modalidad no está habilitada en la cochera seleccionada.',
          });
        } else if (disponibles > 0) {
          setDisponibilidad({
            cargando: false,
            habilitado: true,
            disponibles,
            valido: true,
            mensaje: `¡Hay ${disponibles} lugar(es) disponible(s) para este horario!`,
          });
        } else {
          setDisponibilidad({
            cargando: false,
            habilitado: true,
            disponibles: 0,
            valido: false,
            mensaje: 'Sin cupo disponible para esta cochera, modalidad y horario.',
          });
        }
      })
      .catch((err) => {
        if (cancelado) return;
        setDisponibilidad({
          cargando: false,
          habilitado: true,
          disponibles: 0,
          valido: false,
          mensaje: err.message || 'No se pudo consultar la disponibilidad.',
        });
      });

    return () => {
      cancelado = true;
    };
  }, [visible, cargandoDatos, idCochera, idTipoEstadia, fechaDesdeIso, fechaHastaIso, politica]);

  const handleConfirmar = async () => {
    setErrorEnvio('');
    if (!patente || !idCochera || !idTipoEstadia) {
      setErrorEnvio('Completá vehículo, cochera y modalidad antes de confirmar.');
      return;
    }

    setEnviando(true);
    try {
      const resultado = await crearReservaApi({
        patente,
        idCochera,
        idTipoEstadia,
        fechaDesde: fechaDesdeIso,
        fechaHasta: fechaHastaIso,
      });

      if (resultado?.bonificada) {
        onClose();
        await onReservaCreada();
        Alert.alert(
          '¡Reserva Confirmada!',
          'Beneficio Premium aplicado (100% bonificado). Tu Pase QR firmado ya está disponible en Mis Reservas.'
        );
        return;
      }

      const url = resultado?.urlCheckout;
      if (typeof url === 'string' && url.startsWith('https://')) {
        onClose();
        try {
          await WebBrowser.openBrowserAsync(url);
        } catch {
          await Linking.openURL(url);
        }
        await onReservaCreada();
      } else {
        onClose();
        await onReservaCreada();
        Alert.alert('Reserva creada', 'Tu reserva fue registrada correctamente.');
      }
    } catch (err) {
      setErrorEnvio(err.message || 'No se pudo confirmar la reserva.');
    } finally {
      setEnviando(false);
    }
  };

  return (
    <Modal visible={visible} animationType="slide" onRequestClose={onClose}>
      <View style={styles.root}>
        <View style={styles.header}>
          <View style={styles.headerTitleRow}>
            <Ionicons name="calendar-outline" size={22} color={COLORS.gold} />
            <Text style={styles.headerTitle}>Nueva Reserva</Text>
          </View>
          <Pressable onPress={onClose} hitSlop={12} accessibilityLabel="Cerrar">
            <Ionicons name="close" size={26} color="#ffffff" />
          </Pressable>
        </View>

        {cargandoDatos ? (
          <View style={styles.centered}>
            <ActivityIndicator size="large" color={COLORS.primary} />
            <Text style={styles.mutedText}>Cargando cocheras, vehículos y tu plan...</Text>
          </View>
        ) : errorCarga ? (
          <View style={styles.centered}>
            <Ionicons name="alert-circle-outline" size={42} color={COLORS.danger} />
            <Text style={styles.errorCenterText}>{errorCarga}</Text>
            <Pressable style={styles.retryBtn} onPress={cargarDatosIniciales}>
              <Text style={styles.retryBtnText}>Reintentar</Text>
            </Pressable>
          </View>
        ) : vehiculos.length === 0 ? (
          <View style={styles.centered}>
            <Ionicons name="car-outline" size={50} color={COLORS.warning} />
            <Text style={styles.emptyTitle}>Necesitás registrar un vehículo</Text>
            <Text style={styles.emptySub}>
              Para generar una reserva primero cargá al menos una patente en tu cuenta.
            </Text>
            <Pressable
              style={styles.goVehiclesBtn}
              onPress={() => {
                onClose();
                if (onIrAVehiculos) onIrAVehiculos();
              }}
            >
              <Ionicons name="car-sport" size={18} color="#ffffff" />
              <Text style={styles.goVehiclesText}>Ir a Mis Vehículos</Text>
            </Pressable>
          </View>
        ) : (
          <ScrollView contentContainerStyle={styles.scrollContent}>
            {/* Política de beneficios */}
            {politica ? (
              <View style={styles.policyBanner}>
                <Text style={styles.policyTitle}>
                  {politica.tieneSuscripcionActiva
                    ? `Plan Activo: ${politica.nombrePlan}`
                    : 'Cliente Eventual (Sin suscripción)'}
                </Text>
                <Text style={styles.policyMeta}>
                  Descuento: {politica.porcentajeDescuento}% · Anticipación máx.:{' '}
                  {politica.diasAnticipacionMax} día(s) · Cancelación +24hs:{' '}
                  {politica.reembolsoCancelacion24h ? 'Reembolsable' : 'Sin reembolso'}
                </Text>
              </View>
            ) : null}

            {errorEnvio ? (
              <View style={styles.errorBanner}>
                <Ionicons name="alert-circle" size={18} color={COLORS.danger} />
                <Text style={styles.errorBannerText}>{errorEnvio}</Text>
              </View>
            ) : null}

            {/* 1. Vehículo */}
            <Text style={styles.sectionLabel}>1. Vehículo</Text>
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipsRow}
            >
              {vehiculos.map((v) => {
                const selected = v.patente === patente;
                return (
                  <Pressable
                    key={v.patente}
                    style={[styles.chip, selected && styles.chipSelected]}
                    onPress={() => setPatente(v.patente)}
                  >
                    <Text style={[styles.chipText, selected && styles.chipTextSelected]}>
                      {v.patente}
                      {v.tipoVehiculo ? ` (${v.tipoVehiculo})` : ''}
                    </Text>
                  </Pressable>
                );
              })}
            </ScrollView>

            {/* 2. Cochera */}
            <Text style={styles.sectionLabel}>2. Cochera</Text>
            <View style={styles.listStack}>
              {cocheras.map((c) => {
                const selected = Number(c.codigo) === Number(idCochera);
                return (
                  <Pressable
                    key={c.codigo}
                    style={[styles.optionCard, selected && styles.optionCardSelected]}
                    onPress={() => handleSeleccionarCochera(c.codigo)}
                  >
                    <View style={{ flex: 1 }}>
                      <Text style={[styles.optionTitle, selected && styles.optionTitleSelected]}>
                        {c.nombre}
                      </Text>
                      <Text style={styles.optionSub}>{c.direccion}</Text>
                    </View>
                    <Ionicons
                      name={selected ? 'radio-button-on' : 'radio-button-off'}
                      size={20}
                      color={selected ? COLORS.primary : COLORS.textMuted}
                    />
                  </Pressable>
                );
              })}
            </View>

            {/* 3. Modalidad de estadía */}
            <Text style={styles.sectionLabel}>3. Modalidad de Estadía</Text>
            {modalidadesHabilitadas.length === 0 ? (
              <View style={styles.warnBox}>
                <Text style={styles.warnText}>
                  Esta cochera no tiene modalidades eventuales con cupo habilitado.
                </Text>
              </View>
            ) : (
              <View style={styles.wrapChips}>
                {modalidadesHabilitadas.map((m) => {
                  const selected = Number(m.numeroTipoEstadia) === Number(idTipoEstadia);
                  return (
                    <Pressable
                      key={m.numeroTipoEstadia}
                      style={[styles.chip, selected && styles.chipSelected]}
                      onPress={() => setIdTipoEstadia(m.numeroTipoEstadia)}
                    >
                      <Text style={[styles.chipText, selected && styles.chipTextSelected]}>
                        {m.descripcionTipoEstadia} ({m.cupo})
                      </Text>
                    </Pressable>
                  );
                })}
              </View>
            )}

            {/* 4. Ingreso (Día + Hora en punto :00) */}
            <Text style={styles.sectionLabel}>4. Ingreso (bloques exactos :00)</Text>
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipsRow}
            >
              {opcionesDiasIngreso.map((d) => {
                const selected = d.iso === diaDesde;
                return (
                  <Pressable
                    key={d.iso}
                    style={[styles.dayPill, selected && styles.chipSelected]}
                    onPress={() => setDiaDesde(d.iso)}
                  >
                    <Text style={[styles.chipText, selected && styles.chipTextSelected]}>
                      {d.etiqueta}
                    </Text>
                  </Pressable>
                );
              })}
            </ScrollView>

            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipsRow}
            >
              {HORAS_EN_PUNTO.map((h) => {
                const selected = h === horaDesde;
                return (
                  <Pressable
                    key={`in-${h}`}
                    style={[styles.hourPill, selected && styles.chipSelected]}
                    onPress={() => setHoraDesde(h)}
                  >
                    <Text style={[styles.hourText, selected && styles.chipTextSelected]}>
                      {h}:00
                    </Text>
                  </Pressable>
                );
              })}
            </ScrollView>

            {/* 5. Salida (auto-calculada o libre en Por Hora) */}
            <Text style={styles.sectionLabel}>
              5. Salida Estimada {horasFijas ? `(automática +${horasFijas} hs)` : '(bloques :00)'}
            </Text>

            {horasFijas ? (
              <View style={styles.lockedExitBox}>
                <Ionicons name="lock-closed-outline" size={16} color={COLORS.primary} />
                <Text style={styles.lockedExitText}>
                  {diaHasta} a las {horaHasta}:00 hs (calculada automáticamente para{' '}
                  {modalidadActual?.descripcionTipoEstadia})
                </Text>
              </View>
            ) : (
              <>
                <ScrollView
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  contentContainerStyle={styles.chipsRow}
                >
                  {opcionesDiasSalida.map((d) => {
                    const selected = d.iso === diaHasta;
                    return (
                      <Pressable
                        key={`out-d-${d.iso}`}
                        style={[styles.dayPill, selected && styles.chipSelected]}
                        onPress={() => setDiaHasta(d.iso)}
                      >
                        <Text style={[styles.chipText, selected && styles.chipTextSelected]}>
                          {d.etiqueta}
                        </Text>
                      </Pressable>
                    );
                  })}
                </ScrollView>

                <ScrollView
                  horizontal
                  showsHorizontalScrollIndicator={false}
                  contentContainerStyle={styles.chipsRow}
                >
                  {HORAS_EN_PUNTO.map((h) => {
                    const selected = h === horaHasta;
                    return (
                      <Pressable
                        key={`out-h-${h}`}
                        style={[styles.hourPill, selected && styles.chipSelected]}
                        onPress={() => setHoraHasta(h)}
                      >
                        <Text style={[styles.hourText, selected && styles.chipTextSelected]}>
                          {h}:00
                        </Text>
                      </Pressable>
                    );
                  })}
                </ScrollView>
              </>
            )}

            {/* Indicador de disponibilidad en tiempo real */}
            <View
              style={[
                styles.dispBanner,
                disponibilidad.cargando
                  ? styles.dispLoading
                  : disponibilidad.valido
                    ? styles.dispOk
                    : styles.dispWarn,
              ]}
            >
              {disponibilidad.cargando ? (
                <>
                  <ActivityIndicator size="small" color={COLORS.primary} />
                  <Text style={styles.dispText}>Consultando disponibilidad en tiempo real...</Text>
                </>
              ) : (
                <>
                  <Ionicons
                    name={disponibilidad.valido ? 'checkmark-circle' : 'information-circle'}
                    size={20}
                    color={disponibilidad.valido ? COLORS.success : COLORS.warning}
                  />
                  <Text
                    style={[
                      styles.dispText,
                      { color: disponibilidad.valido ? COLORS.success : COLORS.warning },
                    ]}
                  >
                    {disponibilidad.mensaje || 'Seleccioná horario para verificar cupo.'}
                  </Text>
                </>
              )}
            </View>

            {/* Botón Confirmar */}
            <Pressable
              style={[
                styles.confirmBtn,
                (enviando ||
                  disponibilidad.cargando ||
                  !disponibilidad.valido ||
                  modalidadesHabilitadas.length === 0) &&
                  styles.btnDisabled,
              ]}
              disabled={
                enviando ||
                disponibilidad.cargando ||
                !disponibilidad.valido ||
                modalidadesHabilitadas.length === 0
              }
              onPress={handleConfirmar}
            >
              {enviando ? (
                <ActivityIndicator color="#ffffff" />
              ) : (
                <>
                  <Ionicons name="checkmark-done" size={20} color="#ffffff" />
                  <Text style={styles.confirmBtnText}>Confirmar Reserva</Text>
                </>
              )}
            </Pressable>
          </ScrollView>
        )}
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1, backgroundColor: COLORS.background },
  header: {
    backgroundColor: COLORS.primary,
    paddingTop: 48,
    paddingBottom: 14,
    paddingHorizontal: 18,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  headerTitleRow: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  headerTitle: { color: '#ffffff', fontSize: 18, fontWeight: '800' },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 28 },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 12, textAlign: 'center' },
  errorCenterText: {
    color: COLORS.danger,
    fontSize: 14,
    fontWeight: '600',
    textAlign: 'center',
    marginTop: 12,
    marginBottom: 16,
  },
  retryBtn: {
    backgroundColor: COLORS.primary,
    paddingHorizontal: 20,
    paddingVertical: 10,
    borderRadius: 10,
  },
  retryBtnText: { color: '#ffffff', fontWeight: '700' },
  emptyTitle: { fontSize: 18, fontWeight: '800', color: COLORS.text, marginTop: 12 },
  emptySub: {
    fontSize: 13,
    color: COLORS.textSecondary,
    textAlign: 'center',
    marginTop: 6,
    marginBottom: 20,
  },
  goVehiclesBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.success,
    paddingHorizontal: 20,
    paddingVertical: 12,
    borderRadius: 12,
  },
  goVehiclesText: { color: '#ffffff', fontWeight: '700', fontSize: 15 },
  scrollContent: { padding: 16, paddingBottom: 40 },
  policyBanner: {
    backgroundColor: COLORS.infoSoft,
    borderRadius: 12,
    padding: 12,
    marginBottom: 14,
  },
  policyTitle: { fontSize: 13, fontWeight: '800', color: COLORS.primary },
  policyMeta: { fontSize: 12, color: COLORS.textSecondary, marginTop: 3, lineHeight: 17 },
  errorBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.dangerSoft,
    padding: 12,
    borderRadius: 10,
    marginBottom: 12,
  },
  errorBannerText: { flex: 1, color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  sectionLabel: {
    fontSize: 13,
    fontWeight: '800',
    color: COLORS.text,
    marginTop: 12,
    marginBottom: 8,
  },
  chipsRow: { gap: 8, paddingBottom: 6 },
  wrapChips: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  chip: {
    paddingHorizontal: 13,
    paddingVertical: 8,
    borderRadius: 999,
    backgroundColor: COLORS.surface,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  dayPill: {
    paddingHorizontal: 13,
    paddingVertical: 8,
    borderRadius: 10,
    backgroundColor: COLORS.surface,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  hourPill: {
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 10,
    backgroundColor: COLORS.surface,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  chipSelected: { backgroundColor: COLORS.primary, borderColor: COLORS.primary },
  chipText: { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary },
  hourText: { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary },
  chipTextSelected: { color: '#ffffff' },
  listStack: { gap: 8 },
  optionCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    backgroundColor: COLORS.surface,
    padding: 12,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  optionCardSelected: {
    borderColor: COLORS.primary,
    backgroundColor: '#eff6ff',
  },
  optionTitle: { fontSize: 14, fontWeight: '700', color: COLORS.text },
  optionTitleSelected: { color: COLORS.primary },
  optionSub: { fontSize: 12, color: COLORS.textMuted, marginTop: 2 },
  warnBox: { backgroundColor: COLORS.warningSoft, padding: 10, borderRadius: 10 },
  warnText: { color: COLORS.warning, fontSize: 12, fontWeight: '700' },
  lockedExitBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.surface,
    borderWidth: 1,
    borderColor: COLORS.border,
    padding: 12,
    borderRadius: 12,
  },
  lockedExitText: { flex: 1, fontSize: 13, color: COLORS.textSecondary, fontWeight: '600' },
  dispBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    padding: 13,
    borderRadius: 12,
    marginTop: 18,
    marginBottom: 14,
  },
  dispLoading: { backgroundColor: COLORS.surface, borderWidth: 1, borderColor: COLORS.border },
  dispOk: { backgroundColor: COLORS.successSoft },
  dispWarn: { backgroundColor: COLORS.warningSoft },
  dispText: { flex: 1, fontSize: 13, fontWeight: '700', color: COLORS.textSecondary },
  confirmBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: COLORS.primary,
    paddingVertical: 15,
    borderRadius: 14,
  },
  btnDisabled: { opacity: 0.5 },
  confirmBtnText: { color: '#ffffff', fontSize: 16, fontWeight: '800' },
});
