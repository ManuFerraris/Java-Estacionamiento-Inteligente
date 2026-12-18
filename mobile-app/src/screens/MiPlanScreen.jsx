import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import QRCode from 'react-native-qrcode-svg';
import { Ionicons } from '@expo/vector-icons';
import { obtenerMiPlanApi } from '../api/suscripcionesApi';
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

export default function MiPlanScreen() {
  const { usuario, logout } = useAuth();
  const [miPlan, setMiPlan] = useState(null);
  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);
  const [error, setError] = useState('');
  const [patenteSel, setPatenteSel] = useState('');
  const [qrAmpliado, setQrAmpliado] = useState(false);

  const cargarPlan = useCallback(async (esRefresh = false) => {
    if (esRefresh) setRefrescando(true);
    else setCargando(true);
    setError('');
    try {
      const data = await obtenerMiPlanApi();
      setMiPlan(data);
      const patentes = Object.keys(data?.qrsMensualistaPorPatente || {});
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
    cargarPlan(false);
  }, [cargarPlan]);

  const confirmarLogout = () => {
    Alert.alert('Cerrar sesión', '¿Querés cerrar tu sesión en este dispositivo?', [
      { text: 'Cancelar', style: 'cancel' },
      { text: 'Salir', style: 'destructive', onPress: () => logout() },
    ]);
  };

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando tu plan...</Text>
      </View>
    );
  }

  const politica = miPlan?.politicaReserva;
  const pendientes = Array.isArray(miPlan?.pagosPendientes) ? miPlan.pagosPendientes : [];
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
          onRefresh={() => cargarPlan(true)}
          colors={[COLORS.primary]}
        />
      }
    >
      {/* Perfil */}
      <View style={styles.profileCard}>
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
      </View>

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
              <Text style={styles.downgradeNote}>
                Cambio programado para el próximo ciclo: {miPlan.planSiguiente}
              </Text>
            ) : null}
          </>
        ) : (
          <Text style={styles.metaText}>
            Operás como Cliente Eventual sin suscripción activa.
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
          <View style={styles.benefitRow}>
            <Text style={styles.benefitLabel}>Cancelación +24 hs</Text>
            <Text style={styles.benefitValue}>
              {politica.reembolsoCancelacion24h ? 'Seña reembolsable' : 'Sin reembolso'}
            </Text>
          </View>
        </View>
      ) : null}

      {/* Comprobantes pendientes */}
      {pendientes.length > 0 ? (
        <View style={[styles.card, { borderColor: '#fde68a', backgroundColor: '#fffbeb' }]}>
          <Text style={styles.sectionTitle}>
            Cuotas Pendientes ({pendientes.length})
          </Text>
          {pendientes.map((p) => (
            <View key={p.id} style={styles.benefitRow}>
              <Text style={styles.benefitLabel}>
                Comprobante #{p.id} ({formatearFecha(p.fechaHoraEmision)})
              </Text>
              <Text style={[styles.benefitValue, { color: COLORS.danger }]}>${p.monto}</Text>
            </View>
          ))}
        </View>
      ) : null}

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

      {/* Cerrar sesión */}
      <Pressable style={styles.logoutBtn} onPress={confirmarLogout}>
        <Ionicons name="log-out-outline" size={18} color={COLORS.danger} />
        <Text style={styles.logoutText}>Cerrar Sesión</Text>
      </Pressable>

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
  rowBetween: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: 8,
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
  downgradeNote: {
    marginTop: 8,
    fontSize: 12,
    color: COLORS.info,
    fontWeight: '700',
  },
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
  logoutBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: COLORS.dangerSoft,
    paddingVertical: 14,
    borderRadius: 14,
    marginTop: 4,
  },
  logoutText: { color: COLORS.danger, fontWeight: '800', fontSize: 15 },
});
