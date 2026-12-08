package estacionamiento.servlet;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Properties;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mercadopago.client.merchantorder.MerchantOrderClient;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.core.MPRequestOptions;
import com.mercadopago.resources.merchantorder.MerchantOrder;
import com.mercadopago.resources.payment.Payment;

import estacionamiento.util.MercadoPagoWebhookValidator;
import estacionamiento.util.MercadoPagoWebhookValidator.InvalidSignatureException;

import estacionamiento.domain.EstadoPago;
import estacionamiento.repository.mysql.PagoRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.service.PagoService;
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.util.AppLogger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/webhook-mp")
public class WebhookMercadoPagoServlet extends HttpServlet {
	
	private static final long serialVersionUID = 1L;
	private static final Duration SIGNATURE_TOLERANCE = Duration.ofMinutes(5);
	
    private PagoService pagoService;
    private PagoSuscripcionService pagoSuscripcionService;
    private String mpAccessToken;
    private String mpWebhookSecret;
    private final Object webhookLock = new Object(); // Por si llegan dos notificaciones juntas, un hilo espera a que el otro se procese y evitamos dos consultas
    
    @Override
    public void init() throws ServletException {
        this.pagoService = new PagoService(new PagoRepositoryMySQL());
        this.pagoSuscripcionService = new PagoSuscripcionService(new PagoSuscripcionRepositoryMySQL());
        
        try {
            Properties props = new Properties();
            try (InputStream input = getClass().getClassLoader().getResourceAsStream("config.properties")) {
                if (input != null) {
                    props.load(input);
                }
            }
            
            this.mpAccessToken = cargarConfig(props, "mercadopago.access.token", "MP_ACCESS_TOKEN");
            this.mpWebhookSecret = cargarConfig(props, "mercadopago.webhook.secret", "MP_WEBHOOK_SECRET");
            
            if (this.mpAccessToken == null) {
            	AppLogger.info("[ADVERTENCIA WEBHOOK] No se encontró el Access Token de Mercado Pago.");
            }
            if (this.mpWebhookSecret == null) {
            	AppLogger.info("[ADVERTENCIA WEBHOOK] No se encontró MP_WEBHOOK_SECRET. Todas las notificaciones serán rechazadas.");
            }
            
        } catch (Exception e) {
        	AppLogger.error("No se pudo cargar el archivo de configuración o el token de Mercado Pago", e);
        }
    }
    
    private String cargarConfig(Properties props, String propKey, String envKey) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.trim().isEmpty()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        return (propVal != null && !propVal.trim().isEmpty()) ? propVal.trim() : null;
    }
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {

        String xSignature = request.getHeader("x-signature");
        String xRequestId = request.getHeader("x-request-id");
        String queryDataId = request.getParameter("data.id");
        if (queryDataId == null || queryDataId.trim().isEmpty()) {
            queryDataId = request.getParameter("id");
        }

        // 0. Fail-closed: si falta la clave secreta en el servidor, rechazamos antes de hacer nada
        if (this.mpWebhookSecret == null) {
            AppLogger.error("MP_WEBHOOK_SECRET no configurado; se rechaza webhook [x-request-id=" + xRequestId + "]",
                    new IllegalStateException("Falta MP_WEBHOOK_SECRET"));
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }

        // 1. Validación criptográfica HMAC-SHA256 local (antes de leer body o llamar a la API de MP)
        try {
            MercadoPagoWebhookValidator.validate(
                    xSignature,
                    xRequestId,
                    queryDataId,
                    this.mpWebhookSecret,
                    SIGNATURE_TOLERANCE
            );
        } catch (InvalidSignatureException e) {
            AppLogger.error("Firma de webhook MP inválida [x-request-id=" + xRequestId + "]: " + e.getMessage(), e);
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        response.setStatus(HttpServletResponse.SC_OK);

        try {
            // 2. Extracción priorizando parámetros URL (sin permitir que el body pise el data.id firmado)
            String eventType = request.getParameter("type");
            if (eventType == null) {
                eventType = request.getParameter("topic");
            }

            String paymentIdStr = (queryDataId != null && !queryDataId.trim().isEmpty())
                    ? queryDataId.trim() : null;

            // 3. Fallback: leer JSON solo para completar datos faltantes
            if (eventType == null || paymentIdStr == null) {
                StringBuilder sb = new StringBuilder();
                BufferedReader reader = request.getReader();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                String payload = sb.toString();

                if (!payload.trim().isEmpty()) {
                    JsonObject jsonObject = JsonParser.parseString(payload).getAsJsonObject();
                    if (eventType == null) {
                        eventType = jsonObject.has("type") ? jsonObject.get("type").getAsString() :
                                   (jsonObject.has("topic") ? jsonObject.get("topic").getAsString() : null);
                    }
                    if (paymentIdStr == null) {
                        if (jsonObject.has("data") && jsonObject.getAsJsonObject("data").has("id")) {
                            paymentIdStr = jsonObject.getAsJsonObject("data").get("id").getAsString();
                        } else if (jsonObject.has("resource")) {
                            String resourceUrl = jsonObject.get("resource").getAsString();
                            paymentIdStr = resourceUrl.substring(resourceUrl.lastIndexOf('/') + 1);
                        }
                    }
                }
            }

            Long paymentId = null;

            // 4. Resolución del ID de pago
            if ("payment".equals(eventType) && paymentIdStr != null) {
                paymentId = Long.parseLong(paymentIdStr);
            } else if ("merchant_order".equals(eventType) && paymentIdStr != null) {
                System.out.println("[WEBHOOK] Procesando Orden Comercial para extraer el pago asociado...");
                MerchantOrderClient orderClient = new MerchantOrderClient();
                MPRequestOptions options = MPRequestOptions.builder()
                        .accessToken(this.mpAccessToken)
                        .build();

                MerchantOrder order = orderClient.get(Long.parseLong(paymentIdStr), options);

                if (order != null && order.getPayments() != null) {
                    for (var pay : order.getPayments()) {
                        if (pay.getStatus() != null && "approved".equals(pay.getStatus().toString())) {
                            paymentId = pay.getId();
                            break;
                        }
                    }
                }
            }

            // 5. Consulta oficial a la API de MP y actualización local
            if (paymentId != null) {
                synchronized (webhookLock) {

                    PaymentClient client = new PaymentClient();
                    MPRequestOptions options = MPRequestOptions.builder()
                            .accessToken(this.mpAccessToken)
                            .build();

                    Payment payment = client.get(paymentId, options);

                    if (payment != null && payment.getExternalReference() != null) {
                        String refExterna = payment.getExternalReference();
                        String estadoMp = payment.getStatus();

                        if (refExterna.startsWith("SUSC_")) {
                            Integer idPagoSuscripcion = Integer.parseInt(refExterna.replace("SUSC_", ""));
                            if ("approved".equals(estadoMp)) {
                                pagoSuscripcionService.registrarCobroMercadoPago(idPagoSuscripcion, paymentId.toString());
                            }
                        } else if (refExterna.startsWith("RES_") || refExterna.matches("\\d+")) {
                            String idReservaLimpiado = refExterna.replace("RES_", "");
                            Integer idPagoLocal = Integer.parseInt(idReservaLimpiado);
                            if ("approved".equals(estadoMp)) {
                                pagoService.actualizarEstado(idPagoLocal, EstadoPago.APROBADO, paymentId.toString());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            AppLogger.error("Excepción fatal detectada durante el procesamiento del Webhook de Mercado Pago", e);
        }
    }
}
