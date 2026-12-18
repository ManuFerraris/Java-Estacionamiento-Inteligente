import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Pressable,
  RefreshControl,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import {
  eliminarVehiculoApi,
  obtenerVehiculosApi,
  registrarVehiculoApi,
} from '../api/vehiculosApi';
import { COLORS } from '../theme/colors';

const PATENTE_REGEX = /^[A-Z0-9]{6,8}$/;

export default function MisVehiculosScreen() {
  const [vehiculos, setVehiculos] = useState([]);
  const [tiposVehiculo, setTiposVehiculo] = useState([]);
  const [cargando, setCargando] = useState(true);
  const [refrescando, setRefrescando] = useState(false);

  const [patente, setPatente] = useState('');
  const [descripcion, setDescripcion] = useState('');
  const [idTipoVehiculo, setIdTipoVehiculo] = useState(null);
  const [guardando, setGuardando] = useState(false);
  const [errorForm, setErrorForm] = useState('');

  const cargarDatos = useCallback(async (esRefresh = false) => {
    if (esRefresh) setRefrescando(true);
    else setCargando(true);
    try {
      const data = await obtenerVehiculosApi({ incluirTipos: true });
      const lista = Array.isArray(data?.vehiculos) ? data.vehiculos : [];
      const tipos = Array.isArray(data?.tiposVehiculo) ? data.tiposVehiculo : [];
      setVehiculos(lista);
      setTiposVehiculo(tipos);
      if (tipos.length > 0) {
        setIdTipoVehiculo((prev) => prev ?? tipos[0].numero);
      }
    } catch (err) {
      Alert.alert('Error', err.message || 'No se pudo cargar tu flota.');
    } finally {
      setCargando(false);
      setRefrescando(false);
    }
  }, []);

  useEffect(() => {
    cargarDatos(false);
  }, [cargarDatos]);

  const handleAgregar = async () => {
    setErrorForm('');
    const pat = patente.trim().toUpperCase();
    if (!PATENTE_REGEX.test(pat)) {
      setErrorForm('La patente debe tener 6 a 8 caracteres alfanuméricos sin espacios (ej. AB123CD).');
      return;
    }
    if (descripcion.trim().length > 100) {
      setErrorForm('La descripción no puede superar los 100 caracteres.');
      return;
    }
    if (!idTipoVehiculo) {
      setErrorForm('Seleccioná el tipo de vehículo.');
      return;
    }

    setGuardando(true);
    try {
      await registrarVehiculoApi({
        patente: pat,
        descripcion: descripcion.trim(),
        idTipoVehiculo,
      });
      setPatente('');
      setDescripcion('');
      await cargarDatos(true);
    } catch (err) {
      setErrorForm(err.message || 'No se pudo registrar el vehículo.');
    } finally {
      setGuardando(false);
    }
  };

  const confirmarEliminacion = (pat) => {
    Alert.alert('Eliminar vehículo', `¿Seguro que querés eliminar la patente ${pat}?`, [
      { text: 'Cancelar', style: 'cancel' },
      {
        text: 'Eliminar',
        style: 'destructive',
        onPress: async () => {
          try {
            await eliminarVehiculoApi(pat);
            await cargarDatos(true);
          } catch (err) {
            Alert.alert(
              'No se pudo eliminar',
              err.message || 'Verificá si el vehículo tiene reservas asociadas.'
            );
          }
        },
      },
    ]);
  };

  if (cargando) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={COLORS.primary} />
        <Text style={styles.mutedText}>Cargando tu flota...</Text>
      </View>
    );
  }

  return (
    <FlatList
      style={styles.container}
      contentContainerStyle={styles.content}
      data={vehiculos}
      keyExtractor={(item) => item.patente}
      refreshControl={
        <RefreshControl
          refreshing={refrescando}
          onRefresh={() => cargarDatos(true)}
          colors={[COLORS.primary]}
        />
      }
      ListHeaderComponent={
        <View style={styles.formCard}>
          <Text style={styles.formTitle}>Agregar Vehículo</Text>

          {errorForm ? (
            <View style={styles.errorBox}>
              <Text style={styles.errorText}>{errorForm}</Text>
            </View>
          ) : null}

          <Text style={styles.label}>Patente</Text>
          <TextInput
            style={styles.input}
            placeholder="Ej. AB123CD"
            placeholderTextColor={COLORS.textMuted}
            autoCapitalize="characters"
            maxLength={8}
            value={patente}
            onChangeText={(v) => setPatente(v.toUpperCase().replace(/\s+/g, ''))}
          />

          <Text style={styles.label}>Categoría</Text>
          <View style={styles.chipsRow}>
            {tiposVehiculo.map((tv) => {
              const selected = tv.numero === idTipoVehiculo;
              return (
                <Pressable
                  key={tv.numero}
                  style={[styles.chip, selected && styles.chipSelected]}
                  onPress={() => setIdTipoVehiculo(tv.numero)}
                >
                  <Text style={[styles.chipText, selected && styles.chipTextSelected]}>
                    {tv.nombre}
                  </Text>
                </Pressable>
              );
            })}
          </View>

          <Text style={styles.label}>Descripción (opcional)</Text>
          <TextInput
            style={styles.input}
            placeholder="Ej. Fiat Cronos Gris"
            placeholderTextColor={COLORS.textMuted}
            maxLength={100}
            value={descripcion}
            onChangeText={setDescripcion}
          />

          <Pressable
            style={[styles.addBtn, guardando && styles.btnDisabled]}
            onPress={handleAgregar}
            disabled={guardando}
          >
            {guardando ? (
              <ActivityIndicator color="#ffffff" />
            ) : (
              <Text style={styles.addBtnText}>Registrar Patente</Text>
            )}
          </Pressable>
        </View>
      }
      ListEmptyComponent={
        <View style={styles.emptyBox}>
          <Ionicons name="car-outline" size={40} color={COLORS.textMuted} />
          <Text style={styles.mutedText}>Todavía no tenés vehículos registrados.</Text>
        </View>
      }
      renderItem={({ item }) => (
        <View style={styles.vehCard}>
          <View style={{ flex: 1 }}>
            <Text style={styles.patenteBadge}>{item.patente}</Text>
            <Text style={styles.vehMeta}>
              {item.tipoVehiculo || `Tipo #${item.idTipoVehiculo}`}
              {item.descripcion ? ` · ${item.descripcion}` : ''}
            </Text>
          </View>
          <Pressable
            style={styles.deleteBtn}
            onPress={() => confirmarEliminacion(item.patente)}
            accessibilityLabel={`Eliminar ${item.patente}`}
          >
            <Ionicons name="trash-outline" size={20} color={COLORS.danger} />
          </Pressable>
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: COLORS.background },
  content: { padding: 14, gap: 10 },
  centered: { flex: 1, alignItems: 'center', justifyContent: 'center' },
  mutedText: { color: COLORS.textMuted, fontSize: 14, marginTop: 10 },
  formCard: {
    backgroundColor: COLORS.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: COLORS.border,
    marginBottom: 6,
  },
  formTitle: { fontSize: 16, fontWeight: '800', color: COLORS.text, marginBottom: 12 },
  errorBox: {
    backgroundColor: COLORS.dangerSoft,
    padding: 10,
    borderRadius: 10,
    marginBottom: 10,
  },
  errorText: { color: COLORS.danger, fontSize: 12, fontWeight: '600' },
  label: { fontSize: 12, fontWeight: '700', color: COLORS.textSecondary, marginBottom: 5 },
  input: {
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 15,
    color: COLORS.text,
    marginBottom: 12,
  },
  chipsRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginBottom: 12 },
  chip: {
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 999,
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  chipSelected: { backgroundColor: COLORS.primary, borderColor: COLORS.primary },
  chipText: { fontSize: 13, fontWeight: '600', color: COLORS.textSecondary },
  chipTextSelected: { color: '#ffffff' },
  addBtn: {
    backgroundColor: COLORS.success,
    paddingVertical: 12,
    borderRadius: 10,
    alignItems: 'center',
  },
  btnDisabled: { opacity: 0.65 },
  addBtnText: { color: '#ffffff', fontWeight: '700', fontSize: 15 },
  emptyBox: { alignItems: 'center', paddingVertical: 36 },
  vehCard: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.surface,
    borderRadius: 14,
    padding: 14,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  patenteBadge: { fontSize: 17, fontWeight: '800', color: COLORS.text, letterSpacing: 1 },
  vehMeta: { fontSize: 13, color: COLORS.textSecondary, marginTop: 2 },
  deleteBtn: {
    padding: 10,
    borderRadius: 10,
    backgroundColor: COLORS.dangerSoft,
  },
});
