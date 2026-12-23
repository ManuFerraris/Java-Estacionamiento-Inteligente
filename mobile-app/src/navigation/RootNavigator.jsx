import { ActivityIndicator, Alert, Pressable, StyleSheet, Text, View } from 'react-native';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { Ionicons } from '@expo/vector-icons';
import { useAuth } from '../context/AuthContext';
import { COLORS } from '../theme/colors';
import LoginScreen from '../screens/LoginScreen';
import RegistroScreen from '../screens/RegistroScreen';
import CocherasScreen from '../screens/CocherasScreen';
import MisReservasScreen from '../screens/MisReservasScreen';
import MisVehiculosScreen from '../screens/MisVehiculosScreen';
import MiPlanScreen from '../screens/MiPlanScreen';
import PerfilScreen from '../screens/PerfilScreen';

const AuthStack = createNativeStackNavigator();
const AppStack = createNativeStackNavigator();
const MainTab = createBottomTabNavigator();

function AuthNavigator() {
  return (
    <AuthStack.Navigator
      screenOptions={{
        headerStyle: { backgroundColor: COLORS.primary },
        headerTintColor: '#ffffff',
        headerTitleStyle: { fontWeight: '700' },
      }}
    >
      <AuthStack.Screen
        name="Login"
        component={LoginScreen}
        options={{ title: 'MR Estacionamiento' }}
      />
      <AuthStack.Screen
        name="Registro"
        component={RegistroScreen}
        options={{ title: 'Crear Cuenta' }}
      />
    </AuthStack.Navigator>
  );
}

function MainTabsNavigator() {
  const { logout } = useAuth();

  const confirmarLogout = () => {
    Alert.alert('Cerrar sesión', '¿Querés cerrar tu sesión en este dispositivo?', [
      { text: 'Cancelar', style: 'cancel' },
      { text: 'Salir', style: 'destructive', onPress: () => logout() },
    ]);
  };

  return (
    <MainTab.Navigator
      screenOptions={({ route, navigation }) => ({
        headerStyle: { backgroundColor: COLORS.primary },
        headerTintColor: '#ffffff',
        headerTitleStyle: { fontWeight: '700' },
        headerRight: () => (
          <View style={styles.headerActions}>
            <Pressable
              style={styles.headerIconBtn}
              hitSlop={8}
              onPress={() => navigation.navigate('Perfil')}
              accessibilityLabel="Mi Perfil"
            >
              <Ionicons name="person-circle-outline" size={26} color="#ffffff" />
            </Pressable>
            <Pressable
              style={styles.headerIconBtn}
              hitSlop={8}
              onPress={confirmarLogout}
              accessibilityLabel="Cerrar Sesión"
            >
              <Ionicons name="log-out-outline" size={23} color={COLORS.gold} />
            </Pressable>
          </View>
        ),
        tabBarActiveTintColor: COLORS.primary,
        tabBarInactiveTintColor: COLORS.textMuted,
        tabBarStyle: {
          backgroundColor: COLORS.surface,
          borderTopColor: COLORS.border,
          height: 62,
          paddingBottom: 8,
          paddingTop: 6,
        },
        tabBarIcon: ({ focused, color, size }) => {
          let iconName = 'ellipse';
          if (route.name === 'Cocheras') {
            iconName = focused ? 'map' : 'map-outline';
          } else if (route.name === 'Reservas') {
            iconName = focused ? 'qr-code' : 'qr-code-outline';
          } else if (route.name === 'Vehiculos') {
            iconName = focused ? 'car-sport' : 'car-sport-outline';
          } else if (route.name === 'MiPlan') {
            iconName = focused ? 'ribbon' : 'ribbon-outline';
          }
          return <Ionicons name={iconName} size={size} color={color} />;
        },
      })}
    >
      <MainTab.Screen
        name="Cocheras"
        component={CocherasScreen}
        options={{ title: 'Cocheras' }}
      />
      <MainTab.Screen
        name="Reservas"
        component={MisReservasScreen}
        options={{ title: 'Mis Reservas' }}
      />
      <MainTab.Screen
        name="Vehiculos"
        component={MisVehiculosScreen}
        options={{ title: 'Vehículos' }}
      />
      <MainTab.Screen
        name="MiPlan"
        component={MiPlanScreen}
        options={{ title: 'Mi Plan' }}
      />
    </MainTab.Navigator>
  );
}

function AuthenticatedNavigator() {
  return (
    <AppStack.Navigator
      screenOptions={{
        headerStyle: { backgroundColor: COLORS.primary },
        headerTintColor: '#ffffff',
        headerTitleStyle: { fontWeight: '700' },
      }}
    >
      <AppStack.Screen
        name="MainTabs"
        component={MainTabsNavigator}
        options={{ headerShown: false }}
      />
      <AppStack.Screen
        name="Perfil"
        component={PerfilScreen}
        options={{ title: 'Mi Perfil' }}
      />
    </AppStack.Navigator>
  );
}

export default function RootNavigator() {
  const { estaAutenticado, cargando } = useAuth();

  if (cargando) {
    return (
      <View style={styles.splash}>
        <Ionicons name="car" size={44} color={COLORS.gold} />
        <Text style={styles.splashTitle}>MR Estacionamiento</Text>
        <ActivityIndicator size="large" color={COLORS.gold} style={{ marginTop: 18 }} />
        <Text style={styles.splashSub}>Verificando sesión segura...</Text>
      </View>
    );
  }

  return (
    <NavigationContainer>
      {estaAutenticado ? <AuthenticatedNavigator /> : <AuthNavigator />}
    </NavigationContainer>
  );
}

const styles = StyleSheet.create({
  headerActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    marginRight: 12,
  },
  headerIconBtn: {
    padding: 4,
    borderRadius: 999,
  },
  splash: {
    flex: 1,
    backgroundColor: COLORS.primary,
    alignItems: 'center',
    justifyContent: 'center',
    padding: 24,
  },
  splashTitle: {
    color: '#ffffff',
    fontSize: 22,
    fontWeight: '800',
    marginTop: 12,
  },
  splashSub: {
    color: 'rgba(255,255,255,0.75)',
    fontSize: 13,
    marginTop: 10,
  },
});
