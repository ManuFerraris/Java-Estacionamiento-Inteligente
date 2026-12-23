package estacionamiento.repository.mysql;

import java.time.LocalDateTime;
import java.util.List;

import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.repository.ReservaRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

public class ReservaRepositoryMySQL implements ReservaRepository {

    private static final String JPQL_SELECT_CON_RELACIONES =
        "SELECT r FROM Reserva r " +
        "LEFT JOIN FETCH r.lugar l " +
        "LEFT JOIN FETCH l.cochera " +
        "LEFT JOIN FETCH r.vehiculo v " +
        "LEFT JOIN FETCH v.tipoVehiculo " +
        "LEFT JOIN FETCH r.usuario " +
        "LEFT JOIN FETCH r.tipoEstadia " +
        "LEFT JOIN FETCH r.pagoSenia " +
        "LEFT JOIN FETCH r.pagoSaldo ";

    private final EntityManagerFactory emf;
    
    public ReservaRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }

    public ReservaRepositoryMySQL(EntityManagerFactory emf) {
        this.emf = emf;
    }
    
    @Override
    public void guardar(Reserva reserva) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.merge(reserva);
            em.getTransaction().commit();
            //System.out.println("MySQL: Reserva registrada correctamente en la base de datos.");
            //System.out.println("Reserva guardada: "+ reserva+"\n");
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public Reserva buscarPorClave(ReservaId id) {
        if (id == null || id.getPatenteVehiculo() == null || id.getFechaDesde() == null) {
            return null;
        }
        EntityManager em = emf.createEntityManager();
        try {
            // Traemos la reserva y todas sus asociaciones (@ManyToOne) con LEFT JOIN FETCH
            // antes de cerrar el EntityManager para evitar LazyInitializationException
            // sobre lugar, lugar.cochera, pagoSenia, pagoSaldo, vehiculo.tipoVehiculo, etc.
            String jpqlExacta = JPQL_SELECT_CON_RELACIONES +
                "WHERE r.id.patenteVehiculo = :patente " +
                "AND r.id.numeroUsuario = :usuario " +
                "AND r.id.numeroTipoEstadia = :tipo " +
                "AND r.id.fechaDesde = :fechaDesde";

            List<Reserva> exactas = em.createQuery(jpqlExacta, Reserva.class)
                .setParameter("patente", id.getPatenteVehiculo())
                .setParameter("usuario", id.getNumeroUsuario())
                .setParameter("tipo", id.getNumeroTipoEstadia())
                .setParameter("fechaDesde", id.getFechaDesde())
                .setMaxResults(1)
                .getResultList();

            if (!exactas.isEmpty()) {
                return exactas.get(0);
            }

            // Respaldo tolerante a segundos/microsegundos en filas históricas (equivalente seguro al LIKE anterior)
            LocalDateTime inicio = id.getFechaDesde();
            LocalDateTime fin = (inicio.getSecond() == 0 && inicio.getNano() == 0)
                ? inicio.plusMinutes(1)
                : inicio.plusSeconds(1);

            String jpqlRango = JPQL_SELECT_CON_RELACIONES +
                "WHERE r.id.patenteVehiculo = :patente " +
                "AND r.id.numeroUsuario = :usuario " +
                "AND r.id.numeroTipoEstadia = :tipo " +
                "AND r.id.fechaDesde >= :fechaInicio " +
                "AND r.id.fechaDesde < :fechaFin";

            List<Reserva> porRango = em.createQuery(jpqlRango, Reserva.class)
                .setParameter("patente", id.getPatenteVehiculo())
                .setParameter("usuario", id.getNumeroUsuario())
                .setParameter("tipo", id.getNumeroTipoEstadia())
                .setParameter("fechaInicio", inicio)
                .setParameter("fechaFin", fin)
                .setMaxResults(1)
                .getResultList();

            return porRango.isEmpty() ? null : porRango.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Reserva> obtenerTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            return em.createQuery(JPQL_SELECT_CON_RELACIONES, Reserva.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public void actualizar(Reserva reservaNuevosDatos) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.merge(reservaNuevosDatos);
            em.getTransaction().commit();
            System.out.println("MySQL: Reserva actualizada correctamente.");
            //System.out.println("Datos de la reserva actualizada: " + reservaNuevosDatos + "\n");
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public void eliminar(ReservaId claveCompuesta) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            Reserva resAEliminar = em.find(Reserva.class, claveCompuesta);
            
            if (resAEliminar != null) {
                em.remove(resAEliminar);
                em.getTransaction().commit();
                System.out.println("MySQL: Reserva eliminada correctamente.");
            } else {
                em.getTransaction().rollback();
                System.out.println("MySQL: La reserva no fue encontrada para ser eliminada.");
            }
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

	@Override
    public List<Reserva> buscarReservasPendientesSinPagoCompleto(LocalDateTime limiteTiempo) {
        EntityManager em = emf.createEntityManager();
        try {
            // Buscamos reservas PENDIENTES, sin un pago total asociado, 
            // que comiencen antes de la fecha límite establecida (ej: dentro de 60 min)
            String jpql = JPQL_SELECT_CON_RELACIONES +
                          "WHERE r.estado = :estado " +
                          "AND r.pagoSaldo IS NULL " +
                          "AND r.id.fechaDesde <= :limite";
                          
            return em.createQuery(jpql, Reserva.class)
                     .setParameter("estado", EstadoReserva.PENDIENTE)
                     .setParameter("limite", limiteTiempo)
                     .getResultList();
                     
        } finally {
            em.close();
        }
    }
	
	public List<Reserva> buscarPorUsuario(Integer numeroUsuario) {
        EntityManager em = emf.createEntityManager();
        try {
        	String jpql = JPQL_SELECT_CON_RELACIONES +
                    "WHERE r.id.numeroUsuario = :id " +
                    "ORDER BY r.id.fechaDesde DESC";
        	
            return em.createQuery(jpql, Reserva.class)
                     .setParameter("id", numeroUsuario)
                     .getResultList();
        } finally {
            em.close();
        }
    }
	
	@Override
	public List<Reserva> obtenerActivasPorCochera(int codigoCochera) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        // Traemos las que están EN_CURSO, SALIDA_PARCIAL y las PENDIENTES 
	        // para que el encargado vea quién está por entrar o quién está estacionado
	        String jpql = JPQL_SELECT_CON_RELACIONES +
	                      "WHERE l.cochera.codigo = :codCochera " +
	                      "AND r.estado IN (estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	                      "                 estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	                      "                 estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL) " +
	                      "ORDER BY r.id.fechaDesde ASC";
	        return em.createQuery(jpql, Reserva.class)
	                 .setParameter("codCochera", codigoCochera)
	                 .getResultList();
	    } finally {
	        em.close();
	    }
	}

	@Override
	public List<Reserva> obtenerTodasLasActivas() {
		EntityManager em = emf.createEntityManager();
		try {
	        String jpql = JPQL_SELECT_CON_RELACIONES +
	                      "WHERE r.estado IN (estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	                      "                   estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	                      "                   estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL) " +
	                      "ORDER BY r.id.fechaDesde ASC";  
	        return em.createQuery(jpql, Reserva.class).getResultList();
	    } finally {
	        em.close();
	    }
	}

	@Override
	public long contarReservasSolapadasPorCocheraYTipoEstadia(int codigoCochera, int numeroTipoEstadia, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        LocalDateTime inicioConBuffer = fechaDesde.minusMinutes(10);
	        LocalDateTime finConBuffer = fechaHasta.plusMinutes(10);

	        String jpql = "SELECT COUNT(r) FROM Reserva r " +
	                      "WHERE r.lugar.cochera.codigo = :codigoCochera " +
	                      "AND r.tipoEstadia.numero = :numeroTipoEstadia " +
	                      "AND r.estado IN (estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	                      "                 estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	                      "                 estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL) " +
	                      "AND (r.id.fechaDesde < :fechaHasta AND r.fechaHastaTentativa > :fechaDesde)";

	        Long count = em.createQuery(jpql, Long.class)
	                       .setParameter("codigoCochera", codigoCochera)
	                       .setParameter("numeroTipoEstadia", numeroTipoEstadia)
	                       .setParameter("fechaDesde", inicioConBuffer)
	                       .setParameter("fechaHasta", finConBuffer)
	                       .getSingleResult();
	        return count != null ? count : 0L;
	    } finally {
	        em.close();
	    }
	}
}