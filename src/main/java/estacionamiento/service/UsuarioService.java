package estacionamiento.service;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.time.LocalDate;

import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.util.AppLogger;
import java.time.LocalDateTime;
import java.time.ZoneId;

public class UsuarioService {

	public static final int MIN_PASSWORD_LENGTH = 8;
	public static final int MAX_PASSWORD_BYTES = 72;

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final int RECOVERY_TOKEN_BYTES = 32;
	private static final String DUMMY_BCRYPT_HASH = BCrypt.hashpw("dummy-timing-shield-2026!", BCrypt.gensalt(10));

	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;
	private static final ZoneId ZONA_AR = ZoneId.of("America/Argentina/Buenos_Aires");
	
	public UsuarioService(UsuarioRepository usuarioRepository) {
		this(usuarioRepository, new NotificacionService());
	} 
	
	public UsuarioService(UsuarioRepository usuarioRepository, NotificacionService notificacionService) {
	    this.usuarioRepository = usuarioRepository;
	    this.notificacionService = notificacionService;
	}
	
	public void registrarUsuario(Usuario nuevoUsuario) {
		if (nuevoUsuario == null) {
            throw new IllegalArgumentException("No se puede registrar un usuario nulo.");
        }

        // Validar datos personales obligatorios
		if (esNuloOBlanco(nuevoUsuario.getNombre()) || esNuloOBlanco(nuevoUsuario.getApellido())) {
		    throw new IllegalArgumentException("El nombre y el apellido son obligatorios.");
		}

		// Validar credenciales de acceso
		if (esNuloOBlanco(nuevoUsuario.getNombreUsuario())) {
		    throw new IllegalArgumentException("El nombre de usuario es obligatorio.");
		}

		if (usuarioRepository.buscarPorNombreUsuario(nuevoUsuario.getNombreUsuario()) != null) {
		    throw new IllegalArgumentException("El nombre de usuario ya se encuentra registrado.");
		}
        
        if (esNuloOBlanco(nuevoUsuario.getDireccion())) {
            throw new IllegalArgumentException("La dirección es obligatoria.");
        }
        
        if (esNuloOBlanco(nuevoUsuario.getNumeroTelefono())) {
            throw new IllegalArgumentException("El número de teléfono es obligatorio.");
        }

        // Validar el correo electrónico principal
        if (esNuloOBlanco(nuevoUsuario.getMail()) || !nuevoUsuario.getMail().contains("@")) {
            throw new IllegalArgumentException("Se debe proporcionar un correo electrónico válido.");
        }
        
        // VALIDACIÓN DE EMAIL ÚNICO
        if (usuarioRepository.buscarPorMail(nuevoUsuario.getMail()) != null) {
            throw new IllegalArgumentException("El correo electrónico ingresado ya se encuentra asociado a otra cuenta.");
        }
        
        // Validar el correo de recuperación (opcional, pero si viene, debe ser válido)
        if (nuevoUsuario.getMailRecuperacion() != null && !nuevoUsuario.getMailRecuperacion().trim().isEmpty()) {
        	if (!nuevoUsuario.getMailRecuperacion().contains("@")) {
        		throw new IllegalArgumentException("El correo de recuperación proporcionado no es válido.");
        	}
        }
        
        validarPoliticaContrasenia(nuevoUsuario.getContrasenia(), true);
        // ENCRIPTACIÓN BCRYPT
        // Genera un "salt" aleatorio y hashea la contraseña plana
        String hashContrasenia = BCrypt.hashpw(nuevoUsuario.getContrasenia(), BCrypt.gensalt());
        nuevoUsuario.setContrasenia(hashContrasenia);

        // Validar el Rol en el Alta 
        if (nuevoUsuario.getRol() == null) {
            throw new IllegalArgumentException("El rol del usuario es obligatorio para el registro.");
        }
        
        // Si es un usuario nuevo, lógicamente no debería tener fecha de baja
        if (nuevoUsuario.getFechaBaja() != null) {
            throw new IllegalArgumentException("Un usuario nuevo no puede registrarse con una fecha de baja.");
        }

        // Si pasa todas las validaciones, delegamos al repositorio
        usuarioRepository.guardar(nuevoUsuario);
        
        AppLogger.info("Usuario registrado correctamente: " + nuevoUsuario.getNombreUsuario());
	}

