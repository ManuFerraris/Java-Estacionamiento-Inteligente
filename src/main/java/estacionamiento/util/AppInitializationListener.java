package estacionamiento.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.service.UsuarioService;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;

@WebListener
public class AppInitializationListener implements ServletContextListener {

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        AppLogger.info("Inicializando contexto y ejecutando seed de usuarios...");

        try {
            // Seed inicial deshabilitado en producción; las cuentas operativas se gestionan
            // desde la base de datos o variables de entorno, nunca con claves hardcodeadas.
        } catch (Exception e) {
            AppLogger.error("Error crítico al ejecutar el seed de usuarios iniciales", e);
        }
    }

    private void crearUsuarioSiNoExiste(UsuarioService service, String username, String nombre, String apellido, String telefono, String direccion, String mail, String password, RolesUsuario rol) {
    	try {
            if (!service.existeUsuario(username)) {
                Usuario u = new Usuario();
                u.setNombreUsuario(username);
                u.setNombre(nombre);
                u.setApellido(apellido);
                u.setNumeroTelefono(telefono); // Agregado
                u.setDireccion(direccion);     // Agregado
                u.setMail(mail);
                u.setContrasenia(password); 
                u.setRol(rol);
                
                if (rol == RolesUsuario.CLIENTE) {
                    service.registrarCliente(u);
                } else {
                    service.registrarUsuario(u);
                }
                AppLogger.info("Usuario seed creado correctamente: [" + username + "] con rol [" + rol + "]");
            } else {
                AppLogger.info("El usuario seed [" + username + "] ya existe en BD. Se omite su creación.");
            }
        } catch (Exception e) {
            AppLogger.error("Fallo al verificar o persistir el usuario seed: " + username, e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        AppLogger.info("Apagando la aplicación y destruyendo el contexto...");
    }
}