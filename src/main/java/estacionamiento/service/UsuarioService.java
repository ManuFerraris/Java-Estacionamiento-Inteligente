package estacionamiento.service;

import org.mindrot.jbcrypt.BCrypt;

import java.util.List;
import java.time.LocalDate;

import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.repository.UsuarioRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

public class UsuarioService {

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
        
        if (esNuloOBlanco(nuevoUsuario.getContrasenia()) || nuevoUsuario.getContrasenia().length() < 6) {
            throw new IllegalArgumentException("La contraseña es obligatoria y debe tener al menos 6 caracteres.");
        }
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
        
        System.out.println("Servicio: Usuario validado y procesado correctamente.");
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
	    } else if (usuarioAActualizar.getContrasenia().length() < 6) {
	        throw new IllegalArgumentException("Si desea cambiar la contraseña, debe tener al menos 6 caracteres.");
	    } else {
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
	    System.out.println("Servicio: Usuario " + usuarioAActualizar.getNumero() + " validado y actualizado con éxito.");
	}

	// Siempre devolvemos el mensaje generico para evitar ataque de fuerza bruta.
	public Usuario autenticar(String nombreUsuario, String contraseniaPlana) {
        if (esNuloOBlanco(nombreUsuario) || esNuloOBlanco(contraseniaPlana)) {
            throw new IllegalArgumentException("Debe ingresar usuario y contraseña.");
        }

        Usuario usuario = usuarioRepository.buscarPorNombreUsuario(nombreUsuario);
        
        // Si el usuario no existe o la contraseña encriptada no coincide con la plana
        if (usuario == null || usuario.getFechaBaja() != null ||
        	    !BCrypt.checkpw(contraseniaPlana, usuario.getContrasenia())) {
        	    throw new IllegalArgumentException("Credenciales incorrectas o usuario inactivo.");
        	}

        System.out.println("Servicio: Login exitoso para el usuario " + usuario.getNombreUsuario());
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
        
        System.out.println("Servicio: Nuevo CLIENTE registrado exitosamente desde la web pública.");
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

	    String token = UUID.randomUUID().toString();
	    LocalDateTime expiracion = LocalDateTime.now(ZONA_AR).plusMinutes(15);

	    usuario.setTokenRecuperacion(token);
	    usuario.setTokenExpiracion(expiracion);
	    usuarioRepository.actualizar(usuario.getNumero() , usuario);

	    String enlace = urlBase + "/restablecer-clave?token=" + token;
	    notificacionService.enviarRecuperacionContrasenia(usuario, enlace);
	}

	public boolean esTokenRecuperacionValido(String token) {
	    if (esNuloOBlanco(token)) {
	        return false;
	    }
	    Usuario usuario = usuarioRepository.buscarPorTokenRecuperacion(token.trim());
	    if (usuario == null || usuario.getFechaBaja() != null || usuario.getTokenExpiracion() == null) {
	        return false;
	    }
	    return !LocalDateTime.now(ZONA_AR).isAfter(usuario.getTokenExpiracion());
	}

	public void restablecerContrasenia(String token, String nuevaContrasenia, String confirmarContrasenia) {
	    if (esNuloOBlanco(token)) {
	        throw new IllegalArgumentException("El enlace de recuperación es inválido.");
	    }

	    Usuario usuario = usuarioRepository.buscarPorTokenRecuperacion(token.trim());
	    LocalDateTime ahora = LocalDateTime.now(ZONA_AR);

	    if (usuario == null || usuario.getFechaBaja() != null
	            || usuario.getTokenExpiracion() == null
	            || ahora.isAfter(usuario.getTokenExpiracion())) {
	        throw new IllegalArgumentException("El enlace de recuperación expiró o ya fue utilizado. Solicitá uno nuevo.");
	    }

	    if (esNuloOBlanco(nuevaContrasenia) || nuevaContrasenia.length() < 6) {
	        throw new IllegalArgumentException("La nueva contraseña debe tener al menos 6 caracteres.");
	    }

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
