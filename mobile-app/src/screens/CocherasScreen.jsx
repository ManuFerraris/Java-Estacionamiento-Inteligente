import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { obtenerCocherasApi } from '../api/cocherasApi';
import { COLORS } from '../theme/colors';

export default function CocherasScreen({ navigation }) {
  const [cocheras, setCocheras] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);
  const [error, setError] = useState('');
  const [busqueda, setBusqueda] = useState('');

  const cargarCocheras = useCallback(async (esRefresh = false) => {
    if (esRefresh) {
      setRefrescando(true);
    } else {
      setCargando(true);
    }
    setError('');
    try {
      const data = await obtenerCocherasApi();
      setCocheras(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.message || 'No se pudieron cargar las cocheras activas.');
    } finally {
      setCargando(false);
      setRefrescando(false);
    }
  }, []);

  useEffect(() => {
    cargarCocheras(false);
  }, [cargarCocheras]);

  const filtradas = useMemo(() => {
    const q = busqueda.trim().toLowerCase();
    if (!q) return cocheras;
    return cocheras.filter(
      (c) =>
        (c.nombre && c.nombre.toLowerCase().includes(q)) ||
        (c.direccion && c.direccion.toLowerCase().includes(q)) ||
        (c.descripcion && c.descripcion.toLowerCase().includes(q))
    );
  }, [cocheras, busqueda]);

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando red de cocheras...</Text>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.searchBar}>
        <Ionicons name="search" size={18} color={COLORS.textMuted} />
        <TextInput
          style={styles.searchInput}
          placeholder="Buscar por nombre o dirección..."
          placeholderTextColor={COLORS.textMuted}
          value={busqueda}
          onChangeText={setBusqueda}
        />
      </View>

      {error ? (
        <View style={styles.errorBox}>
          <Text style={styles.errorText}>{error}</Text>
        </View>
      ) : null}

      <FlatList
        data={filtradas}
        keyExtractor={(item) => String(item.codigo)}
        contentContainerStyle={styles.listContent}
        refreshControl={
          <RefreshControl
            refreshing={refrescando}
            onRefresh={() => cargarCocheras(true)}
            colors={[COLORS.primary]}
          />
        }
        ListEmptyComponent={
          <View style={styles.emptyBox}>
            <Ionicons name="business-outline" size={40} color={COLORS.textMuted} />
            <Text style={styles.mutedText}>No se encontraron cocheras activas.</Text>
          </View>
        }
        renderItem={({ item }) => {
          const cupos = Array.isArray(item.cuposPorModalidad) ? item.cuposPorModalidad : [];
          return (
            <View style={styles.card}>
              <View style={styles.cardHeader}>
                <Text style={styles.cardTitle}>{item.nombre}</Text>
                <View style={styles.badgeActive}>
                  <Text style={styles.badgeActiveText}>Activa</Text>
                </View>
              </View>

              <View style={styles.infoRow}>
                <Ionicons name="location-outline" size={15} color={COLORS.accent} />
                <Text style={styles.addressText}>{item.direccion}</Text>
              </View>

              {item.descripcion ? <Text style={styles.descText}>{item.descripcion}</Text> : null}

              <View style={styles.statsRow}>
                <View style={styles.statChip}>
                  <Text style={styles.statChipText}>{item.lugaresActivos} boxes activos</Text>
                </View>
                {item.cupoMensualistas > 0 ? (
                  <View style={styles.statChipMuted}>
                    <Text style={styles.statChipMutedText}>
                      {item.cupoMensualistas} mensualistas
                    </Text>
                  </View>
                ) : null}
              </View>

              {cupos.length > 0 ? (
                <View style={styles.cuposBox}>
                  <Text style={styles.cuposLabel}>CUPOS POR MODALIDAD</Text>
                  {cupos.map((c) => (
                    <View key={c.numeroTipoEstadia} style={styles.cupoRow}>
                      <Text style={styles.cupoName}>{c.descripcionTipoEstadia}</Text>
                      <View
                        style={[
                          styles.cupoBadge,
                          c.cupo > 0 ? styles.cupoBadgeOn : styles.cupoBadgeOff,
                        ]}
                      >
                        <Text style={styles.cupoBadgeText}>
                          {c.cupo > 0 ? `${c.cupo} cupos` : 'No hab.'}
                        </Text>
                      </View>
                    </View>
                  ))}
                </View>
              ) : null}

              {cupos.some((c) => c.cupo > 0) ? (
                <Pressable
                  style={styles.reservarAquiBtn}
                  onPress={() =>
                    navigation.navigate('Reservas', {
                      abrirNuevaReserva: true,
                      cocheraPreseleccionadaId: item.codigo,
                      ts: Date.now(),
                    })
                  }
                >
                  <Ionicons name="calendar-outline" size={16} color="#ffffff" />
                  <Text style={styles.reservarAquiText}>Reservar en esta cochera</Text>
                </Pressable>
              ) : null}
            </View>
          );
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: COLORS.background },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24 },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 10 },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.surface,
    margin: 14,
    marginBottom: 8,
    paddingHorizontal: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  searchInput: { flex: 1, paddingVertical: 11, fontSize: 14, color: COLORS.text },
  errorBox: {
    backgroundColor: COLORS.dangerSoft,
    marginHorizontal: 14,
    marginBottom: 8,
    padding: 12,
    borderRadius: 10,
  },
  errorText: { color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  listContent: { padding: 14, paddingTop: 6, gap: 12 },
  emptyBox: { alignItems: 'center', paddingVertical: 48 },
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
    alignItems: 'center',
    gap: 8,
    marginBottom: 6,
  },
  cardTitle: { flex: 1, fontSize: 17, fontWeight: '800', color: COLORS.text },
  badgeActive: {
    backgroundColor: COLORS.successSoft,
    paddingHorizontal: 10,
    paddingVertical: 3,
    borderRadius: 999,
  },
  badgeActiveText: { color: COLORS.success, fontSize: 12, fontWeight: '700' },
  infoRow: { flexDirection: 'row', alignItems: 'center', gap: 5, marginBottom: 6 },
  addressText: { color: COLORS.textSecondary, fontSize: 13 },
  descText: { color: COLORS.textMuted, fontSize: 13, marginBottom: 10 },
  statsRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 12 },
  statChip: {
    backgroundColor: COLORS.infoSoft,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 8,
  },
  statChipText: { color: COLORS.info, fontSize: 12, fontWeight: '700' },
  statChipMuted: {
    backgroundColor: COLORS.background,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 8,
  },
  statChipMutedText: { color: COLORS.textSecondary, fontSize: 12, fontWeight: '600' },
  cuposBox: { borderTopWidth: 1, borderTopColor: COLORS.border, paddingTop: 10, gap: 6 },
  cuposLabel: { fontSize: 11, fontWeight: '800', color: COLORS.textMuted, letterSpacing: 0.5 },
  cupoRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: COLORS.background,
    paddingHorizontal: 10,
    paddingVertical: 7,
    borderRadius: 8,
  },
  cupoName: { fontSize: 13, fontWeight: '600', color: COLORS.text },
  cupoBadge: { paddingHorizontal: 8, paddingVertical: 3, borderRadius: 6 },
  cupoBadgeOn: { backgroundColor: COLORS.primary },
  cupoBadgeOff: { backgroundColor: COLORS.textMuted },
  cupoBadgeText: { color: '#ffffff', fontSize: 11, fontWeight: '700' },
  reservarAquiBtn: {
    marginTop: 12,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    backgroundColor: COLORS.primary,
    paddingVertical: 11,
    borderRadius: 10,
  },
  reservarAquiText: { color: '#ffffff', fontSize: 13, fontWeight: '700' },
});
