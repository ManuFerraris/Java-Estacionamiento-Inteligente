import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Linking,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import * as WebBrowser from 'expo-web-browser';
import QRCode from 'react-native-qrcode-svg';
import { Ionicons } from '@expo/vector-icons';
import {
  cambiarPlanApi,
  cancelarDowngradeApi,
  obtenerMiPlanApi,
  obtenerPlanesDisponiblesApi,
  pagarSuscripcionPendienteApi,
} from '../api/suscripcionesApi';
import QrPassModal from '../components/QrPassModal';
import { useAuth } from '../context/AuthContext';
import { COLORS } from '../theme/colors';

function formatearFecha(isoStr) {
  if (!isoStr) return '-';
  const dt = new Date(isoStr);
  if (Number.isNaN(dt.getTime())) return isoStr;
  return dt.toLocaleDateString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

function formatearPrecio(valor) {
  if (valor == null) return 'Consultar';
  const num = Number(valor);
  if (Number.isNaN(num)) return `$${valor}`;
  return `$${num.toLocaleString('es-AR', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

async function abrirCheckoutSeguro(url) {
  if (typeof url !== 'string' || !url.startsWith('https://')) {
    throw new Error('No se recibió un enlace seguro de Mercado Pago.');
  }
  try {
    await WebBrowser.openBrowserAsync(url);
  } catch {
    await Linking.openURL(url);
  }
}

export default function MiPlanScreen({ navigation }) {
  const { usuario } = useAuth();
  const [miPlan, setMiPlan] = useState(null);
  const [planes, setPlanes] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);
  const [error, setError] = useState('');

  const [pagandoId, setPagandoId] = useState(null);
  const [cambiandoPlanCodigo, setCambiandoPlanCodigo] = useState(null);
  const [cancelandoDowngrade, setCancelandoDowngrade] = useState(false);

  const [patenteSel, setPatenteSel] = useState('');
  const [qrAmpliado, setQrAmpliado] = useState(false);

  const cargarTodo = useCallback(async (esRefresh = false) => {
    if (esRefresh) setRefrescando(true);
    else setCargando(true);
    setError('');
    try {
      const [planData, planesData] = await Promise.all([
        obtenerMiPlanApi(),
        obtenerPlanesDisponiblesApi(),
      ]);
      setMiPlan(planData);
      setPlanes(Array.isArray(planesData) ? planesData : []);

      const patentes = Object.keys(planData?.qrsMensualistaPorPatente || {});
      if (patentes.length > 0) {
        setPatenteSel((prev) => (prev && patentes.includes(prev) ? prev : patentes[0]));
      }
    } catch (err) {
      setError(err.message || 'No se pudo cargar tu suscripción.');
    } finally {
      setCargando(false);
      setRefrescando(false);
    }
  }, []);

  useEffect(() => {
    cargarTodo(false);
  }, [cargarTodo]);

  const precioPlanActual = useMemo(() => {
    if (!miPlan?.tieneSuscripcionActiva || miPlan.codigoPlan == null) return null;
    const planObj = planes.find((p) => Number(p.codigo) === Number(miPlan.codigoPlan));
    return planObj?.precioVigente != null ? Number(planObj.precioVigente) : null;
  }, [miPlan, planes]);

  const handlePagarPendiente = async (idPagoSuscripcion) => {
    setPagandoId(idPagoSuscripcion);
    try {
      const res = await pagarSuscripcionPendienteApi(idPagoSuscripcion);
      await abrirCheckoutSeguro(res?.urlCheckout);
      await cargarTodo(true);
    } catch (err) {
      Alert.alert(
        'Error de pago',
        err.message || 'No se pudo iniciar el pago de tu comprobante de suscripción.'
      );
    } finally {
      setPagandoId(null);
    }
  };

  const confirmarCambioPlan = (plan, etiquetaAccion, detalleConfirmacion) => {
    Alert.alert(
      `${etiquetaAccion}: ${plan.nombre}`,
      `Tarifa vigente: ${formatearPrecio(plan.precioVigente)} / mes.\n\n${detalleConfirmacion}`,
      [
        { text: 'Cancelar', style: 'cancel' },
        {
          text: 'Confirmar',
          onPress: async () => {
            setCambiandoPlanCodigo(plan.codigo);
            try {
              const res = await cambiarPlanApi(plan.codigo);
              const mensaje = res?.resultado?.mensaje || 'Operación procesada correctamente.';

              if (typeof res?.urlCheckout === 'string' && res.urlCheckout.startsWith('https://')) {
                await abrirCheckoutSeguro(res.urlCheckout);
                await cargarTodo(true);
              } else {
                await cargarTodo(true);
                Alert.alert('Plan actualizado', mensaje);
              }
            } catch (err) {
              Alert.alert(
                'No se pudo procesar',
                err.message || 'Ocurrió un error al solicitar el cambio de plan.'
              );
            } finally {
              setCambiandoPlanCodigo(null);
            }
          },
        },
      ]
    );
  };

  const confirmarCancelarDowngrade = () => {
    Alert.alert(
      'Cancelar cambio programado',
      `¿Querés cancelar el cambio programado al plan ${miPlan?.planSiguiente}? Mantendrás tu plan actual en el próximo ciclo.`,
      [
        { text: 'No', style: 'cancel' },
        {
          text: 'Sí, cancelar',
          style: 'destructive',
          onPress: async () => {
            setCancelandoDowngrade(true);
            try {
              const res = await cancelarDowngradeApi();
              await cargarTodo(true);
              Alert.alert(
                'Cambio cancelado',
                res?.mensaje || 'Se canceló el cambio programado correctamente.'
              );
            } catch (err) {
              Alert.alert(
                'Error',
                err.message || 'No se pudo cancelar el cambio programado.'
              );
            } finally {
              setCancelandoDowngrade(false);
            }
          },
        },
      ]
    );
  };

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando tu plan y beneficios...</Text>
      </View>
    );
  }

  const politica = miPlan?.politicaReserva;
  const pendientes = Array.isArray(miPlan?.pagosPendientes) ? miPlan.pagosPendientes : [];
  const tienePendientes = pendientes.length > 0;
  const qrs = miPlan?.qrsMensualistaPorPatente || {};
  const patentes = Object.keys(qrs);
  const qrActual = patenteSel ? qrs[patenteSel] : '';
  const esMensualistaConBox =
    Boolean(miPlan?.tieneSuscripcionActiva) &&
    Boolean(miPlan?.incluyeBoxMensual) &&
    miPlan?.codigoCocheraFija != null &&
    miPlan?.codigoLugarFijo != null;

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={
        <RefreshControl
          refreshing={refrescando}
          onRefresh={() => cargarTodo(true)}
          colors={[COLORS.primary]}
        />
      }
    >
      {/* Perfil (acceso rápido a editar perfil) */}
      <Pressable style={styles.profileCard} onPress={() => navigation.navigate('Perfil')}>
        <View style={styles.avatar}>
          <Ionicons name="person" size={26} color={COLORS.gold} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.profileName}>
            {usuario?.nombre} {usuario?.apellido}
          </Text>
          <Text style={styles.profileSub}>
            @{usuario?.nombreUsuario} · {usuario?.mail}
          </Text>
        </View>
        <Ionicons name="chevron-forward" size={20} color="rgba(255,255,255,0.75)" />
      </Pressable>

      {error ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorText}>{error}</Text>
        </View>
      ) : null}

      {/* Plan vigente */}
      <View style={styles.card}>
        <View style={styles.rowBetween}>
          <Text style={styles.sectionTitle}>Suscripción Actual</Text>
          <View
            style={[
              styles.badge,
              miPlan?.tieneSuscripcionActiva ? styles.badgeOk : styles.badgeMuted,
            ]}
          >
            <Text
              style={[
                styles.badgeText,
                miPlan?.tieneSuscripcionActiva ? styles.badgeTextOk : styles.badgeTextMuted,
              ]}
            >
              {miPlan?.tieneSuscripcionActiva ? miPlan.estado || 'ACTIVA' : 'EVENTUAL'}
            </Text>
          </View>
        </View>

        {miPlan?.tieneSuscripcionActiva ? (
          <>
            <Text style={styles.planName}>{miPlan.nombrePlan}</Text>
            <Text style={styles.metaText}>
              Vigencia: {formatearFecha(miPlan.fechaDesde)} al {formatearFecha(miPlan.fechaHasta)}
            </Text>
            {miPlan.planSiguiente ? (
              <View style={styles.downgradeBox}>
                <Text style={styles.downgradeNote}>
                  Cambio programado para el próximo ciclo: {miPlan.planSiguiente}
                </Text>
                <Pressable
                  style={[styles.cancelDowngradeBtn, cancelandoDowngrade && styles.btnDisabled]}
                  disabled={cancelandoDowngrade}
                  onPress={confirmarCancelarDowngrade}
                >
                  <Text style={styles.cancelDowngradeText}>
                    {cancelandoDowngrade ? 'Cancelando...' : 'Cancelar cambio'}
                  </Text>
                </Pressable>
              </View>
            ) : null}
          </>
        ) : (
          <Text style={styles.metaText}>
            Operás como Cliente Eventual sin suscripción activa. Elegí un plan debajo para acceder a
            descuentos y mayor anticipación.
          </Text>
        )}
      </View>

      {/* Beneficios */}
      {politica ? (
        <View style={styles.card}>
          <Text style={styles.sectionTitle}>Beneficios en Reservas</Text>
          <View style={styles.benefitRow}>
            <Text style={styles.benefitLabel}>Descuento tarifario</Text>
            <Text style={styles.benefitValue}>{politica.porcentajeDescuento}%</Text>
          </View>
          <View style={styles.benefitRow}>
            <Text style={styles.benefitLabel}>Anticipación máxima</Text>
            <Text style={styles.benefitValue}>
              {politica.diasAnticipacionMax} día(s) ({politica.horasAnticipacionMax} hs)
            </Text>
          </View>
          <View style={[styles.benefitRow, { borderBottomWidth: 0 }]}>
            <Text style={styles.benefitLabel}>Cancelación +24 hs</Text>
            <Text style={styles.benefitValue}>
              {politica.reembolsoCancelacion24h ? 'Seña reembolsable' : 'Sin reembolso'}
            </Text>
          </View>
        </View>
      ) : null}

      {/* Comprobantes pendientes con botón Pagar ahora */}
      {tienePendientes ? (
        <View style={[styles.card, styles.pendingCard]}>
          <View style={styles.pendingHeader}>
            <Ionicons name="receipt-outline" size={20} color={COLORS.warning} />
            <Text style={styles.pendingTitle}>
              Pagos de Suscripción Pendientes ({pendientes.length})
            </Text>
          </View>
          {pendientes.map((p) => (
            <View key={p.id} style={styles.pendingItem}>
              <View style={{ flex: 1 }}>
                <Text style={styles.pendingLabel}>Comprobante #{p.id}</Text>
                <Text style={styles.pendingSub}>
                  Emitido: {formatearFecha(p.fechaHoraEmision)} ·{' '}
                  <Text style={styles.pendingAmount}>{formatearPrecio(p.monto)}</Text>
                </Text>
              </View>
              <Pressable
                style={[styles.payNowBtn, pagandoId === p.id && styles.btnDisabled]}
                disabled={pagandoId === p.id}
                onPress={() => handlePagarPendiente(p.id)}
              >
                {pagandoId === p.id ? (
                  <ActivityIndicator size="small" color={COLORS.text} />
                ) : (
                  <Text style={styles.payNowText}>Pagar ahora</Text>
                )}
              </Pressable>
            </View>
          ))}
        </View>
      ) : null}

      {/* Catálogo de Planes Disponibles */}
      <View style={styles.card}>
        <Text style={styles.sectionTitle}>Planes Disponibles</Text>
        {tienePendientes ? (
          <Text style={styles.pendingHint}>
            Aboná tus comprobantes pendientes antes de solicitar un cambio de plan.
          </Text>
        ) : null}

        {planes.length === 0 ? (
          <Text style={styles.metaText}>No hay planes disponibles en este momento.</Text>
        ) : (
          <View style={styles.planesList}>
            {planes.map((plan) => {
              const esPlanActual =
                Boolean(miPlan?.tieneSuscripcionActiva) &&
                Number(miPlan.codigoPlan) === Number(plan.codigo);
              const precioNum = plan.precioVigente != null ? Number(plan.precioVigente) : null;

              let etiquetaBoton = 'Contratar';
              let estiloBoton = styles.planBtnPrimary;
              let textoBotonEstilo = styles.planBtnTextLight;
              let detalleConfirm =
                'Se activará el ciclo mensual y se abrirá Mercado Pago para completar el pago.';

              if (miPlan?.tieneSuscripcionActiva && !esPlanActual) {
                if (precioPlanActual != null && precioNum != null) {
                  if (precioNum > precioPlanActual) {
                    etiquetaBoton = 'Mejorar plan';
                    estiloBoton = styles.planBtnSuccess;
                    textoBotonEstilo = styles.planBtnTextLight;
                    detalleConfirm =
                      'El upgrade se aplica de inmediato con cobro prorrateado por los días restantes del ciclo actual vía Mercado Pago.';
                  } else if (precioNum < precioPlanActual) {
                    etiquetaBoton = 'Cambiar al próximo ciclo';
                    estiloBoton = styles.planBtnOutline;
                    textoBotonEstilo = styles.planBtnTextPrimary;
                    detalleConfirm =
                      'Mantendrás tu plan actual hasta el vencimiento del ciclo y el nuevo plan se activará automáticamente en la próxima renovación (sin cargos ahora).';
                  } else {
                    etiquetaBoton = 'Cambiar plan';
                    estiloBoton = styles.planBtnOutline;
                    textoBotonEstilo = styles.planBtnTextPrimary;
                    detalleConfirm =
                      'El cambio lateral de igual tarifa se aplica de inmediato conservando tu vencimiento actual sin cargos adicionales.';
                  }
                }
              }

              const procesandoEste = cambiandoPlanCodigo === plan.codigo;

              return (
                <View
                  key={plan.codigo}
                  style={[styles.planItemCard, esPlanActual && styles.planItemActual]}
                >
                  <View style={styles.rowBetween}>
                    <Text style={styles.planItemTitle}>{plan.nombre}</Text>
                    {esPlanActual ? (
                      <View style={styles.badgeCurrent}>
                        <Text style={styles.badgeCurrentText}>Plan Actual</Text>
                      </View>
                    ) : plan.incluyeBoxMensual ? (
                      <View style={styles.badgeMensual}>
                        <Text style={styles.badgeMensualText}>Mensualista</Text>
                      </View>
                    ) : null}
                  </View>

                  <Text style={styles.planPrice}>
                    {formatearPrecio(plan.precioVigente)}
                    {plan.precioVigente != null ? (
                      <Text style={styles.planPriceUnit}> / mes</Text>
                    ) : null}
                  </Text>

                  {plan.detalle ? <Text style={styles.planDetail}>{plan.detalle}</Text> : null}

                  <View style={styles.planTagsRow}>
                    <View style={styles.planTag}>
                      <Text style={styles.planTagText}>{plan.porcentajeDescuento}% desc.</Text>
                    </View>
                    <View style={styles.planTag}>
                      <Text style={styles.planTagText}>{plan.diasAnticipacionMax} días ant.</Text>
                    </View>
                    <View style={styles.planTag}>
                      <Text style={styles.planTagText}>
                        {plan.reembolsoCancelacion24h ? 'Reemb. +24h' : 'Sin reemb.'}
                      </Text>
                    </View>
                  </View>

                  {plan.incluyeBoxMensual ? (
                    <View style={styles.presencialBox}>
                      <Ionicons name="business-outline" size={15} color={COLORS.primary} />
                      <Text style={styles.presencialText}>
                        Alta presencial: acercate a la cochera para asignar tu box fijo.
                      </Text>
                    </View>
                  ) : esPlanActual ? (
                    <View style={styles.currentPlanBtn}>
                      <Text style={styles.currentPlanBtnText}>Tu plan vigente</Text>
                    </View>
                  ) : !plan.disponibleAutogestion ? (
                    <View style={styles.currentPlanBtn}>
                      <Text style={styles.currentPlanBtnText}>Sin precio configurado</Text>
                    </View>
                  ) : (
                    <Pressable
                      style={[
                        styles.planActionBtn,
                        estiloBoton,
                        (tienePendientes || cambiandoPlanCodigo != null || pagandoId != null) &&
                          styles.btnDisabled,
                      ]}
                      disabled={tienePendientes || cambiandoPlanCodigo != null || pagandoId != null}
                      onPress={() => confirmarCambioPlan(plan, etiquetaBoton, detalleConfirm)}
                    >
                      {procesandoEste ? (
                        <ActivityIndicator
                          size="small"
                          color={
                            estiloBoton === styles.planBtnOutline ? COLORS.primary : '#ffffff'
                          }
                        />
                      ) : (
                        <Text style={[styles.planBtnTextBase, textoBotonEstilo]}>
                          {etiquetaBoton}
                        </Text>
                      )}
                    </Pressable>
                  )}
                </View>
              );
            })}
          </View>
        )}
      </View>

      {/* Pase QR Mensualista */}
      {esMensualistaConBox ? (
        <View style={styles.card}>
          <Text style={styles.sectionTitle}>Pase QR Mensualista</Text>
          <Text style={styles.metaText}>
            {miPlan.nombreCocheraFija} · Box #{miPlan.codigoLugarFijo}
          </Text>

          {patentes.length > 0 ? (
            <>
              <View style={styles.chipsRow}>
                {patentes.map((pat) => {
                  const sel = pat === patenteSel;
                  return (
                    <Pressable
                      key={pat}
                      style={[styles.chip, sel && styles.chipSelected]}
                      onPress={() => setPatenteSel(pat)}
                    >
                      <Text style={[styles.chipText, sel && styles.chipTextSelected]}>{pat}</Text>
                    </Pressable>
                  );
                })}
              </View>

              <View style={styles.qrBox}>
                <QRCode
                  value={qrActual}
                  size={195}
                  backgroundColor="#ffffff"
                  color="#000000"
                  ecl="M"
                />
              </View>

              <Pressable style={styles.expandBtn} onPress={() => setQrAmpliado(true)}>
                <Ionicons name="expand-outline" size={16} color="#ffffff" />
                <Text style={styles.expandBtnText}>Ampliar Pase para Barrera</Text>
              </Pressable>
            </>
          ) : (
            <Text style={styles.metaText}>
              Registrá un vehículo en la pestaña Vehículos para emitir tu Pase QR Mensualista.
            </Text>
          )}
        </View>
      ) : null}

      <QrPassModal
        visible={qrAmpliado}
        onClose={() => setQrAmpliado(false)}
        titulo={`Pase Mensualista · ${patenteSel}`}
        subtitulo={`${miPlan?.nombreCocheraFija || ''} · Box #${miPlan?.codigoLugarFijo || '-'}`}
        codigoQr={qrActual}
      />
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: COLORS.background },
  content: { padding: 14, gap: 12, paddingBottom: 32 },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 10 },
  profileCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    backgroundColor: COLORS.primary,
    borderRadius: 16,
    padding: 16,
  },
  avatar: {
    width: 48,
    height: 48,
    borderRadius: 14,
    backgroundColor: 'rgba(255,255,255,0.16)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  profileName: { color: '#ffffff', fontSize: 17, fontWeight: '800' },
  profileSub: { color: 'rgba(255,255,255,0.78)', fontSize: 12, marginTop: 2 },
  errorBox: { backgroundColor: COLORS.dangerSoft, padding: 12, borderRadius: 10 },
  errorText: { color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  pendingCard: {
    borderColor: '#fde68a',
    backgroundColor: '#fffbeb',
    gap: 10,
  },
  pendingHeader: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  pendingTitle: { fontSize: 15, fontWeight: '800', color: COLORS.text },
  pendingItem: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    backgroundColor: '#ffffff',
    padding: 12,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  pendingLabel: { fontSize: 13, fontWeight: '800', color: COLORS.text },
  pendingSub: { fontSize: 12, color: COLORS.textSecondary, marginTop: 2 },
  pendingAmount: { fontWeight: '800', color: COLORS.danger },
  payNowBtn: {
    backgroundColor: COLORS.gold,
    paddingHorizontal: 14,
    paddingVertical: 9,
    borderRadius: 10,
  },
  payNowText: { color: COLORS.text, fontWeight: '800', fontSize: 13 },
  pendingHint: {
    fontSize: 12,
    color: COLORS.warning,
    fontWeight: '700',
    marginBottom: 10,
  },
  rowBetween: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 8,
    gap: 8,
  },
  sectionTitle: { fontSize: 15, fontWeight: '800', color: COLORS.text, marginBottom: 8 },
  badge: { paddingHorizontal: 10, paddingVertical: 3, borderRadius: 999 },
  badgeOk: { backgroundColor: COLORS.successSoft },
  badgeMuted: { backgroundColor: COLORS.background },
  badgeText: { fontSize: 11, fontWeight: '800' },
  badgeTextOk: { color: COLORS.success },
  badgeTextMuted: { color: COLORS.textSecondary },
  planName: { fontSize: 20, fontWeight: '800', color: COLORS.primary, marginBottom: 4 },
  metaText: { fontSize: 13, color: COLORS.textSecondary, lineHeight: 19 },
  downgradeBox: {
    marginTop: 10,
    backgroundColor: COLORS.infoSoft,
    padding: 12,
    borderRadius: 12,
    gap: 8,
  },
  downgradeNote: { fontSize: 12, color: COLORS.primary, fontWeight: '700' },
  cancelDowngradeBtn: {
    alignSelf: 'flex-start',
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: COLORS.primary,
    backgroundColor: '#ffffff',
  },
  cancelDowngradeText: { fontSize: 12, fontWeight: '700', color: COLORS.primary },
  benefitRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingVertical: 8,
    borderBottomWidth: 1,
    borderBottomColor: COLORS.border,
  },
  benefitLabel: { fontSize: 13, color: COLORS.textSecondary },
  benefitValue: { fontSize: 13, fontWeight: '800', color: COLORS.text },
  planesList: { gap: 12 },
  planItemCard: {
    backgroundColor: COLORS.background,
    borderRadius: 14,
    padding: 14,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  planItemActual: {
    borderColor: COLORS.primary,
    borderWidth: 2,
    backgroundColor: '#eff6ff',
  },
  planItemTitle: { fontSize: 16, fontWeight: '800', color: COLORS.text, flex: 1 },
  badgeCurrent: {
    backgroundColor: COLORS.primary,
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: 999,
  },
  badgeCurrentText: { color: '#ffffff', fontSize: 11, fontWeight: '700' },
  badgeMensual: {
    backgroundColor: '#1e293b',
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: 999,
  },
  badgeMensualText: { color: '#ffffff', fontSize: 11, fontWeight: '700' },
  planPrice: { fontSize: 19, fontWeight: '800', color: COLORS.primary, marginBottom: 4 },
  planPriceUnit: { fontSize: 12, fontWeight: '600', color: COLORS.textMuted },
  planDetail: { fontSize: 13, color: COLORS.textSecondary, marginBottom: 10, lineHeight: 18 },
  planTagsRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 6, marginBottom: 12 },
  planTag: {
    backgroundColor: COLORS.surface,
    borderWidth: 1,
    borderColor: COLORS.border,
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
  },
  planTagText: { fontSize: 11, fontWeight: '700', color: COLORS.textSecondary },
  presencialBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: COLORS.surface,
    padding: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  presencialText: { flex: 1, fontSize: 12, color: COLORS.textSecondary },
  currentPlanBtn: {
    paddingVertical: 10,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: COLORS.border,
    backgroundColor: COLORS.surface,
    alignItems: 'center',
  },
  currentPlanBtnText: { fontSize: 13, fontWeight: '700', color: COLORS.textMuted },
  planActionBtn: {
    paddingVertical: 12,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  planBtnPrimary: { backgroundColor: COLORS.primary },
  planBtnSuccess: { backgroundColor: COLORS.success },
  planBtnOutline: {
    backgroundColor: '#ffffff',
    borderWidth: 1.5,
    borderColor: COLORS.primary,
  },
  planBtnTextBase: { fontSize: 14, fontWeight: '800' },
  planBtnTextLight: { color: '#ffffff' },
  planBtnTextPrimary: { color: COLORS.primary },
  chipsRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 12, marginBottom: 14 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 6,
    borderRadius: 999,
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  chipSelected: { backgroundColor: COLORS.primary, borderColor: COLORS.primary },
  chipText: { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary },
  chipTextSelected: { color: '#ffffff' },
  qrBox: {
    alignItems: 'center',
    padding: 14,
    backgroundColor: '#ffffff',
    borderRadius: 14,
    borderWidth: 1,
    borderColor: COLORS.border,
    marginBottom: 12,
  },
  expandBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: COLORS.primary,
    paddingVertical: 12,
    borderRadius: 10,
  },
  expandBtnText: { color: '#ffffff', fontWeight: '700', fontSize: 14 },
  btnDisabled: { opacity: 0.5 },
});