	private void validarPoliticaContrasenia(String contrasenia, boolean obligatoria) {
		if (esNuloOBlanco(contrasenia)) {
			if (obligatoria) {
				throw new IllegalArgumentException(
					"La contraseña es obligatoria y debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres."
				);
			}
			return;
		}
		if (contrasenia.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalArgumentException(
				"La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH + " caracteres."
			);
		}
		if (contrasenia.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
			throw new IllegalArgumentException(
				"La contraseña no puede superar los " + MAX_PASSWORD_BYTES + " bytes."
			);
		}
	}

	public static String hashearTokenRecuperacion(String tokenPlano) {
		if (tokenPlano == null || tokenPlano.trim().isEmpty()) {
			return "";
		}
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest(tokenPlano.trim().getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder(digest.length * 2);
			for (byte b : digest) {
				hex.append(String.format("%02x", b & 0xff));
			}
			return hex.toString();
		} catch (Exception e) {
			throw new IllegalStateException("SHA-256 no disponible en esta JVM", e);
		}
	}

	private static String generarTokenRecuperacionSeguro() {
		byte[] bytes = new byte[RECOVERY_TOKEN_BYTES];
		SECURE_RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}
	
	// Método auxiliar privado para no repetir la lógica de validación de Strings vacíos
	private boolean esNuloOBlanco(String valor) {
		return valor == null || valor.trim().isEmpty();
	}
	
	public List<Usuario> obtenerTodos() {
		return usuarioRepository.obtenerTodos();
	}
	
	public Usuario buscarPorNumero(Integer numero) {
		if (numero == null || numero <= 0) {
		    throw new IllegalArgumentException("El numero de búsqueda debe ser válido.");
		}
		Usuario usuario = usuarioRepository.buscarPorNumero(numero);
		if(usuario == null) {
			throw new IllegalArgumentException("No se encontró ningun usuario con el numero " + numero + ".");
		}
		return usuario;
	}
	
	public void darDeBaja(Integer numero) throws Exception {
	    Usuario usuario = buscarPorNumero(numero);
	    usuario.setFechaBaja(LocalDate.now());
	    usuarioRepository.actualizar(numero, usuario);
	}

	public void darDeBaja(Integer numero, Usuario usuarioActor) throws Exception {
	    Usuario usuarioObjetivo = buscarPorNumero(numero);
	    validarPermisoGestionUsuario(usuarioActor, usuarioObjetivo, usuarioObjetivo.getRol());
	    if (usuarioActor != null && usuarioActor.getNumero() != null
	            && usuarioActor.getNumero().equals(usuarioObjetivo.getNumero())) {
	        throw new IllegalArgumentException("No podés dar de baja tu propia cuenta administrativa.");
	    }
	    usuarioObjetivo.setFechaBaja(LocalDate.now());
	    usuarioRepository.actualizar(numero, usuarioObjetivo);
	}
	
	public void darDeAltaPostBaja(Integer numero) throws Exception {
	    Usuario usuario = buscarPorNumero(numero);
	    usuario.setFechaBaja(null);
	    usuarioRepository.actualizar(numero, usuario);
	}

	public void darDeAltaPostBaja(Integer numero, Usuario usuarioActor) throws Exception {
	    Usuario usuarioObjetivo = buscarPorNumero(numero);
	    validarPermisoGestionUsuario(usuarioActor, usuarioObjetivo, usuarioObjetivo.getRol());
	    usuarioObjetivo.setFechaBaja(null);
	    usuarioRepository.actualizar(numero, usuarioObjetivo);
	}
	
