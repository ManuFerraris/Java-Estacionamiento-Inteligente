package estacionamiento.repository.memoria;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.repository.SuscripcionRepository;

public class SuscripcionRepositoryMemoria implements SuscripcionRepository {

    private List<Suscripcion> baseDeDatosMemoria;

    public SuscripcionRepositoryMemoria() {
        this.baseDeDatosMemoria = new ArrayList<>();
    }

    @Override
    public List<Suscripcion> obtenerTodas() {
        return this.baseDeDatosMemoria;
    }
    
    @Override
    public Suscripcion buscarPorClave(SuscripcionId id) {
        for (Suscripcion s : this.baseDeDatosMemoria) {
            // Aprovechamos tu excelente método equals() en SuscripcionId
            if (s.getId().equals(id)) {
                return s;
            }
        }
        return null;
    }

    @Override
    public void guardar(Suscripcion suscripcion) {
        if (buscarPorClave(suscripcion.getId()) != null) {
            throw new IllegalArgumentException("Ya existe una suscripción idéntica en esa fecha para este usuario y plan.");
        }
        
        this.baseDeDatosMemoria.add(suscripcion);
        System.out.println("Memoria: Suscripción guardada. Usuario ID: " + suscripcion.getId().getNumero() 
                + " | Plan ID: " + suscripcion.getId().getCodigo());
    }

    @Override
    public void actualizar(Suscripcion suscripcion) {
        Suscripcion existente = buscarPorClave(suscripcion.getId());

        if (existente != null) {
            existente.setEstado(suscripcion.getEstado());
            existente.setFechaHasta(suscripcion.getFechaHasta());
            existente.setUltimoAvisoCicloHasta(suscripcion.getUltimoAvisoCicloHasta());
            existente.setTipoPlanSiguiente(suscripcion.getTipoPlanSiguiente());
            existente.setCocheraFija(suscripcion.getCocheraFija());
            existente.setLugarFijo(suscripcion.getLugarFijo());
            System.out.println("Memoria: Suscripción actualizada con éxito.");
        } else {
            throw new IllegalArgumentException("No se puede actualizar. No se encontró la suscripción.");
        }
    }

    // ¡Este es el método vital para la regla de negocio del "Upgrade"!
    @Override
    public Suscripcion buscarActivaPorUsuario(int numeroUsuario) {
        for (Suscripcion s : this.baseDeDatosMemoria) {
            if (s.getId().getNumero() == numeroUsuario && s.getEstado() == EstadoSuscripcion.ACTIVA) {
                return s; // Retorna la única suscripción activa que encuentre
            }
        }
        return null; // Retorna null si el usuario no tiene ninguna activa
    }

    @Override
    public List<Suscripcion> obtenerPorEstado(EstadoSuscripcion estado) {
        return this.baseDeDatosMemoria.stream()
                .filter(s -> s.getEstado() == estado)
                .toList();
    }

    @Override
    public Suscripcion buscarUltimaPorUsuario(int numeroUsuario) {
        return this.baseDeDatosMemoria.stream()
                .filter(s -> s.getId() != null && s.getId().getNumero() == numeroUsuario)
                .max(Comparator.comparing(s -> s.getId().getFechaDesde()))
                .orElse(null);
    }

    @Override
    public boolean estaLugarAsignadoAMensualistaActivo(int codigoLugar) {
        return this.baseDeDatosMemoria.stream()
                .anyMatch(s -> s.getEstado() == EstadoSuscripcion.ACTIVA
                        && s.getLugarFijo() != null
                        && s.getLugarFijo().getCodigo() != null
                        && s.getLugarFijo().getCodigo().equals(codigoLugar));
    }

    @Override
    public List<Suscripcion> obtenerMensualistasActivosPorCochera(int codigoCochera) {
        return this.baseDeDatosMemoria.stream()
                .filter(s -> s.getEstado() == EstadoSuscripcion.ACTIVA
                        && s.getCocheraFija() != null
                        && s.getCocheraFija().getCodigo() != null
                        && s.getCocheraFija().getCodigo().equals(codigoCochera)
                        && s.getLugarFijo() != null)
                .sorted(Comparator.comparingInt(s -> s.getLugarFijo().getCodigo()))
                .toList();
    }

	@Override
	public void eliminar(int codigoTP, int numeroUsuario, LocalDateTime fechaDesde) {
		// Aqui si lo podemos implementar, total cuanto mucho hacemos tests y todo en memoria.		
	}

	@Override
	public List<PadronMorosidadDTO> filtrarPadronMorosidad(EstadoSuscripcion estadoSub, EstadoPago estadoPago, boolean soloSinPagos) {
	    List<PadronMorosidadDTO> resultado = new ArrayList<>();
	    for (Suscripcion s : this.baseDeDatosMemoria) {
	        if (estadoSub != null && s.getEstado() != estadoSub) {
	            continue;
	        }
	        if (estadoPago != null && !soloSinPagos) {
	            continue;
	        }
	        String nombreCompleto = (s.getUsuario() != null)
	                ? s.getUsuario().getApellido() + ", " + s.getUsuario().getNombre()
	                : "Sin usuario";
	        resultado.add(new PadronMorosidadDTO(
	            s.getUsuario() != null ? s.getUsuario().getNumero() : null,
	            nombreCompleto,
	            s.getUsuario() != null ? s.getUsuario().getMail() : "-",
	            s.getTipoPlan() != null ? s.getTipoPlan().getCodigo() : null,
	            s.getFechaHasta(),
	            s.getEstado(),
	            null,
	            null,
	            null
	        ));
	    }
	    return resultado;
	}
	
	
}