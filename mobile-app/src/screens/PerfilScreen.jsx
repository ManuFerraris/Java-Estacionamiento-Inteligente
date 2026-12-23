import { useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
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
import { actualizarPerfilApi, cambiarContraseniaApi } from '../api/authApi';
import { useAuth } from '../context/AuthContext';
import { COLORS } from '../theme/colors';

function PasswordInput({ label, value, onChangeText, placeholder, visible, onToggleVisible }) {
  return (
    <View style={styles.fieldGroup}>
      <Text style={styles.label}>{label}</Text>
      <View style={styles.passwordWrapper}>
        <TextInput
          style={styles.passwordInput}
          value={value}
          onChangeText={onChangeText}
          placeholder={placeholder}
          placeholderTextColor={COLORS.textMuted}
          secureTextEntry={!visible}
          autoCapitalize="none"
          autoCorrect={false}
        />
        <Pressable
          style={styles.eyeBtn}
          onPress={onToggleVisible}
          hitSlop={8}
          accessibilityLabel={visible ? 'Ocultar contraseña' : 'Mostrar contraseña'}
        >
          <Ionicons
            name={visible ? 'eye-off-outline' : 'eye-outline'}
            size={20}
            color={COLORS.textMuted}
          />
        </Pressable>
      </View>
    </View>
  );
}

export default function PerfilScreen() {
  const { usuario, actualizarUsuario } = useAuth();

  // Formulario 1: datos de contacto
  const [nombre, setNombre] = useState(usuario?.nombre || '');
  const [apellido, setApellido] = useState(usuario?.apellido || '');
  const [numeroTelefono, setNumeroTelefono] = useState(usuario?.numeroTelefono || '');
  const [direccion, setDireccion] = useState(usuario?.direccion || '');
  const [mail, setMail] = useState(usuario?.mail || '');
  const [mailRecuperacion, setMailRecuperacion] = useState(usuario?.mailRecuperacion || '');
  const [claveParaMail, setClaveParaMail] = useState('');
  const [verClaveParaMail, setVerClaveParaMail] = useState(false);

  const [guardandoPerfil, setGuardandoPerfil] = useState(false);
  const [errorPerfil, setErrorPerfil] = useState('');
  const [exitoPerfil, setExitoPerfil] = useState('');

  // Formulario 2: cambio de contraseña
  const [contraseniaActual, setContraseniaActual] = useState('');
  const [nuevaContrasenia, setNuevaContrasenia] = useState('');
  const [confirmarContrasenia, setConfirmarContrasenia] = useState('');
  const [verActual, setVerActual] = useState(false);
  const [verNueva, setVerNueva] = useState(false);
  const [verConfirmar, setVerConfirmar] = useState(false);

  const [guardandoClave, setGuardandoClave] = useState(false);
  const [errorClave, setErrorClave] = useState('');
  const [exitoClave, setExitoClave] = useState('');

  useEffect(() => {
    if (usuario) {
      setNombre(usuario.nombre || '');
      setApellido(usuario.apellido || '');
      setNumeroTelefono(usuario.numeroTelefono || '');
      setDireccion(usuario.direccion || '');
      setMail(usuario.mail || '');
      setMailRecuperacion(usuario.mailRecuperacion || '');
    }
  }, [usuario]);

  const mailCambio =
    mail.trim().toLowerCase() !== (usuario?.mail || '').trim().toLowerCase();

  const handleGuardarPerfil = async () => {
    setErrorPerfil('');
    setExitoPerfil('');

    if (!nombre.trim() || !apellido.trim()) {
      setErrorPerfil('El nombre y el apellido son obligatorios.');
      return;
    }
    if (!numeroTelefono.trim() || !direccion.trim()) {
      setErrorPerfil('El teléfono y la dirección son obligatorios.');
      return;
    }
    if (!mail.trim() || !mail.includes('@')) {
      setErrorPerfil('Ingresá un correo electrónico válido.');
      return;
    }
    if (mailRecuperacion.trim() && !mailRecuperacion.includes('@')) {
      setErrorPerfil('El correo de recuperación no es válido.');
      return;
    }
    if (mailCambio && !claveParaMail) {
      setErrorPerfil('Por seguridad, ingresá tu contraseña actual para modificar tu correo electrónico.');
      return;
    }

    setGuardandoPerfil(true);
    try {
      const actualizado = await actualizarPerfilApi({
        nombre: nombre.trim(),
        apellido: apellido.trim(),
        numeroTelefono: numeroTelefono.trim(),
        direccion: direccion.trim(),
        mail: mail.trim(),
        mailRecuperacion: mailRecuperacion.trim(),
        contraseniaActual: mailCambio ? claveParaMail : undefined,
      });

      await actualizarUsuario(actualizado);
      setClaveParaMail('');
      setExitoPerfil('Tus datos personales fueron actualizados correctamente.');
      Alert.alert('Perfil actualizado', 'Tus datos se guardaron correctamente.');
    } catch (err) {
      setErrorPerfil(err.message || 'No se pudieron guardar los cambios del perfil.');
    } finally {
      setGuardandoPerfil(false);
    }
  };

  const handleCambiarContrasenia = async () => {
    setErrorClave('');
    setExitoClave('');

    if (!contraseniaActual) {
      setErrorClave('Ingresá tu contraseña actual.');
      return;
    }
    if (!nuevaContrasenia || nuevaContrasenia.length < 8) {
      setErrorClave('La nueva contraseña debe tener al menos 8 caracteres.');
      return;
    }
    if (nuevaContrasenia !== confirmarContrasenia) {
      setErrorClave('Las contraseñas nuevas no coinciden.');
      return;
    }

    setGuardandoClave(true);
    try {
      const res = await cambiarContraseniaApi({
        contraseniaActual,
        nuevaContrasenia,
        confirmarContrasenia,
      });
      setContraseniaActual('');
      setNuevaContrasenia('');
      setConfirmarContrasenia('');
      const msg = res?.mensaje || 'Contraseña actualizada correctamente.';
      setExitoClave(msg);
      Alert.alert('Contraseña actualizada', msg);
    } catch (err) {
      setErrorClave(err.message || 'No se pudo actualizar la contraseña.');
    } finally {
      setGuardandoClave(false);
    }
  };

  return (
    <KeyboardAvoidingView
      style={styles.flex}
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
    >
      <ScrollView
        style={styles.container}
        contentContainerStyle={styles.content}
        keyboardShouldPersistTaps="handled"
      >
        {/* Cabecera de cuenta */}
        <View style={styles.headerCard}>
          <View style={styles.avatar}>
            <Ionicons name="person" size={28} color={COLORS.gold} />
          </View>
          <View style={styles.flex}>
            <Text style={styles.headerName}>
              {usuario?.nombre} {usuario?.apellido}
            </Text>
            <Text style={styles.headerSub}>@{usuario?.nombreUsuario}</Text>
          </View>
          <View style={styles.rolePill}>
            <Text style={styles.rolePillText}>{usuario?.rol || 'CLIENTE'}</Text>
          </View>
        </View>

        {/* Bloque 1: Datos personales */}
        <View style={styles.card}>
          <View style={styles.cardTitleRow}>
            <Ionicons name="id-card-outline" size={19} color={COLORS.primary} />
            <Text style={styles.cardTitle}>Datos Personales y Contacto</Text>
          </View>

          {errorPerfil ? (
            <View style={styles.errorBox}>
              <Text style={styles.errorText}>{errorPerfil}</Text>
            </View>
          ) : null}

          {exitoPerfil ? (
            <View style={styles.successBox}>
              <Text style={styles.successText}>{exitoPerfil}</Text>
            </View>
          ) : null}

          <View style={styles.rowTwoCols}>
            <View style={[styles.fieldGroup, styles.flex]}>
              <Text style={styles.label}>Nombre *</Text>
              <TextInput
                style={styles.input}
                value={nombre}
                onChangeText={setNombre}
                placeholder="Tu nombre"
                placeholderTextColor={COLORS.textMuted}
              />
            </View>
            <View style={[styles.fieldGroup, styles.flex]}>
              <Text style={styles.label}>Apellido *</Text>
              <TextInput
                style={styles.input}
                value={apellido}
                onChangeText={setApellido}
                placeholder="Tu apellido"
                placeholderTextColor={COLORS.textMuted}
              />
            </View>
          </View>

          <View style={styles.fieldGroup}>
            <Text style={styles.label}>Teléfono *</Text>
            <TextInput
              style={styles.input}
              value={numeroTelefono}
              onChangeText={setNumeroTelefono}
              placeholder="Ej: 3415001122"
              placeholderTextColor={COLORS.textMuted}
              keyboardType="phone-pad"
            />
          </View>

          <View style={styles.fieldGroup}>
            <Text style={styles.label}>Dirección *</Text>
            <TextInput
              style={styles.input}
              value={direccion}
              onChangeText={setDireccion}
              placeholder="Ej: Av. Pellegrini 1500"
              placeholderTextColor={COLORS.textMuted}
            />
          </View>

          <View style={styles.fieldGroup}>
            <Text style={styles.label}>Correo electrónico principal *</Text>
            <TextInput
              style={styles.input}
              value={mail}
              onChangeText={setMail}
              placeholder="tu@correo.com"
              placeholderTextColor={COLORS.textMuted}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
            />
          </View>

          <View style={styles.fieldGroup}>
            <Text style={styles.label}>Correo de recuperación (opcional)</Text>
            <TextInput
              style={styles.input}
              value={mailRecuperacion}
              onChangeText={setMailRecuperacion}
              placeholder="alternativo@correo.com"
              placeholderTextColor={COLORS.textMuted}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
            />
          </View>

          {mailCambio ? (
            <View style={styles.securityNoteBox}>
              <Text style={styles.securityNoteText}>
                Detectamos un cambio de correo electrónico. Ingresá tu contraseña actual para confirmar.
              </Text>
              <PasswordInput
                label="Contraseña actual *"
                value={claveParaMail}
                onChangeText={setClaveParaMail}
                placeholder="Tu contraseña actual"
                visible={verClaveParaMail}
                onToggleVisible={() => setVerClaveParaMail((v) => !v)}
              />
            </View>
          ) : null}

          <Pressable
            style={[styles.primaryBtn, guardandoPerfil && styles.btnDisabled]}
            disabled={guardandoPerfil}
            onPress={handleGuardarPerfil}
          >
            {guardandoPerfil ? (
              <ActivityIndicator size="small" color="#ffffff" />
            ) : (
              <>
                <Ionicons name="save-outline" size={18} color="#ffffff" />
                <Text style={styles.primaryBtnText}>Guardar Datos</Text>
              </>
            )}
          </Pressable>
        </View>

        {/* Bloque 2: Cambio de contraseña */}
        <View style={styles.card}>
          <View style={styles.cardTitleRow}>
            <Ionicons name="lock-closed-outline" size={19} color={COLORS.primary} />
            <Text style={styles.cardTitle}>Cambiar Contraseña</Text>
          </View>
          <Text style={styles.helperText}>
            La nueva contraseña debe tener al menos 8 caracteres.
          </Text>

          {errorClave ? (
            <View style={styles.errorBox}>
              <Text style={styles.errorText}>{errorClave}</Text>
            </View>
          ) : null}

          {exitoClave ? (
            <View style={styles.successBox}>
              <Text style={styles.successText}>{exitoClave}</Text>
            </View>
          ) : null}

          <PasswordInput
            label="Contraseña actual *"
            value={contraseniaActual}
            onChangeText={setContraseniaActual}
            placeholder="Ingresá tu contraseña actual"
            visible={verActual}
            onToggleVisible={() => setVerActual((v) => !v)}
          />

          <PasswordInput
            label="Nueva contraseña *"
            value={nuevaContrasenia}
            onChangeText={setNuevaContrasenia}
            placeholder="Mínimo 8 caracteres"
            visible={verNueva}
            onToggleVisible={() => setVerNueva((v) => !v)}
          />

          <PasswordInput
            label="Confirmar nueva contraseña *"
            value={confirmarContrasenia}
            onChangeText={setConfirmarContrasenia}
            placeholder="Repetí la nueva contraseña"
            visible={verConfirmar}
            onToggleVisible={() => setVerConfirmar((v) => !v)}
          />

          <Pressable
            style={[styles.secondaryBtn, guardandoClave && styles.btnDisabled]}
            disabled={guardandoClave}
            onPress={handleCambiarContrasenia}
          >
            {guardandoClave ? (
              <ActivityIndicator size="small" color={COLORS.primary} />
            ) : (
              <>
                <Ionicons name="key-outline" size={18} color={COLORS.primary} />
                <Text style={styles.secondaryBtnText}>Actualizar Contraseña</Text>
              </>
            )}
          </Pressable>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  container: { flex: 1, backgroundColor: COLORS.background },
  content: { padding: 14, gap: 14, paddingBottom: 32 },
  headerCard: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    backgroundColor: COLORS.primary,
    borderRadius: 16,
    padding: 16,
  },
  avatar: {
    width: 50,
    height: 50,
    borderRadius: 14,
    backgroundColor: 'rgba(255,255,255,0.16)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  headerName: { color: '#ffffff', fontSize: 17, fontWeight: '800' },
  headerSub: { color: 'rgba(255,255,255,0.78)', fontSize: 13, marginTop: 2 },
  rolePill: {
    backgroundColor: 'rgba(255,193,7,0.2)',
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 999,
    borderWidth: 1,
    borderColor: 'rgba(255,193,7,0.45)',
  },
  rolePillText: { color: COLORS.gold, fontSize: 11, fontWeight: '800' },
  card: {
    backgroundColor: COLORS.surface,
    borderRadius: 16,
    padding: 16,
    borderWidth: 1,
    borderColor: COLORS.border,
    gap: 10,
  },
  cardTitleRow: { flexDirection: 'row', alignItems: 'center', gap: 8 },
  cardTitle: { fontSize: 16, fontWeight: '800', color: COLORS.text },
  helperText: { fontSize: 12, color: COLORS.textMuted, marginTop: -4 },
  rowTwoCols: { flexDirection: 'row', gap: 10 },
  fieldGroup: { gap: 5 },
  label: { fontSize: 12, fontWeight: '700', color: COLORS.textSecondary },
  input: {
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
    borderRadius: 10,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 14,
    color: COLORS.text,
  },
  passwordWrapper: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: COLORS.background,
    borderWidth: 1,
    borderColor: COLORS.border,
    borderRadius: 10,
    paddingRight: 8,
  },
  passwordInput: {
    flex: 1,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 14,
    color: COLORS.text,
  },
  eyeBtn: { padding: 6 },
  securityNoteBox: {
    backgroundColor: COLORS.warningSoft,
    borderRadius: 12,
    padding: 12,
    borderWidth: 1,
    borderColor: '#fde68a',
    gap: 8,
  },
  securityNoteText: { fontSize: 12, fontWeight: '700', color: COLORS.warning },
  errorBox: {
    backgroundColor: COLORS.dangerSoft,
    padding: 11,
    borderRadius: 10,
  },
  errorText: { color: COLORS.danger, fontSize: 13, fontWeight: '600' },
  successBox: {
    backgroundColor: COLORS.successSoft,
    padding: 11,
    borderRadius: 10,
  },
  successText: { color: COLORS.success, fontSize: 13, fontWeight: '700' },
  primaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: COLORS.primary,
    paddingVertical: 13,
    borderRadius: 12,
    marginTop: 4,
  },
  primaryBtnText: { color: '#ffffff', fontSize: 14, fontWeight: '800' },
  secondaryBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: '#ffffff',
    borderWidth: 1.5,
    borderColor: COLORS.primary,
    paddingVertical: 13,
    borderRadius: 12,
    marginTop: 4,
  },
  secondaryBtnText: { color: COLORS.primary, fontSize: 14, fontWeight: '800' },
  btnDisabled: { opacity: 0.55 },
});
