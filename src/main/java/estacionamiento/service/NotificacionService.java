package estacionamiento.service;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;
import estacionamiento.util.AppLogger;
import estacionamiento.util.EmailUtil;
import estacionamiento.util.QrSignatureUtil;
import estacionamiento.util.QrUtil;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class NotificacionService {
	
	private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm 'hs'");

	private void enviarCorreoAsync(String correoDestino, String asunto, String cuerpo, String contexto) {
		
		if (correoDestino == null || correoDestino.trim().isEmpty()) {
	        AppLogger.error("Omitido envío de correo (" + contexto + "): destinatario vacío.", null);
	        return;
	    }
		CompletableFuture.runAsync(() -> {
	        try {
	            AppLogger.info("Enviando correo [" + contexto + "] a: " + correoDestino);
	            EmailUtil.enviarCorreo(correoDestino, asunto, cuerpo);
	        } catch (Throwable t) {
	        	Exception ex = (t instanceof Exception) ? (Exception) t : new Exception(t);
	        	AppLogger.error("Falló el envío de correo [" + contexto + "] a " + correoDestino, ex);
	        }
	    });
	}
	
	// Para enviar el codigo QR
	private void enviarCorreoConQrAsync(String correoDestino, String asunto, String cuerpoHtml, String contenidoQr, String nombreArchivo, String contexto) {
	    if (correoDestino == null || correoDestino.trim().isEmpty()) {
	        AppLogger.error("Omitido envío de correo con QR (" + contexto + "): destinatario vacío.", null);
	        return;
	    }

	    CompletableFuture.runAsync(() -> {
	        try {
	            AppLogger.info("Generando QR y enviando correo [" + contexto + "] a: " + correoDestino);
	            byte[] qrPng = QrUtil.generarQrPng(contenidoQr, 280);
	            EmailUtil.enviarCorreoConQr(correoDestino, asunto, cuerpoHtml, qrPng, nombreArchivo);
	        } catch (Throwable t) {
	            Exception ex = (t instanceof Exception) ? (Exception) t : new Exception(t);
	            AppLogger.error("Falló el envío de correo con QR [" + contexto + "] a " + correoDestino, ex);
	        }
	    });
	}
	
    public void enviarConfirmacionReserva(Reserva reserva) {
    	
    	if(reserva == null) {
			throw new IllegalArgumentException("No se encontro la reserva para notificar");
		}
    	
    	String correoDestino = reserva.getUsuario().getMail();
        String nombre = reserva.getUsuario().getNombre();
        String patente = reserva.getId().getPatenteVehiculo();
        String direccion = reserva.getLugar().getCochera().getDireccion();

        LocalDateTime desde = reserva.getId().getFechaDesde();
        LocalDateTime hasta = reserva.getFechaHastaTentativa();

        String fechaIngresoStr = desde.format(FORMATO_FECHA);
        String fechaSalidaStr = hasta.format(FORMATO_FECHA);

        // 1. Armamos el Asunto
        String asunto = "Confirmación de Reserva - MR Estacionamiento (" + patente + ")";
        
        // 2. Armamos el Cuerpo Base
        String cuerpo = "Hola " + nombre + ",\n\n"
                + "Tu lugar ha sido reservado exitosamente.\n\n"
                + "Detalles de tu estadía:\n"
                + "- Cochera: " + direccion + "\n"
                + "- Vehículo: " + patente + "\n"
                + "- Ingreso: " + fechaIngresoStr + "\n"
                + "- Salida estimada: " + fechaSalidaStr + "\n\n";

        // 3. Validación Nocturna
        LocalDateTime siguienteMedianoche = desde.toLocalDate().plusDays(1).atStartOfDay();
        boolean tocaNoche = (desde.getHour() < 6) || !hasta.isBefore(siguienteMedianoche);

        if (tocaNoche) {
            cuerpo += "--- INSTRUCCIONES DE ACCESO NOCTURNO ---\n"
                    + "Tu reserva abarca el horario de guardia nocturna (00:00 a 06:00 hs).\n"
                    + "IMPORTANTE: Durante este horario, la terminal física puede encontrarse sin atención de operarios. "
                    + "Si al llegar la barrera está cerrada, deberás acercar tu código QR al lector automático "
                    + "para validar tu entrada o salida.\n\n"
                    + "Si tenés demoras y superás tu horario de salida durante la madrugada, el recargo se generará automáticamente "
                    + "y se facturará a través del sistema municipal de multas y patentes.\n\n";
        }

        cuerpo += "Gracias por usar la red de cocheras municipales.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        // 4. Disparo Asíncrono sin qr
        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Confirmación de Reserva");
        
        // Armamos la cadena firmada HMAC-SHA256 que lee la barrera (Patente|Usuario|TipoEstadia|FechaDesde|HMAC16)
        String cadenaQR = QrSignatureUtil.firmarQrReserva(
                patente,
                reserva.getId().getNumeroUsuario(),
                reserva.getId().getNumeroTipoEstadia(),
                desde
        );

        String cuerpoHtml = "<div style='font-family: Arial, sans-serif; color: #222; max-width: 600px;'>"
                + "<p style='line-height: 1.5;'>" + cuerpo.replace("\n", "<br>") + "</p>"
                + "<div style='margin: 20px 0; padding: 18px; border: 1px solid #dee2e6; border-radius: 12px; text-align: center; background-color: #f8f9fa;'>"
                + "<p style='margin: 0 0 10px 0; font-weight: bold; color: #0d6efd;'>Tu Pase de Acceso QR (disponible sin internet)</p>"
                + "<img src='cid:qrPase' alt='Pase QR de Reserva' style='width: 220px; height: 220px; border: 1px solid #ccc; border-radius: 8px; background: #fff;' />"
                + "<p style='margin: 10px 0 0 0; font-size: 12px; color: #6c757d;'>Presentá este código en el lector de la barrera al ingresar y al salir.</p>"
                + "</div>"
                + "</div>";

        String nombreArchivo = "Pase-QR-" + patente + ".png";

        // 5. Disparo Asíncrono con QR incrustado
        enviarCorreoConQrAsync(correoDestino, asunto, cuerpoHtml, cadenaQR, nombreArchivo, "Confirmación de Reserva con QR");
    }
    
    public void enviarAvisoIngreso(Usuario usuario, Vehiculo vehiculo, LocalDateTime fechaHora) {
    	
       	if(usuario == null) {
    		throw new IllegalArgumentException("No se encontro el usuario para notificar");
    	}
        	
        if(vehiculo == null) {
    		throw new IllegalArgumentException("No se encontro el vehiculo");
   		}
        
    	String correoDestino = usuario.getMail();
    	String fechaFormateada = fechaHora.format(FORMATO_FECHA);
        String asunto = "Seguridad MR Estacionamiento: Ingreso Registrado";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n" +
                "Te informamos que el vehículo con patente " + vehiculo.getPatente() + 
                " acaba de ingresar a nuestra cochera el " + fechaFormateada + ".\n\n" +
                "Si no fuiste vos, comunicate urgente con la administración.\n\n" +
                "Saludos,\n" + 
                "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Aviso de Ingreso");
    }

    public void enviarAvisoSalida(Usuario usuario, Vehiculo vehiculo, LocalDateTime fechaHora) {
    	
    	if(usuario == null) {
			throw new IllegalArgumentException("No se encontro el usuario para notificar");
		}
    	
    	if(vehiculo == null) {
			throw new IllegalArgumentException("No se encontro el vehiculo");
		}
    	
    	String correoDestino = usuario.getMail();
    	String fechaFormateada = fechaHora.format(FORMATO_FECHA);
        String asunto = "Seguridad MR Estacionamiento: Salida Registrada";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n" +
                "Te informamos que el vehículo con patente " + vehiculo.getPatente() + 
                " se ha retirado de la cochera el " + fechaFormateada + ".\n\n" +
                "¡Gracias por elegirnos!";

        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Aviso de Salida");
    }

    public void enviarRecordatorioEstadia(Usuario usuario, Reserva reserva) {
		
    	if(reserva == null) {
			throw new IllegalArgumentException("No se encontro la reserva para notificar");
		}
		
		if(usuario == null) {
			throw new IllegalArgumentException("No se encontro el usuario para notificar");
		}
		
		String correoDestino = usuario.getMail();
        String asunto = "Aviso MR Estacionamiento: Tu tiempo de estadía está por finalizar";
        
        String horaVencimiento = reserva.getFechaHastaTentativa().format(DateTimeFormatter.ofPattern("HH:mm"));
        String patente = reserva.getId().getPatenteVehiculo();

        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n" +
                "Te recordamos que el tiempo prepagado para tu vehículo patente " + patente + 
                " finaliza a las " + horaVencimiento + " hs.\n\n" +
                "Si necesitás quedarte más tiempo, recordá que podés extender tu estadía ingresando a la sección 'Mis Reservas' en nuestra aplicación para evitar recargos en la barrera de salida.\n\n" +
                "¡Gracias por elegirnos!";

        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Recordatorio de Estadia");
	}

	public void enviarAlertaTolerancia(Usuario usuario, Reserva reserva) {
		
		if(reserva == null) {
			throw new IllegalArgumentException("No se encontro la reserva para notificar");
		}
		
		if(usuario == null) {
			throw new IllegalArgumentException("No se encontro el usuario para notificar");
		}
		
		String correoDestino = usuario.getMail();
        String asunto = "Alerta MR Estacionamiento: Tu reserva está por expirar";
        
        String horaDesde = reserva.getId().getFechaDesde().format(DateTimeFormatter.ofPattern("HH:mm"));
        String patente = reserva.getId().getPatenteVehiculo();
        
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n" +
                "Notamos que aún no ingresaste al predio con tu vehículo patente " + patente + ".\n\n" +
                "Tu horario de reserva inició a las " + horaDesde + " hs. Te avisamos que el plazo máximo de tolerancia está a punto de agotarse (restan 5 minutos).\n\n" +
                "Si no ingresás o no extendés tu reserva desde la app antes de que finalice el tiempo, el sistema la cancelará automáticamente y se liberará el lugar.\n\n" +
                "¡Te estamos esperando!";

        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Alerta de tolerancia");
	}
	
	public void enviarNotificacionCancelacion(Reserva reserva) {
		enviarNotificacionCancelacion(reserva, false, BigDecimal.ZERO);
	}

	public void enviarNotificacionCancelacion(Reserva reserva, boolean seniaReembolsable, BigDecimal montoReembolsable) {
		
		if(reserva == null) {
			throw new IllegalArgumentException("No se encontro la reserva para notificar");
		}

		String emailDestino = reserva.getUsuario().getMail();
		String nombreUsuario = reserva.getUsuario().getNombre();
		String apellidoUsuario = reserva.getUsuario().getApellido();
		
		String fechaFormateada = reserva.getId().getFechaDesde().format(FORMATO_FECHA);
		String patente = reserva.getId().getPatenteVehiculo();

		String detalleSenia;
		if (seniaReembolsable && montoReembolsable != null && montoReembolsable.compareTo(BigDecimal.ZERO) > 0) {
			detalleSenia = "Por contar con una suscripción activa y haber cancelado con al menos 24 horas de anticipación, "
					+ "tu seña abonada de $" + montoReembolsable + " quedó marcada como REEMBOLSABLE / SALDO A FAVOR.\n\n";
		} else {
			detalleSenia = "Recordá que, por políticas de la Municipalidad, la seña abonada no es reembolsable "
					+ "(el beneficio de seña reembolsable aplica únicamente a clientes con suscripción activa que cancelan con al menos 24 hs de anticipación).\n\n";
		}
		
		String asunto = "Confirmación de Cancelación de Reserva - " + patente; 
	    String cuerpo = "Hola " + nombreUsuario + " " + apellidoUsuario + ",\n\n"
	            + "Te confirmamos que tu reserva para el vehículo " + patente 
	            + " programada para el " + fechaFormateada + " ha sido CANCELADA a tu solicitud.\n\n"
	            + "El lugar asignado ya fue liberado para otro ciudadano. "
	            + detalleSenia
	            + "Saludos,\n"
	            + "Municipalidad de Rosario - Estacionamiento Inteligente";
	   
	    enviarCorreoAsync(emailDestino, asunto, cuerpo, "Notificar Cancelacion");
	}
	
    public void notificarCancelacionPorFaltaDePago(Reserva reserva) {
    	
    	if(reserva == null) {
			throw new IllegalArgumentException("No se encontro la reserva para notificar");
		}
    	
        String correoDestino = reserva.getUsuario().getMail();
        String fechaFormateada = reserva.getId().getFechaDesde().format(FORMATO_FECHA);
        String patente = reserva.getId().getPatenteVehiculo();
        String nombre = reserva.getUsuario().getNombre();
        String apellido = reserva.getUsuario().getApellido();
        
        String asunto = "Aviso Importante: Reserva Cancelada por Falta de Pago";
        String cuerpo = "Hola " + nombre + " " + apellido + ",\n\n" +
                "Te informamos que tu reserva para el vehículo " + patente + " " +
                "programada para el " + 
                fechaFormateada + 
                " ha sido CANCELADA.\n\n" +
                "Motivo: El saldo total no fue abonado dentro de la ventana de tiempo permitida " +
                "(hasta 60 minutos antes del ingreso).\n\n" +
                "Por políticas de la Municipalidad, la seña abonada no es reembolsable. " +
                "El lugar ha sido liberado para otro ciudadano.\n\n" +
                "Saludos,\n" +
                "Municipalidad de Rosario - Estacionamiento Inteligente";
        
        enviarCorreoAsync(correoDestino, asunto, cuerpo, "Notificar Cancelacion Por falta de Pago");
    }
    
    public void enviarRecuperacionContrasenia(Usuario usuario, String enlaceRecuperacion) {
        if (usuario == null) {
            throw new IllegalArgumentException("No se encontró el usuario para enviar la recuperación.");
        }

        String asunto = "Recuperación de Contraseña - MR Estacionamiento";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Recibimos una solicitud para restablecer la contraseña de tu cuenta (" + usuario.getNombreUsuario() + ").\n\n"
                + "Ingresá al siguiente enlace para crear una nueva contraseña (válido por los siguentes 15 minutos):\n"
                + enlaceRecuperacion + "\n\n"
                + "Si vos no solicitaste este cambio, podés ignorar este correo. Tu contraseña actual seguirá funcionando sin cambios.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        // Envio al correo principal
        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Recuperación de Contraseña");

        // Si tiene correo de recuperación, tambien mandamos copia 
        String mailAlt = usuario.getMailRecuperacion();
        if (mailAlt != null && !mailAlt.trim().isEmpty() && !mailAlt.trim().equalsIgnoreCase(usuario.getMail())) {
            enviarCorreoAsync(mailAlt.trim(), asunto, cuerpo, "Recuperación de Contraseña (Alternativo)");
        }
    }

    public void enviarAvisoVencimientoProximoSuscripcion(Suscripcion suscripcion, long diasRestantes) {
        if (suscripcion == null || suscripcion.getUsuario() == null) {
            throw new IllegalArgumentException("No se encontró la suscripción o usuario para notificar.");
        }

        Usuario usuario = suscripcion.getUsuario();
        String nombrePlan = (suscripcion.getTipoPlan() != null) ? suscripcion.getTipoPlan().getNombre() : "Suscripción";
        String fechaVencimientoStr = (suscripcion.getFechaHasta() != null)
                ? suscripcion.getFechaHasta().format(FORMATO_FECHA)
                : "-";

        String asunto = "Recordatorio MR Estacionamiento: Tu plan " + nombrePlan + " vence en " + diasRestantes + " día(s)";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Te recordamos que tu ciclo actual del plan " + nombrePlan
                + " finaliza el " + fechaVencimientoStr + " (en " + diasRestantes + " día(s)).\n\n"
                + "Al finalizar el período se renovará automáticamente tu ciclo mensual y se emitirá la factura correspondiente.\n"
                + "Si deseás cambiar o cancelar tu suscripción, podés gestionarlo desde 'Mis Suscripciones'.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Aviso Vencimiento Próximo Suscripción");
    }

    public void enviarAvisoNuevaFacturaSuscripcion(Suscripcion suscripcion, PagoSuscripcion comprobante) {
        if (suscripcion == null || suscripcion.getUsuario() == null || comprobante == null) {
            throw new IllegalArgumentException("Datos incompletos para notificar emisión de factura de suscripción.");
        }

        Usuario usuario = suscripcion.getUsuario();
        String nombrePlan = (suscripcion.getTipoPlan() != null) ? suscripcion.getTipoPlan().getNombre() : "Suscripción";
        String nuevaVigenciaStr = (suscripcion.getFechaHasta() != null)
                ? suscripcion.getFechaHasta().format(FORMATO_FECHA)
                : "-";

        String asunto = "Nueva Factura Disponible - Plan " + nombrePlan + " (MR Estacionamiento)";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Tu suscripción al plan " + nombrePlan + " fue renovada con vigencia hasta el " + nuevaVigenciaStr + ".\n\n"
                + "Detalle del comprobante emitido:\n"
                + "- Importe: $" + comprobante.getMonto() + "\n"
                + "- Estado: PENDIENTE\n"
                + "- Plazo de pago: 5 días corridos desde la emisión\n\n"
                + "Podés abonar tu cuota desde la sección 'Mis Suscripciones' con Mercado Pago o de forma presencial en oficina.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Emisión Factura Suscripción");
    }

    public void enviarAvisoSuscripcionVencida(Suscripcion suscripcion, PagoSuscripcion comprobanteVencido) {
        if (suscripcion == null || suscripcion.getUsuario() == null) {
            throw new IllegalArgumentException("No se encontró la suscripción o usuario para notificar mora.");
        }

        Usuario usuario = suscripcion.getUsuario();
        String nombrePlan = (suscripcion.getTipoPlan() != null) ? suscripcion.getTipoPlan().getNombre() : "Suscripción";
        String montoStr = (comprobanteVencido != null && comprobanteVencido.getMonto() != null)
                ? "$" + comprobanteVencido.getMonto()
                : "pendiente";

        String notaBox = (suscripcion.getTipoPlan() != null && suscripcion.getTipoPlan().isIncluyeBoxMensual())
                ? "Además, el box mensual fijo que tenías asignado fue liberado automáticamente.\n\n"
                : "";

        String asunto = "Suscripción Suspendida por Mora - Plan " + nombrePlan + " (MR Estacionamiento)";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Te informamos que tu suscripción al plan " + nombrePlan
                + " pasó a estado VENCIDA al haberse superado el período de gracia de 5 días corridos sin registrar el pago del comprobante ("
                + montoStr + ").\n\n"
                + notaBox
                + "Mientras la suscripción permanezca vencida, los beneficios asociados al plan estarán suspendidos. "
                + "Para regularizar tu situación, comunicate con la oficina municipal o gestioná una nueva suscripción.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Aviso Suscripción Vencida por Mora");
    }

    public void enviarAvisoUpgradeSuscripcion(
            Suscripcion nuevaSuscripcion,
            String nombrePlanAnterior,
            BigDecimal montoProrrateado,
            long diasRestantes) {
        if (nuevaSuscripcion == null || nuevaSuscripcion.getUsuario() == null) {
            throw new IllegalArgumentException("Datos incompletos para notificar upgrade de suscripción.");
        }

        Usuario usuario = nuevaSuscripcion.getUsuario();
        String nombrePlanNuevo = (nuevaSuscripcion.getTipoPlan() != null)
                ? nuevaSuscripcion.getTipoPlan().getNombre()
                : "Nuevo Plan";
        String vigenciaStr = (nuevaSuscripcion.getFechaHasta() != null)
                ? nuevaSuscripcion.getFechaHasta().format(FORMATO_FECHA)
                : "-";

        boolean tieneCargo = montoProrrateado != null && montoProrrateado.compareTo(BigDecimal.ZERO) > 0;
        String detallePago = tieneCargo
                ? "- Diferencia prorrateada (" + diasRestantes + " días restantes): $" + montoProrrateado
                  + "\n- Estado del comprobante: PENDIENTE (disponible en 'Mis Suscripciones')\n"
                : "- Diferencia a abonar en el ciclo actual: $0.00 (sin cargo adicional)\n";

        String asunto = "Cambio de Plan Aplicado - Ahora tenés " + nombrePlanNuevo + " (MR Estacionamiento)";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Tu cambio de plan de " + (nombrePlanAnterior != null ? nombrePlanAnterior : "tu plan anterior")
                + " a " + nombrePlanNuevo + " ya se encuentra activo.\n\n"
                + "Detalle de la operación:\n"
                + "- Plan vigente: " + nombrePlanNuevo + "\n"
                + "- Vigencia del ciclo actual: hasta el " + vigenciaStr + "\n"
                + detallePago + "\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Aviso Upgrade Suscripción");
    }

    public void enviarAvisoDowngradeProgramado(Suscripcion suscripcionActual, TipoPlan planSiguiente) {
        if (suscripcionActual == null || suscripcionActual.getUsuario() == null || planSiguiente == null) {
            throw new IllegalArgumentException("Datos incompletos para notificar downgrade programado.");
        }

        Usuario usuario = suscripcionActual.getUsuario();
        String nombrePlanActual = (suscripcionActual.getTipoPlan() != null)
                ? suscripcionActual.getTipoPlan().getNombre()
                : "Plan Actual";
        String fechaEfectivaStr = (suscripcionActual.getFechaHasta() != null)
                ? suscripcionActual.getFechaHasta().format(FORMATO_FECHA)
                : "-";

        String asunto = "Cambio de Plan Programado para el Próximo Ciclo (MR Estacionamiento)";
        String cuerpo = "Hola " + usuario.getNombre() + ",\n\n"
                + "Registramos tu solicitud de cambio del plan " + nombrePlanActual
                + " al plan " + planSiguiente.getNombre() + ".\n\n"
                + "Seguís disfrutando todos los beneficios de " + nombrePlanActual
                + " hasta el " + fechaEfectivaStr + ", sin cargos ni devoluciones en el ciclo actual.\n"
                + "Al comenzar el próximo período se activará automáticamente el plan " + planSiguiente.getNombre()
                + " con su tarifa vigente.\n\n"
                + "Si cambiás de opinión, podés cancelar este cambio programado desde 'Mis Suscripciones' antes del cierre del ciclo.\n\n"
                + "Saludos,\n"
                + "Municipalidad de Rosario - Estacionamiento Inteligente";

        enviarCorreoAsync(usuario.getMail(), asunto, cuerpo, "Aviso Downgrade Programado");
    }
}
