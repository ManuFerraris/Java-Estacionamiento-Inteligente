package estacionamiento.repository.memoria;

import estacionamiento.domain.Lugar;
import estacionamiento.repository.LugarRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class LugarRepositoryMemoria implements LugarRepository {
    private List<Lugar> baseDeDatosMemoria;

    public LugarRepositoryMemoria() {
        this.baseDeDatosMemoria = new ArrayList<>();
    }

    @Override
    public List<Lugar> obtenerTodos() {

        return new ArrayList<>(this.baseDeDatosMemoria);
    }

    @Override
    public Lugar buscarPorClave(int codigo) {

    	for (Lugar l : this.baseDeDatosMemoria) {
            
			 if (l.getCodigo() == codigo) {
				 return l;
			 }
		 }
		 return null;
    }

    @Override
    public Lugar guardar(Lugar lugar) {
        int codigo = lugar.getCodigo();

        if (buscarPorClave(codigo) != null) {
            throw new IllegalArgumentException("Ya existe un Lugar en el sistema con ese numero.");
        }
        
        this.baseDeDatosMemoria.add(lugar);
        System.out.println("Lugar guardado con éxito, numero de lugar: " + codigo);

        return lugar;
    }

    @Override
    public void actualizar(int codigo, Lugar lugarNuevosDatos) {
        Lugar lugarExistente = buscarPorClave(codigo);

        if (lugarExistente != null) {
            lugarExistente.setDescripcion(lugarNuevosDatos.getDescripcion());
            lugarExistente.setNumeroPiso(lugarNuevosDatos.getNumeroPiso());
                       
            System.out.println("Lugar actualizado con exito, codigo: " + codigo + " "
                    + lugarNuevosDatos.getDescripcion() + " "
                    + lugarNuevosDatos.getNumeroPiso() + " "
            );
        } else {
            throw new IllegalArgumentException("No se puede actualizar. No se encontró el lugar.");
        }
    }

    @Override
    public void darDeBajaLugar(int codigo) {
        Lugar lugarAEliminar = buscarPorClave(codigo);

        if (lugarAEliminar != null) {
           
            this.baseDeDatosMemoria.remove(lugarAEliminar);
            System.out.println("Lugar eliminado con éxito.");
        } else {
            System.out.println("No se encontró el lugar para eliminar.");
        }
    }

	@Override
	public Lugar obtenerPrimerLugarLibre(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public Long contarLugaresLibres(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public List<Lugar> obtenerPorCochera(int codigoCochera) {
		// TODO Auto-generated method stub
		return null;
	}
	@Override
	public boolean tieneReservasActivasPorLugar(Integer codigoLugar) {
	    return false;
	}

	@Override
	public long contarLugaresActivosPorCochera(int codigoCochera) {
	    return this.baseDeDatosMemoria.stream()
	        .filter(l -> l.getCochera() != null
	                && l.getCochera().getCodigo() != null
	                && l.getCochera().getCodigo().equals(codigoCochera)
	                && l.getFechaBaja() == null
	                && l.getCochera().getFechaBaja() == null)
	        .count();
	}
}
