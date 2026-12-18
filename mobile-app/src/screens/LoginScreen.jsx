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

export default function LoginScreen({ navigation }) {
  const { login } = useAuth();
  const [nombreUsuario, setNombreUsuario] = useState('');
  const [contrasenia, setContrasenia] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');

  const handleLogin = async () => {
    setError('');
    if (!nombreUsuario.trim() || !contrasenia) {
      setError('Ingresá tu nombre de usuario y contraseña.');
      return;
    }

    setEnviando(true);
    try {
      await login({ nombreUsuario: nombreUsuario.trim(), contrasenia });
    } catch (err) {
      if (err.status === 429) {
        setError(
          err.message ||
            'Demasiados intentos fallidos. Esperá unos minutos antes de reintentar.'
        );
      } else {
        setError(err.message || 'Credenciales incorrectas.');
      }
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
        <View style={styles.brandBox}>
          <View style={styles.iconCircle}>
            <Ionicons name="shield-checkmark" size={34} color={COLORS.gold} />
          </View>
          <Text style={styles.title}>Portal Ciudadano</Text>
          <Text style={styles.subtitle}>
            Ingresá para ver tus reservas, Pases QR firmados y tu plan municipal.
          </Text>
        </View>

        <View style={styles.card}>
          {error ? (
            <View style={styles.errorBox}>
              <Ionicons name="alert-circle" size={18} color={COLORS.danger} />
              <Text style={styles.errorText}>{error}</Text>
            </View>
          ) : null}

          <Text style={styles.label}>Nombre de usuario</Text>
          <TextInput
            style={styles.input}
            placeholder="Tu usuario"
            placeholderTextColor={COLORS.textMuted}
            autoCapitalize="none"
            autoCorrect={false}
            value={nombreUsuario}
            onChangeText={setNombreUsuario}
          />

          <Text style={styles.label}>Contraseña</Text>
          <TextInput
            style={styles.input}
            placeholder="••••••••"
            placeholderTextColor={COLORS.textMuted}
            secureTextEntry
            value={contrasenia}
            onChangeText={setContrasenia}
          />

          <Pressable
            style={[styles.primaryBtn, enviando && styles.btnDisabled]}
            onPress={handleLogin}
            disabled={enviando}
          >
            {enviando ? (
              <ActivityIndicator color="#ffffff" />
            ) : (
              <Text style={styles.primaryBtnText}>Iniciar Sesión</Text>
            )}
          </Pressable>

          <Pressable
            style={styles.linkBtn}
            onPress={() => navigation.navigate('Registro')}
            disabled={enviando}
          >
            <Text style={styles.linkText}>
              ¿No tenés cuenta? <Text style={styles.linkHighlight}>Registrate gratis</Text>
            </Text>
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1, backgroundColor: COLORS.background },
  container: { flexGrow: 1, justifyContent: 'center', padding: 20 },
  brandBox: { alignItems: 'center', marginBottom: 24 },
  iconCircle: {
    width: 68,
    height: 68,
    borderRadius: 20,
    backgroundColor: COLORS.primary,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 12,
  },
  title: { fontSize: 22, fontWeight: '800', color: COLORS.text },
  subtitle: { fontSize: 13, color: COLORS.textSecondary, textAlign: 'center', marginTop: 4 },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 18,
    padding: 20,
    borderWidth: 1,
    borderColor: COLORS.border,
  },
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
  label: {
    fontSize: 13,
    fontWeight: '700',
    color: COLORS.textSecondary,
    marginBottom: 6,
  },
  input: {
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
    borderRadius: 12,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontSize: 15,
    color: COLORS.text,
    marginBottom: 14,
  },
  primaryBtn: {
    backgroundColor: COLORS.primary,
    paddingVertical: 14,
    borderRadius: 12,
    alignItems: 'center',
    marginTop: 4,
  },
  btnDisabled: { opacity: 0.65 },
  primaryBtnText: { color: '#ffffff', fontSize: 16, fontWeight: '700' },
  linkBtn: { marginTop: 18, alignItems: 'center' },
  linkText: { fontSize: 14, color: COLORS.textSecondary },
  linkHighlight: { color: COLORS.accent, fontWeight: '700' },
});