	public void actualizar(Integer numero, Usuario usuarioAActualizar) {
	    if(usuarioAActualizar == null) {
	        throw new IllegalArgumentException("El usuario a actualizar no puede ser nulo.");
	    }
	    
	    Usuario usuarioExistente = buscarPorNumero(numero);
	    
	    usuarioAActualizar.setFechaBaja(usuarioExistente.getFechaBaja());
	    
	    if (esNuloOBlanco(usuarioAActualizar.getContrasenia())) {
	        usuarioAActualizar.setContrasenia(usuarioExistente.getContrasenia());
	    } else {
	        validarPoliticaContrasenia(usuarioAActualizar.getContrasenia(), true);
	        // ENCRIPTACIÓN DE NUEVA CLAVE 
	        String nuevoHash = BCrypt.hashpw(usuarioAActualizar.getContrasenia(), BCrypt.gensalt());
	        usuarioAActualizar.setContrasenia(nuevoHash);
	    }
	    
	    if (usuarioAActualizar.getRol() == null) {
	        // Mantenemos el que ya tenía si vino vacio.
	        usuarioAActualizar.setRol(usuarioExistente.getRol());
	    }

	    if (esNuloOBlanco(usuarioAActualizar.getNombre()) || esNuloOBlanco(usuarioAActualizar.getApellido())) {
	        throw new IllegalArgumentException("El nombre y el apellido son obligatorios.");
	    }
	    if (esNuloOBlanco(usuarioAActualizar.getDireccion())) {
	        throw new IllegalArgumentException("La dirección es obligatoria.");
	    }
	    if (esNuloOBlanco(usuarioAActualizar.getNumeroTelefono())) {
	        throw new IllegalArgumentException("El número de teléfono es obligatorio.");
	    }
	    if (esNuloOBlanco(usuarioAActualizar.getMail()) || !usuarioAActualizar.getMail().contains("@")) {
	        throw new IllegalArgumentException("Se debe proporcionar un correo electrónico válido.");
	    }
	    
	    // VALIDACIÓN DE EMAIL ÚNICO (PARA ACTUALIZAR)
	    Usuario usuarioExistenteConEmail = usuarioRepository.buscarPorMail(usuarioAActualizar.getMail());
        
        // Si encontramos un usuario con ese mail, y su ID/número NO es el del usuario que estamos editando:
        if (usuarioExistenteConEmail != null && !usuarioExistenteConEmail.getNumero().equals(numero)) {
            throw new IllegalArgumentException("El correo electrónico ingresado ya se encuentra asociado a otra cuenta.");
        }
        
	    if (usuarioAActualizar.getMailRecuperacion() != null && !usuarioAActualizar.getMailRecuperacion().trim().isEmpty()) {
	        if (!usuarioAActualizar.getMailRecuperacion().contains("@")) {
	            throw new IllegalArgumentException("El correo de recuperación proporcionado no es válido.");
	        }
	    }
	    if (esNuloOBlanco(usuarioAActualizar.getNombreUsuario())) {
	        throw new IllegalArgumentException("El nombre de usuario es obligatorio.");
	    }
	    Usuario usuarioExistenteConNombre = usuarioRepository.buscarPorNombreUsuario(usuarioAActualizar.getNombreUsuario());

	    if (usuarioExistenteConNombre != null && !usuarioExistenteConNombre.getNumero().equals(numero)) {
	        throw new IllegalArgumentException("El nombre de usuario ya se encuentra registrado.");
	    }
	    
	    usuarioRepository.actualizar(numero, usuarioAActualizar);
	    AppLogger.info("Usuario actualizado con éxito: ID " + numero);
	}

