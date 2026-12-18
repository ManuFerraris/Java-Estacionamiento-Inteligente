import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useAuth } from '../context/AuthContext';
import { COLORS } from '../theme/colors';

export default function RegistroScreen({ navigation }) {
  const { registro } = useAuth();
  const [form, setForm] = useState({
    nombre: '',
    apellido: '',
    nombreUsuario: '',
    mail: '',
    direccion: '',
    numeroTelefono: '',
    contrasenia: '',
    confirmarContrasenia: '',
  });
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');

  const updateField = (key, value) => setForm((prev) => ({ ...prev, [key]: value }));

  const handleRegistro = async () => {
    setError('');
    if (
      !form.nombre.trim() ||
      !form.apellido.trim() ||
      !form.nombreUsuario.trim() ||
      !form.mail.trim() ||
      !form.direccion.trim() ||
      !form.numeroTelefono.trim()
    ) {
      setError('Completá todos los campos obligatorios.');
      return;
    }
    if (form.contrasenia.length < 8) {
      setError('La contraseña debe tener al menos 8 caracteres.');
      return;
    }
    if (form.contrasenia !== form.confirmarContrasenia) {
      setError('Las contraseñas ingresadas no coinciden.');
      return;
    }

    setEnviando(true);
    try {
      await registro({
        nombre: form.nombre.trim(),
        apellido: form.apellido.trim(),
        nombreUsuario: form.nombreUsuario.trim(),
        mail: form.mail.trim(),
        direccion: form.direccion.trim(),
        numeroTelefono: form.numeroTelefono.trim(),
        contrasenia: form.contrasenia,
      });
    } catch (err) {
      setError(err.message || 'No se pudo completar el registro.');
    } finally {
      setEnviando(false);
    }
  };

  return (
    <KeyboardAvoidingView
      style={styles.flex}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <View style={styles.card}>
          <Text style={styles.title}>Crear Cuenta Ciudadana</Text>
          <Text style={styles.subtitle}>
            Registrate para gestionar tus vehículos y operar en la red municipal.
          </Text>

          {error ? (
            <View style={styles.errorBox}>
              <Ionicons name="alert-circle" size={18} color={COLORS.danger} />
              <Text style={styles.errorText}>{error}</Text>
            </View>
          ) : null}

          <Text style={styles.label}>Nombre</Text>
          <TextInput
            style={styles.input}
            value={form.nombre}
            onChangeText={(v) => updateField('nombre', v)}
          />

          <Text style={styles.label}>Apellido</Text>
          <TextInput
            style={styles.input}
            value={form.apellido}
            onChangeText={(v) => updateField('apellido', v)}
          />

          <Text style={styles.label}>Nombre de usuario</Text>
          <TextInput
            style={styles.input}
            autoCapitalize="none"
            autoCorrect={false}
            value={form.nombreUsuario}
            onChangeText={(v) => updateField('nombreUsuario', v)}
          />

          <Text style={styles.label}>Correo electrónico</Text>
          <TextInput
            style={styles.input}
            keyboardType="email-address"
            autoCapitalize="none"
            value={form.mail}
            onChangeText={(v) => updateField('mail', v)}
          />

          <Text style={styles.label}>Dirección</Text>
          <TextInput
            style={styles.input}
            value={form.direccion}
            onChangeText={(v) => updateField('direccion', v)}
          />

          <Text style={styles.label}>Teléfono</Text>
          <TextInput
            style={styles.input}
            keyboardType="phone-pad"
            value={form.numeroTelefono}
            onChangeText={(v) => updateField('numeroTelefono', v)}
          />

          <Text style={styles.label}>Contraseña (mínimo 8 caracteres)</Text>
          <TextInput
            style={styles.input}
            secureTextEntry
            value={form.contrasenia}
            onChangeText={(v) => updateField('contrasenia', v)}
          />

          <Text style={styles.label}>Confirmar contraseña</Text>
          <TextInput
            style={styles.input}
            secureTextEntry
            value={form.confirmarContrasenia}
            onChangeText={(v) => updateField('confirmarContrasenia', v)}
          />

          <Pressable
            style={[styles.primaryBtn, enviando && styles.btnDisabled]}
            onPress={handleRegistro}
            disabled={enviando}
          >
            {enviando ? (
              <ActivityIndicator color="#ffffff" />
            ) : (
              <Text style={styles.primaryBtnText}>Registrarme</Text>
            )}
          </Pressable>

          <Pressable style={styles.linkBtn} onPress={() => navigation.goBack()}>
            <Text style={styles.linkText}>Volver al inicio de sesión</Text>
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: COLORS.background },
  container: { padding: 16, paddingBottom: 36 },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 18,
    padding: 20,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
  title: { fontSize: 20, fontWeight: '800', color: COLORS.text },
  subtitle: { fontSize: 13, color: COLORS.textSecondary, marginTop: 4, marginBottom: 16 },
  errorBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: COLORS.dangerSoft,
    padding: 12,
    borderRadius: 10,
    marginBottom: 14,
  },
  errorText: { flex: 1, color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  label: { fontSize: 13, fontWeight: '700', color: COLORS.textSecondary, marginBottom: 5 },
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
  primaryBtn: {
    backgroundColor: COLORS.success,
    paddingVertical: 14,
    borderRadius: 12,
    alignItems: 'center',
    marginTop: 6,
  },
  btnDisabled: { opacity: 0.65 },
  primaryBtnText: { color: '#ffffff', fontSize: 16, fontWeight: '700' },
  linkBtn: { marginTop: 14, alignItems: 'center' },
  linkText: { fontSize: 14, color: COLORS.accent, fontWeight: '600' },
});
