package estacionamiento.service;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.Pago;
import estacionamiento.domain.TipoPago;
import estacionamiento.repository.PagoRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.math.BigDecimal;

public class PagoService {

	private final PagoRepository pagoRepository;
	
	public PagoService(PagoRepository pagoRepository) {
		this.pagoRepository = pagoRepository;
	} 
	
	public void registrarPago(Pago nuevoPago) {
        if (nuevoPago == null) {
            throw new IllegalArgumentException("No se puede registrar un pago nulo.");
        }

        // El monto debe ser mayor a cero
        if (nuevoPago.getMonto() == null || nuevoPago.getMonto().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El monto del pago no puede ser negativo.");
        }

        // Flexibilidad para MP: Si el pago está APROBADO, sí o sí debe tener un tipo de pago asociado.
        // Si está PENDIENTE (recién generado para Mercado Pago), permitimos que sea nulo momentáneamente.
        if ( (EstadoPago.APROBADO == nuevoPago.getEstado() ) && nuevoPago.getTipoPago() == null) {
            throw new IllegalArgumentException("Se debe especificar un tipo de pago válido para pagos aprobados.");
        }

        // La fecha no puede ser en el futuro extremo
        if (nuevoPago.getFechaHora() != null && nuevoPago.getFechaHora().isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new IllegalArgumentException("La fecha del pago no puede ser futura.");
        }

        // Asignamos fecha por defecto si viene nula en la creación
        if (nuevoPago.getFechaHora() == null) {
            nuevoPago.setFechaHora(LocalDateTime.now());
        }

        pagoRepository.guardar(nuevoPago);
        System.out.println("Servicio: Pago validado y persistido correctamente. Estado: " + nuevoPago.getEstado());
    }

	public void actualizarPago(Integer numeroPago, Pago pagoActualizado) {
        if (numeroPago == null || pagoActualizado == null) {
            throw new IllegalArgumentException("El pago a actualizar no puede ser nulo.");
        }

        // Validación estricta: Si el Webhook de MP o el empleado lo pasa a APROBADO, 
        // tiene que quedar registrado cómo se pagó (MP, Efectivo, etc.)
        if (EstadoPago.APROBADO.equals(pagoActualizado.getEstado()) && pagoActualizado.getTipoPago() == null) {
            throw new IllegalArgumentException("Un pago aprobado debe tener un tipo de pago asignado.");
        }

        // Interesante, si tuviéramos lógica extra, como enviar factura por mail al aprobarse, iría aca.
        pagoRepository.actualizar(pagoActualizado);
        System.out.println("Servicio: Pago ID " + numeroPago + " actualizado al estado " + pagoActualizado.getEstado());
    }
	
    public Pago buscarPago(int id) {
        return pagoRepository.buscarPorClave(id);
    }
    
    public Pago buscarPagoDeUsuario(Integer idPago, Integer idUsuario) {
        if (idPago == null || idUsuario == null) {
            throw new IllegalArgumentException("Los datos del pago son inválidos.");
        }

        Pago pago = pagoRepository.buscarPorClave(idPago);

        if (pago == null || !pagoRepository.perteneceAlUsuario(idPago, idUsuario)) {
            throw new IllegalArgumentException("El pago no existe o no pertenece al usuario.");
        }

        return pago;
    }
    
    public void actualizarEstado(Integer idPagoLocal, EstadoPago estado, String paymentId) {
    	Pago pagoAActualizar = buscarPago(idPagoLocal);
    	if(pagoAActualizar == null) {
    		throw new IllegalArgumentException("No se ha encontrado el pago a actualizar.");
    	}
    	
    	boolean tieneNuevoPaymentId = paymentId != null && !paymentId.trim().isEmpty() && !paymentId.equals("null");
    	
    	boolean mismoEstado = pagoAActualizar.getEstado() == estado;
    	boolean mismoPaymentId = !tieneNuevoPaymentId || paymentId.equals(pagoAActualizar.getIdTransaccionMp());
    	if (mismoEstado && mismoPaymentId) {
            return;
        }
    	
    	pagoAActualizar.setEstado(estado);
    	if (tieneNuevoPaymentId) {
    	    pagoAActualizar.setIdTransaccionMp(paymentId);
    	    pagoAActualizar.setTipoPago(TipoPago.MERCADO_PAGO);
    	}
    	if (estado == EstadoPago.APROBADO) {
            pagoAActualizar.setFechaHora(LocalDateTime.now(ZoneId.of("America/Argentina/Buenos_Aires")));
        }
    	pagoRepository.actualizar(pagoAActualizar);
    	
    }
    
    public Pago obtenerPagoPendienteDeUsuario(Integer idPago, Integer idUsuario) {
        Pago pago = buscarPagoDeUsuario(idPago, idUsuario);
        if (pago.getEstado() != EstadoPago.PENDIENTE) {
            throw new IllegalArgumentException("El pago seleccionado ya se encuentra abonado o no está disponible para pagar.");
        }
        return pago;
    }

    public Pago registrarPagoPorMonto(BigDecimal monto) {
        if (monto == null || monto.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El monto del pago no puede ser negativo.");
        }

        Pago nuevoPago = new Pago();
        nuevoPago.setMonto(monto);

        if (monto.compareTo(BigDecimal.ZERO) == 0) {
            nuevoPago.setEstado(EstadoPago.APROBADO);
            nuevoPago.setTipoPago(TipoPago.BONIFICADO);
        } else {
            nuevoPago.setEstado(EstadoPago.PENDIENTE);
        }

        registrarPago(nuevoPago);
        return nuevoPago;
    }

    public boolean esBonificado(Pago pago) {
        return pago != null && pago.getTipoPago() == TipoPago.BONIFICADO;
    }
}