	/**
	 * Actualización de perfil propio (/perfil-user): exige verificar {@code contraseniaActual}
	 * mediante BCrypt siempre que se modifique la contraseña o el correo electrónico (SEC-15).
	 */
	public void actualizarPerfilPropio(Integer numero, Usuario usuarioAActualizar, String contraseniaActual) {
	    if (usuarioAActualizar == null) {
	        throw new IllegalArgumentException("Los datos del perfil no pueden ser nulos.");
	    }
	    Usuario usuarioExistente = buscarPorNumero(numero);

	    boolean cambiaContrasenia = !esNuloOBlanco(usuarioAActualizar.getContrasenia());
	    String mailActual = (usuarioExistente.getMail() != null) ? usuarioExistente.getMail().trim() : "";
	    String mailNuevo = (usuarioAActualizar.getMail() != null) ? usuarioAActualizar.getMail().trim() : "";
	    boolean cambiaMail = !mailNuevo.equalsIgnoreCase(mailActual);

	    if (cambiaContrasenia || cambiaMail) {
	        if (esNuloOBlanco(contraseniaActual)
	                || usuarioExistente.getContrasenia() == null
	                || !BCrypt.checkpw(contraseniaActual, usuarioExistente.getContrasenia())) {
	            throw new IllegalArgumentException(
	                "Debés ingresar tu contraseña actual correcta para modificar tu contraseña o correo electrónico."
	            );
	        }
	    }

	    actualizar(numero, usuarioAActualizar);
	}

	/**
	 * Actualiza únicamente los datos personales de perfil del usuario autenticado (sin tocar contraseña,
	 * nombre de usuario ni rol). Si se modifica {@code mail}, exige {@code contraseniaActual} válida (SEC-15).
	 */
	public Usuario actualizarDatosPerfilPropio(
	        Integer numero,
	        String nombre,
	        String apellido,
	        String numeroTelefono,
	        String direccion,
	        String mail,
	        String mailRecuperacion,
	        String contraseniaActual) {
	    Usuario existente = buscarPorNumero(numero);

	    Usuario editado = new Usuario();
	    editado.setNumero(existente.getNumero());
	    editado.setNombre(nombre != null ? nombre.trim() : null);
	    editado.setApellido(apellido != null ? apellido.trim() : null);
	    editado.setNumeroTelefono(numeroTelefono != null ? numeroTelefono.trim() : null);
	    editado.setDireccion(direccion != null ? direccion.trim() : null);
	    editado.setMail(mail != null ? mail.trim() : null);
	    editado.setMailRecuperacion(
	        mailRecuperacion != null && !mailRecuperacion.trim().isEmpty()
	            ? mailRecuperacion.trim()
	            : null
	    );
	    // Campos inmutables desde autogestión de perfil
	    editado.setNombreUsuario(existente.getNombreUsuario());
	    editado.setRol(existente.getRol());
	    // Contraseña en null para preservar el hash actual
	    editado.setContrasenia(null);

	    actualizarPerfilPropio(numero, editado, contraseniaActual);
	    return buscarPorNumero(numero);
	}

	/**
	 * Cambia la contraseña del usuario autenticado validando contraseña actual (BCrypt),
	 * política mínima de longitud y coincidencia con la confirmación.
	 */
	public void cambiarContraseniaPropia(
	        Integer numero,
	        String contraseniaActual,
	        String nuevaContrasenia,
	        String confirmarContrasenia) {
	    validarPoliticaContrasenia(nuevaContrasenia, true);
	    if (confirmarContrasenia == null || !nuevaContrasenia.equals(confirmarContrasenia)) {
	        throw new IllegalArgumentException("Las contraseñas nuevas no coinciden.");
	    }

	    Usuario existente = buscarPorNumero(numero);

	    Usuario editado = new Usuario();
	    editado.setNumero(existente.getNumero());
	    editado.setNombre(existente.getNombre());
	    editado.setApellido(existente.getApellido());
	    editado.setNombreUsuario(existente.getNombreUsuario());
	    editado.setMail(existente.getMail());
	    editado.setMailRecuperacion(existente.getMailRecuperacion());
	    editado.setDireccion(existente.getDireccion());
	    editado.setNumeroTelefono(existente.getNumeroTelefono());
	    editado.setRol(existente.getRol());
	    editado.setContrasenia(nuevaContrasenia);

	    actualizarPerfilPropio(numero, editado, contraseniaActual);
	}

