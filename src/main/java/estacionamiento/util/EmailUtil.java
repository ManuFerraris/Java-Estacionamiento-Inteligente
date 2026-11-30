package estacionamiento.util;

import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.Multipart;
import jakarta.mail.util.ByteArrayDataSource;

import java.io.InputStream;
import java.util.Properties;

public class EmailUtil {
    
	private static final String CORREO_REMITENTE = obtenerConfig("MAIL_REMITENTE", "mail.remitente");
    private static final String PASSWORD_APP = obtenerConfig("MAIL_PASSWORD", "mail.password");

    private static String obtenerConfig(String envKey, String propKey) {
        //Variable de entorno (Clever Cloud)
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.trim().isEmpty()) {
            return envVal;
        }
        // config.properties (Local en Eclipse)
        try (InputStream input = EmailUtil.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (input != null) {
                Properties props = new Properties();
                props.load(input);
                return props.getProperty(propKey);
            }
        } catch (Exception e) {
            AppLogger.error("Error leyendo config.properties para la clave: " + propKey, e);
        }
        return null;
    }
    
    private static Session crearSesion() {
    	// Configuraciones para el servidor SMTP de Gmail
        Properties props = new Properties();
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.ssl.trust", "smtp.gmail.com");

        // Autenticación de la sesión
        return Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(CORREO_REMITENTE, PASSWORD_APP);
            }
        });
    }
    
    public static void enviarCorreo(String destinatario, String asunto, String cuerpo) throws MessagingException {
        
    	Session session = crearSesion();

        // Armado del paquete (El correo en sí)
        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(CORREO_REMITENTE));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destinatario));
        message.setSubject(asunto);
        message.setText(cuerpo);

        Transport.send(message);
    }
    
    public static void enviarCorreoConQr(String destinatario, String asunto, String cuerpoHtml, byte[] qrPng, String nombreArchivo) throws MessagingException {
        Session session = crearSesion();

        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(CORREO_REMITENTE));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(destinatario));
        message.setSubject(asunto);

        // Parte 1: Cuerpo HTML que referencia a la imagen interna por su Content-ID (cid:qrPase)
        MimeBodyPart parteHtml = new MimeBodyPart();
        parteHtml.setContent(cuerpoHtml, "text/html; charset=UTF-8");

        // Parte 2: Imagen PNG del QR viajando dentro del mismo correo (disponible sin internet)
        MimeBodyPart parteImagen = new MimeBodyPart();
        DataSource ds = new ByteArrayDataSource(qrPng, "image/png");
        parteImagen.setDataHandler(new DataHandler(ds));
        parteImagen.setHeader("Content-ID", "<qrPase>");
        parteImagen.setDisposition(MimeBodyPart.INLINE);
        parteImagen.setFileName(nombreArchivo);

        Multipart multipart = new MimeMultipart("related");
        multipart.addBodyPart(parteHtml);
        multipart.addBodyPart(parteImagen);

        message.setContent(multipart);
        Transport.send(message);
    }
}
