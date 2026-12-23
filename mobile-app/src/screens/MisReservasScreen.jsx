import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Linking,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import * as WebBrowser from 'expo-web-browser';
import { Ionicons } from '@expo/vector-icons';
import {
  cancelarReservaApi,
  obtenerReservasApi,
  pagarPendienteApi,
} from '../api/reservasApi';
import NuevaReservaModal from '../components/NuevaReservaModal';
import QrPassModal from '../components/QrPassModal';
import { COLORS } from '../theme/colors';

function formatearFechaHora(isoStr) {
  if (!isoStr) return '-';
  const dt = new Date(isoStr);
  if (Number.isNaN(dt.getTime())) return isoStr;
  return dt.toLocaleString('es-AR', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function estiloEstado(estado) {
  switch (estado) {
    case 'PENDIENTE':
      return { bg: COLORS.warningSoft, fg: COLORS.warning };
    case 'EN_CURSO':
      return { bg: COLORS.infoSoft, fg: COLORS.info };
    case 'SALIDA_PARCIAL':
      return { bg: '#ede9fe', fg: '#6d28d9' };
    case 'FINALIZADA':
      return { bg: COLORS.successSoft, fg: COLORS.success };
    case 'CANCELADA':
    case 'NO_PRESENTADO':
      return { bg: COLORS.dangerSoft, fg: COLORS.danger };
    default:
      return { bg: COLORS.background, fg: COLORS.textSecondary };
  }
}

export default function MisReservasScreen({ navigation, route }) {
  const [reservas, setReservas] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);
  const [error, setError] = useState('');
  const [pagandoId, setPagandoId] = useState(null);
  const [cancelandoKey, setCancelandoKey] = useState(null);
  const [modalNuevaAbierto, setModalNuevaAbierto] = useState(false);
  const [cocheraPreseleccionadaId, setCocheraPreseleccionadaId] = useState(null);
  const [qrModal, setQrModal] = useState({
    visible: false,
    codigoQr: '',
    titulo: '',
    subtitulo: '',
  });

  const cargarReservas = useCallback(async (esRefresh = false) => {
    if (esRefresh) {
      setRefrescando(true);
    } else {
      setCargando(true);
    }
    setError('');
    try {
      const data = await obtenerReservasApi();
      setReservas(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron obtener tus reservas.');
    } finally {
      setCargando(false);
      setRefrescando(false);
    }
  }, []);

  useEffect(() => {
    cargarReservas(false);
  }, [cargarReservas]);

  // Si llegamos desde CocherasScreen con una cochera preseleccionada o tras crear una reserva
  useEffect(() => {
    if (route?.params?.abrirNuevaReserva) {
      setCocheraPreseleccionadaId(route.params.cocheraPreseleccionadaId ?? null);
      setModalNuevaAbierto(true);
      navigation.setParams({ abrirNuevaReserva: false });
    } else if (route?.params?.refrescar) {
      cargarReservas(true);
      navigation.setParams({ refrescar: false });
    }
  }, [
    route?.params?.abrirNuevaReserva,
    route?.params?.cocheraPreseleccionadaId,
    route?.params?.refrescar,
    route?.params?.ts,
    navigation,
    cargarReservas,
  ]);

  const pagosPendientes = useMemo(() => {
    const items = [];
    for (const r of reservas) {
      if (
        r.estado === 'CANCELADA' ||
        r.estado === 'FINALIZADA' ||
        r.estado === 'NO_PRESENTADO'
      ) {
        continue;
      }
      if (r.estadoPagoSenia === 'PENDIENTE' && r.idPagoSenia) {
        items.push({
          key: `senia-${r.idPagoSenia}`,
          idPago: r.idPagoSenia,
          etiqueta: 'Seña Pendiente',
          patente: r.patente,
          cochera: r.nombreCochera || `Cochera #${r.codigoCochera}`,
          monto: r.montoSenia,
        });
      }
      if (r.estadoPagoSaldo === 'PENDIENTE' && r.idPagoSaldo) {
        items.push({
          key: `saldo-${r.idPagoSaldo}`,
          idPago: r.idPagoSaldo,
          etiqueta: 'Pago Saldo',
          patente: r.patente,
          cochera: r.nombreCochera || `Cochera #${r.codigoCochera}`,
          monto: r.montoSaldo,
        });
      }
    }
    return items;
  }, [reservas]);

  const handlePagarPendiente = async (idPago) => {
    setPagandoId(idPago);
    try {
      const res = await pagarPendienteApi(idPago);
      const url = res?.urlCheckout;
      if (typeof url !== 'string' || !url.startsWith('https://')) {
        throw new Error('No se recibió un enlace seguro de Mercado Pago.');
      }
      try {
        await WebBrowser.openBrowserAsync(url);
      } catch {
        await Linking.openURL(url);
      }
      await cargarReservas(true);
    } catch (err) {
      Alert.alert('Error de pago', err.message || 'No se pudo iniciar el pago pendiente.');
    } finally {
      setPagandoId(null);
    }
  };

  const confirmarCancelacion = (r) => {
    Alert.alert(
      'Cancelar reserva',
      `¿Confirmás cancelar la reserva de ${r.patente} (${formatearFechaHora(r.fechaDesde)})?`,
      [
        { text: 'No', style: 'cancel' },
        {
          text: 'Sí, cancelar',
          style: 'destructive',
          onPress: async () => {
            const key = `${r.patente}|${r.idTipoEstadia}|${r.fechaDesde}`;
            setCancelandoKey(key);
            try {
              const res = await cancelarReservaApi({
                patente: r.patente,
                idTipoEstadia: r.idTipoEstadia,
                fechaDesde: r.fechaDesde,
              });
              Alert.alert(
                res?.seniaReembolsable ? 'Seña Reembolsable' : 'Reserva Cancelada',
                res?.mensaje || 'Tu reserva fue cancelada correctamente.'
              );
              await cargarReservas(true);
            } catch (err) {
              Alert.alert('No se pudo cancelar', err.message || 'Error al cancelar la reserva.');
            } finally {
              setCancelandoKey(null);
            }
          },
        },
      ]
    );
  };

  const abrirQr = (r) => {
    setQrModal({
      visible: true,
      codigoQr: r.codigoQrFirmado,
      titulo: `Pase QR · ${r.patente}`,
      subtitulo: `${r.nombreCochera || 'Cochera'} · Box #${r.codigoLugar || '-'}\nIngreso: ${formatearFechaHora(r.fechaDesde)}`,
    });
  };

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando tus reservas...</Text>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      {error ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorText}>{error}</Text>
        </View>
      ) : null}

      <FlatList
        data={reservas}
        keyExtractor={(r) => `${r.patente}|${r.idTipoEstadia}|${r.fechaDesde}`}
        contentContainerStyle={styles.listContent}
        refreshControl={
          <RefreshControl
            refreshing={refrescando}
            onRefresh={() => cargarReservas(true)}
            colors={[COLORS.primary]}
          />
        }
        ListHeaderComponent={
          <View style={styles.headerActionsWrapper}>
            <Pressable
              style={styles.newReserveBtn}
              onPress={() => {
                setCocheraPreseleccionadaId(null);
                setModalNuevaAbierto(true);
              }}
            >
              <Ionicons name="add-circle" size={20} color={COLORS.text} />
              <Text style={styles.newReserveBtnText}>+ Nueva Reserva</Text>
            </Pressable>

            {pagosPendientes.length > 0 ? (
              <View style={styles.pendingSection}>
                <View style={styles.pendingHeader}>
                  <Ionicons name="wallet-outline" size={20} color={COLORS.warning} />
                  <Text style={styles.pendingTitle}>
                    Pagos Pendientes ({pagosPendientes.length})
                  </Text>
                </View>
                {pagosPendientes.map((p) => (
                  <View key={p.key} style={styles.pendingItem}>
                    <View style={{ flex: 1 }}>
                      <Text style={styles.pendingTag}>
                        {p.etiqueta} · {p.patente}
                      </Text>
                      <Text style={styles.pendingSub}>
                        {p.cochera} · <Text style={styles.pendingAmount}>${p.monto}</Text>
                      </Text>
                    </View>
                    <Pressable
                      style={[styles.payBtn, pagandoId === p.idPago && styles.btnDisabled]}
                      disabled={pagandoId === p.idPago}
                      onPress={() => handlePagarPendiente(p.idPago)}
                    >
                      {pagandoId === p.idPago ? (
                        <ActivityIndicator size="small" color={COLORS.text} />
                      ) : (
                        <Text style={styles.payBtnText}>Pagar</Text>
                      )}
                    </Pressable>
                  </View>
                ))}
              </View>
            ) : null}
          </View>
        }
        ListEmptyComponent={
          <View style={styles.emptyBox}>
            <Ionicons name="calendar-outline" size={44} color={COLORS.textMuted} />
            <Text style={styles.mutedText}>Aún no tenés reservas registradas.</Text>
          </View>
        }
        renderItem={({ item: r }) => {
          const est = estiloEstado(r.estado);
          const rowKey = `${r.patente}|${r.idTipoEstadia}|${r.fechaDesde}`;
          return (
            <View style={styles.card}>
              <View style={styles.cardHeader}>
                <View>
                  <Text style={styles.patenteText}>{r.patente}</Text>
                  <Text style={styles.cocheraText}>
                    {r.nombreCochera || `Cochera #${r.codigoCochera}`}
                    {r.codigoLugar ? ` · Box #${r.codigoLugar}` : ''}
                  </Text>
                </View>
                <View style={[styles.estadoBadge, { backgroundColor: est.bg }]}>
                  <Text style={[styles.estadoText, { color: est.fg }]}>{r.estado}</Text>
                </View>
              </View>

              <View style={styles.datesBox}>
                <Text style={styles.dateLine}>
                  <Text style={styles.dateLabel}>Ingreso: </Text>
                  {formatearFechaHora(r.fechaDesde)}
                </Text>
                <Text style={styles.dateLine}>
                  <Text style={styles.dateLabel}>Salida est.: </Text>
                  {formatearFechaHora(r.fechaHastaTentativa)}
                </Text>
                <Text style={styles.modalidadLine}>{r.tipoEstadia}</Text>
              </View>

              <View style={styles.pagosRow}>
                {r.montoSenia != null ? (
                  <Text style={styles.pagoLine}>
                    Seña: <Text style={styles.bold}>${r.montoSenia}</Text> ({r.estadoPagoSenia})
                  </Text>
                ) : null}
                {r.montoSaldo != null ? (
                  <Text style={styles.pagoLine}>
                    Saldo: <Text style={styles.bold}>${r.montoSaldo}</Text> ({r.estadoPagoSaldo})
                  </Text>
                ) : null}
              </View>

              <View style={styles.actionsRow}>
                {r.codigoQrFirmado ? (
                  <Pressable style={styles.qrBtn} onPress={() => abrirQr(r)}>
                    <Ionicons name="qr-code" size={16} color="#ffffff" />
                    <Text style={styles.qrBtnText}>Mostrar Pase QR</Text>
                  </Pressable>
                ) : null}

                {r.estado === 'PENDIENTE' ? (
                  <Pressable
                    style={[styles.cancelBtn, cancelandoKey === rowKey && styles.btnDisabled]}
                    disabled={cancelandoKey === rowKey}
                    onPress={() => confirmarCancelacion(r)}
                  >
                    {cancelandoKey === rowKey ? (
                      <ActivityIndicator size="small" color={COLORS.danger} />
                    ) : (
                      <Text style={styles.cancelBtnText}>Cancelar</Text>
                    )}
                  </Pressable>
                ) : null}
              </View>
            </View>
          );
        }}
      />

      <QrPassModal
        visible={qrModal.visible}
        onClose={() => setQrModal((prev) => ({ ...prev, visible: false }))}
        titulo={qrModal.titulo}
        subtitulo={qrModal.subtitulo}
        codigoQr={qrModal.codigoQr}
      />

      <NuevaReservaModal
        visible={modalNuevaAbierto}
        onClose={() => setModalNuevaAbierto(false)}
        onReservaCreada={() => cargarReservas(true)}
        onIrAVehiculos={() => navigation.navigate('Vehiculos')}
        cocheraInicialId={cocheraPreseleccionadaId}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: COLORS.background },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24 },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 10 },
  errorBox: {
    backgroundColor: COLORS.dangerSoft,
    margin: 14,
    marginBottom: 0,
    padding: 12,
    borderRadius: 10,
  },
  errorText: { color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  listContent: { padding: 14, gap: 12 },
  headerActionsWrapper: { gap: 12, marginBottom: 4 },
  newReserveBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: COLORS.gold,
    paddingVertical: 14,
    borderRadius: 14,
  },
  newReserveBtnText: {
    color: COLORS.text,
    fontSize: 16,
    fontWeight: '800',
  },
  emptyBox: { alignItems: 'center', paddingVertical: 54 },
  pendingSection: {
    backgroundColor: '#fffbeb',
    borderRadius: 16,
    padding: 14,
    borderWidth: 1,
    borderColor: '#fde68a',
    marginBottom: 4,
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
  pendingTag: { fontSize: 13, fontWeight: '800', color: COLORS.text },
  pendingSub: { fontSize: 12, color: COLORS.textSecondary, marginTop: 2 },
  pendingAmount: { fontWeight: '800', color: COLORS.text },
  payBtn: {
    backgroundColor: COLORS.gold,
    paddingHorizontal: 14,
    paddingVertical: 9,
    borderRadius: 10,
  },
  payBtnText: { color: COLORS.text, fontWeight: '800', fontSize: 13 },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  cardHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
    marginBottom: 10,
  },
  patenteText: { fontSize: 18, fontWeight: '800', color: COLORS.text, letterSpacing: 1 },
  cocheraText: { fontSize: 13, color: COLORS.textSecondary, marginTop: 2 },
  estadoBadge: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: 999 },
  estadoText: { fontSize: 11, fontWeight: '800' },
  datesBox: {
    backgroundColor: COLORS.background,
    borderRadius: 10,
    padding: 10,
    marginBottom: 10,
    gap: 3,
  },
  dateLine: { fontSize: 13, color: COLORS.text },
  dateLabel: { fontWeight: '700', color: COLORS.textSecondary },
  modalidadLine: { fontSize: 12, color: COLORS.accent, fontWeight: '700', marginTop: 2 },
  pagosRow: { marginBottom: 12, gap: 2 },
  pagoLine: { fontSize: 12, color: COLORS.textSecondary },
  bold: { fontWeight: '700', color: COLORS.text },
  actionsRow: { flexDirection: 'row', gap: 10 },
  qrBtn: {
    flex: 1,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    backgroundColor: COLORS.primary,
    paddingVertical: 11,
    borderRadius: 10,
  },
  qrBtnText: { color: '#ffffff', fontWeight: '700', fontSize: 14 },
  cancelBtn: {
    paddingHorizontal: 16,
    paddingVertical: 11,
    borderRadius: 10,
    borderWidth: 1,
    borderColor: COLORS.danger,
    alignItems: 'center',
    justifyContent: 'center',
  },
  cancelBtnText: { color: COLORS.danger, fontWeight: '700', fontSize: 13 },
  btnDisabled: { opacity: 0.6 },
});