	// Siempre devolvemos el mensaje genérico y ejecutamos BCrypt dummy si el usuario no existe (SEC-16).
	public Usuario autenticar(String nombreUsuario, String contraseniaPlana) {
        if (esNuloOBlanco(nombreUsuario) || esNuloOBlanco(contraseniaPlana)) {
            throw new IllegalArgumentException("Debe ingresar usuario y contraseña.");
        }

        Usuario usuario = usuarioRepository.buscarPorNombreUsuario(nombreUsuario);

        if (usuario == null || usuario.getFechaBaja() != null || usuario.getContrasenia() == null) {
            // Mitigación de Timing Attack (SEC-16): igualamos tiempo de cómputo con verificación dummy
            BCrypt.checkpw(contraseniaPlana, DUMMY_BCRYPT_HASH);
            throw new IllegalArgumentException("Credenciales incorrectas o usuario inactivo.");
        }

        if (!BCrypt.checkpw(contraseniaPlana, usuario.getContrasenia())) {
            throw new IllegalArgumentException("Credenciales incorrectas o usuario inactivo.");
        }

        AppLogger.info("Login exitoso para el usuario " + usuario.getNombreUsuario());
        return usuario;
    }

	//Metodo UNICO para el signUp
	public void registrarCliente(Usuario nuevoCliente) {
        if (nuevoCliente == null) {
            throw new IllegalArgumentException("Los datos del registro están vacíos.");
        }
        
        // Regla de negocio: Todo registro público es CLIENTE
        nuevoCliente.setRol(RolesUsuario.CLIENTE);
        
        // Reutilizamos el método que ya valida campos, hashea la clave y la guarda.
        this.registrarUsuario(nuevoCliente);
        
        AppLogger.info("Nuevo CLIENTE registrado desde la web pública: " + nuevoCliente.getNombreUsuario());
    }

	// Metodo secundario o de ayuda para obtener las reservas pero desde el usuario (no lo usaos por ahora).
	public List<Reserva> obtenerMisReservas(Integer idUsuario) throws Exception {
	    Usuario usuarioRefrescado = usuarioRepository.buscarUsuarioConReservas(idUsuario);

	    if (usuarioRefrescado == null) {
	        throw new IllegalArgumentException("No se encontró el usuario.");
	    }

	    return usuarioRefrescado.getReservas();
	}
	
	public boolean existeUsuario(String nombreUsuario) throws Exception {
	    if (esNuloOBlanco(nombreUsuario)) {
	        return false;
	    }

	    Usuario u = usuarioRepository.buscarPorNombreUsuario(nombreUsuario);
	    return u != null;
	}
	
	public void solicitarRecuperacionContrasenia(String mail, String urlBase) {
	    if (esNuloOBlanco(mail) || !mail.contains("@")) {
	        throw new IllegalArgumentException("Ingresá un correo electrónico válido.");
	    }

	    Usuario usuario = usuarioRepository.buscarPorMail(mail.trim());

	    if (usuario == null || usuario.getFechaBaja() != null) {
	    	return; // No devuelvo nada para no dar pistas
	    	//throw new IllegalArgumentException("Ups, algo no salio como debia ;(");
	    }

	    String tokenPlano = generarTokenRecuperacionSeguro();
	    String tokenHash = hashearTokenRecuperacion(tokenPlano);
	    LocalDateTime expiracion = LocalDateTime.now(ZONA_AR).plusMinutes(15);

	    // Persistimos únicamente el hash SHA-256 en base de datos (SEC-12)
	    usuario.setTokenRecuperacion(tokenHash);
	    usuario.setTokenExpiracion(expiracion);
	    usuarioRepository.actualizar(usuario.getNumero(), usuario);

	    String enlace = urlBase + "/restablecer-clave?token=" + tokenPlano;
	    notificacionService.enviarRecuperacionContrasenia(usuario, enlace);
	}

