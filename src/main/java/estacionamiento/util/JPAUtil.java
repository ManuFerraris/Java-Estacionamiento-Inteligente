package estacionamiento.util;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class JPAUtil {

	// Creamos la factoría una sola vez (Singleton)
    private static final EntityManagerFactory emf = buildEntityManagerFactory();

    private static EntityManagerFactory buildEntityManagerFactory() {
        try {
            Map<String, String> properties = new HashMap<>();
            Properties configLocal = cargarConfigProperties();

            String dbUrl = resolverValor("DB_URL", "db.url", configLocal);
            String dbUser = resolverValor("DB_USER", "db.user", configLocal);
            String dbPassword = resolverValor("DB_PASSWORD", "db.password", configLocal);
            String hbm2ddl = resolverValor("DB_HBM2DDL_AUTO", "db.hbm2ddl.auto", configLocal);

            if (dbUrl == null || dbUser == null || dbPassword == null) {
                throw new IllegalStateException(
                    "Faltan credenciales de base de datos. Configurá DB_URL/DB_USER/DB_PASSWORD o db.url/db.user/db.password en config.properties."
                );
            }

            properties.put("jakarta.persistence.jdbc.url", dbUrl);
            properties.put("jakarta.persistence.jdbc.user", dbUser);
            properties.put("jakarta.persistence.jdbc.password", dbPassword);
            properties.put("hibernate.show_sql", "false");
            properties.put("hibernate.format_sql", "false");
            properties.put("hibernate.hbm2ddl.auto", (hbm2ddl != null) ? hbm2ddl : "none");

            boolean esProduccion = System.getenv("DB_URL") != null && !System.getenv("DB_URL").trim().isEmpty();
            if (esProduccion) {
                properties.put("hibernate.connection.pool_size", "4");
                AppLogger.info("JPA inicializado en modo PRODUCCIÓN (variables de entorno).");
            } else {
                AppLogger.info("JPA inicializado en modo LOCAL (config.properties).");
            }
            
            return Persistence.createEntityManagerFactory("EstacionamientoPU", properties);
            
        } catch (Throwable ex) {
            Exception wrapped = (ex instanceof Exception) ? (Exception) ex : new Exception(ex);
            AppLogger.error("Error crítico al inicializar el EntityManagerFactory", wrapped);
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static Properties cargarConfigProperties() {
        Properties props = new Properties();
        try (InputStream input = JPAUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                props.load(input);
            }
        } catch (Exception e) {
            AppLogger.error("No se pudo leer config.properties en JPAUtil", e);
        }
        return props;
    }

    private static String resolverValor(String envName, String propName, Properties configLocal) {
        String envVal = System.getenv(envName);
        if (envVal != null && !envVal.trim().isEmpty()) {
            return envVal.trim();
        }
        if (configLocal != null) {
            String propVal = configLocal.getProperty(propName);
            if (propVal != null && !propVal.trim().isEmpty()) {
                return propVal.trim();
            }
        }
        return null;
    }

    public static EntityManagerFactory getEntityManagerFactory() {
        return emf;
    }
    
    public static void shutdown() {
        if (emf != null && emf.isOpen()) {
            emf.close();
        }
    }
	
}