	public boolean esTokenRecuperacionValido(String token) {
	    if (esNuloOBlanco(token)) {
	        return false;
	    }
	    String tokenHash = hashearTokenRecuperacion(token);
	    Usuario usuario = usuarioRepository.buscarPorTokenRecuperacion(tokenHash);
	    if (usuario == null || usuario.getFechaBaja() != null || usuario.getTokenExpiracion() == null) {
	        return false;
	    }
	    return !LocalDateTime.now(ZONA_AR).isAfter(usuario.getTokenExpiracion());
	}

	public void restablecerContrasenia(String token, String nuevaContrasenia, String confirmarContrasenia) {
	    if (esNuloOBlanco(token)) {
	        throw new IllegalArgumentException("El enlace de recuperación es inválido.");
	    }

	    String tokenHash = hashearTokenRecuperacion(token);
	    Usuario usuario = usuarioRepository.buscarPorTokenRecuperacion(tokenHash);
	    LocalDateTime ahora = LocalDateTime.now(ZONA_AR);

	    if (usuario == null || usuario.getFechaBaja() != null
	            || usuario.getTokenExpiracion() == null
	            || ahora.isAfter(usuario.getTokenExpiracion())) {
	        throw new IllegalArgumentException("El enlace de recuperación expiró o ya fue utilizado. Solicitá uno nuevo.");
	    }

	    validarPoliticaContrasenia(nuevaContrasenia, true);

	    if (!nuevaContrasenia.equals(confirmarContrasenia)) {
	        throw new IllegalArgumentException("Las contraseñas ingresadas no coinciden.");
	    }

	    // Hasheamos y desaparecemos el token (un solo uso)
	    String hash = BCrypt.hashpw(nuevaContrasenia, BCrypt.gensalt());
	    usuario.setContrasenia(hash);
	    usuario.setTokenRecuperacion(null);
	    usuario.setTokenExpiracion(null);

	    usuarioRepository.actualizar(usuario.getNumero(), usuario);
	}
	
	private void validarPermisoGestionUsuario(Usuario actor, Usuario objetivo, RolesUsuario rolDestino) {
	    boolean objetivoEsAdmin = (objetivo != null && objetivo.getRol() == RolesUsuario.ADMIN);
	    boolean destinoEsAdmin = (rolDestino == RolesUsuario.ADMIN);

	    if (objetivoEsAdmin || destinoEsAdmin) {
	        if (actor == null || actor.getRol() != RolesUsuario.ADMIN) {
	            throw new SecurityException(
	                "Solo un usuario con rol ADMIN puede crear, modificar, cambiar contraseña, degradar o dar de baja cuentas de administrador."
	            );
	        }
	    }
	}
	
	// Sobrecarga recomendada desde el Servlet (pasa el usuario logueado)
	public void registrarUsuario(Usuario nuevoUsuario, Usuario usuarioActor) {
	    if (nuevoUsuario != null) {
	        validarPermisoGestionUsuario(usuarioActor, null, nuevoUsuario.getRol());
	    }
	    registrarUsuario(nuevoUsuario);
	}

	// Sobrecarga para actualizar con control de actor
	public void actualizar(Integer numero, Usuario usuarioAActualizar, Usuario usuarioActor) {
	    if (usuarioAActualizar == null) {
	        throw new IllegalArgumentException("El usuario a actualizar no puede ser nulo.");
	    }
	    Usuario usuarioExistente = buscarPorNumero(numero);
	    RolesUsuario rolEfectivo = (usuarioAActualizar.getRol() != null)
	            ? usuarioAActualizar.getRol()
	            : usuarioExistente.getRol();

	    validarPermisoGestionUsuario(usuarioActor, usuarioExistente, rolEfectivo);
	    actualizar(numero, usuarioAActualizar);
	}
}
