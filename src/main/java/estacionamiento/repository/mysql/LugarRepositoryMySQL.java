package estacionamiento.repository.mysql;

import java.time.LocalDateTime;
import java.util.List;
import java.time.LocalDate;

import estacionamiento.domain.Lugar;
import estacionamiento.repository.LugarRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;


public class LugarRepositoryMySQL implements LugarRepository {

    private final EntityManagerFactory emf;
    
    public LugarRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }
    
    @Override
    public Lugar guardar(Lugar lugar) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(lugar);
            em.getTransaction().commit();
            System.out.println("MySQL: Lugar insertado correctamente en la base de datos.");
            return lugar;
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
    public Lugar buscarPorClave(int codigo) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Lugar.class, codigo);
        } finally {
            em.close();
        }
    }
    
    @Override
    public List<Lugar> obtenerTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            return em.createQuery("SELECT l FROM Lugar l", Lugar.class).getResultList();
        } finally {
            em.close();
        }
    }
    
    @Override
    public void actualizar(int codigo, Lugar lugarNuevosDatos) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            
            // Volvemos a buscar el lugar DENTRO del mismo EntityManager para que quede "attachado" (gestionado por JPA)
            Lugar lugarExistente = em.find(Lugar.class, codigo);
            
            if (lugarExistente != null) {
                lugarExistente.setDescripcion(lugarNuevosDatos.getDescripcion());
                lugarExistente.setNumeroPiso(lugarNuevosDatos.getNumeroPiso());
                lugarExistente.setCochera(lugarNuevosDatos.getCochera());
                
                em.getTransaction().commit();
                System.out.println("MySQL: Lugar actualizado correctamente.");
            } else {
                em.getTransaction().rollback();
                throw new IllegalArgumentException("MySQL: No se encontró el lugar para actualizar.");
            }
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {em.getTransaction().rollback();}
            throw e;
        } finally {
            em.close();
        }
    }
    
    @Override
    public void darDeBajaLugar(int codigo) {
        EntityManager em = emf.createEntityManager();

        try {
            em.getTransaction().begin();

            Lugar lugar = em.find(Lugar.class, codigo);

            if (lugar == null) {
                throw new IllegalArgumentException(
                    "No se encontró el lugar para dar de baja."
                );
            }

            if (lugar.getFechaBaja() == null) {
                lugar.setFechaBaja(LocalDate.now());
            }

            em.getTransaction().commit();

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
    public Lugar obtenerPrimerLugarLibre(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
        EntityManager em = emf.createEntityManager();
        try {
        	// Agrego el adicional de 10 minutos antes y despues para evitar que los autos
        	// se queden estancados en la entrada.
        	LocalDateTime inicioConBuffer = fechaDesde.minusMinutes(10);
        	LocalDateTime finConBuffer = fechaHasta.plusMinutes(10);
        	String jpql = "SELECT l FROM Lugar l WHERE l.cochera.codigo = :idCochera " +
        		    "AND l.fechaBaja IS NULL " +
        		    "AND l.cochera.fechaBaja IS NULL " +
        		    "AND l.codigo NOT IN (" +
        		    "    SELECT s.lugarFijo.codigo FROM Suscripcion s " +
        		    "    WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
        		    "      AND s.lugarFijo IS NOT NULL" +
        		    ") " +
        		    "AND l.codigo NOT IN (" +
        		    "    SELECT r.lugar.codigo FROM Reserva r " +
        		    "    WHERE r.lugar IS NOT NULL " +
        		    "    AND r.estado IN (estacionamiento.domain.EstadoReserva.PENDIENTE, " +
        		    "                       estacionamiento.domain.EstadoReserva.EN_CURSO, " +
        		    "                       estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL) " +
        		    "    AND (r.id.fechaDesde < :fechaHasta AND r.fechaHastaTentativa > :fechaDesde)" +
        		    ")";
                          
            TypedQuery<Lugar> query = em.createQuery(jpql, Lugar.class);
            query.setParameter("idCochera", idCochera); // Filtro crucial porque sino podemos filtrar por otras cocheras o todas.
            query.setParameter("fechaDesde", inicioConBuffer);
            query.setParameter("fechaHasta", finConBuffer);
            query.setMaxResults(1); 

            List<Lugar> resultados = query.getResultList();
            
            if (resultados.isEmpty()) return null;
            return resultados.get(0); // Devolvemos el primero
            
        } finally {
            em.close();
        }
    }

	@Override
	public Long contarLugaresLibres(int idCochera, LocalDateTime fechaDesde, LocalDateTime fechaHasta) {
		EntityManager em = emf.createEntityManager();
		try {
			LocalDateTime inicioConBuffer = fechaDesde.minusMinutes(10);
	        LocalDateTime finConBuffer = fechaHasta.plusMinutes(10);
	        
	        String jpql = "SELECT COUNT(l) FROM Lugar l WHERE l.cochera.codigo = :idCochera " +
	        	    "AND l.fechaBaja IS NULL " +
	        	    "AND l.cochera.fechaBaja IS NULL " +
	        	    "AND l.codigo NOT IN (" +
	        	    "    SELECT s.lugarFijo.codigo FROM Suscripcion s " +
	        	    "    WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
	        	    "      AND s.lugarFijo IS NOT NULL" +
	        	    ") " +
	        	    "AND l.codigo NOT IN (" +
	        	    "    SELECT r.lugar.codigo FROM Reserva r " +
	        	    "    WHERE r.lugar IS NOT NULL " +
	        	    "    AND r.estado IN (estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	        	    "                       estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	        	    "                       estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL) " +
	        	    "    AND (r.id.fechaDesde < :fechaHasta AND r.fechaHastaTentativa > :fechaDesde)" +
	        	    ")";
	        
	        TypedQuery<Long> query = em.createQuery(jpql, Long.class);
	        query.setParameter("idCochera", idCochera);
	        query.setParameter("fechaDesde", inicioConBuffer);
	        query.setParameter("fechaHasta", finConBuffer);

	        Long cantidad = query.getSingleResult();
	        return cantidad != null ? cantidad : 0L;
		}finally {
			em.close();
		}
	}
	
	@Override
	public List<Lugar> obtenerPorCochera(int codigoCochera) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        String jpql = "SELECT l FROM Lugar l JOIN FETCH l.cochera " +
	                      "WHERE l.cochera.codigo = :codCochera " +
	                      "ORDER BY l.numeroPiso ASC, l.codigo ASC";
	        return em.createQuery(jpql, Lugar.class)
	                 .setParameter("codCochera", codigoCochera)
	                 .getResultList();
	    } finally {
	        em.close();
	    }
	}
	
	@Override
	public boolean tieneReservasActivasPorLugar(Integer codigoLugar) {
	    EntityManager em = emf.createEntityManager();

	    try {
	        String jpql =
	            "SELECT COUNT(r) FROM Reserva r " +
	            "WHERE r.lugar.codigo = :codigoLugar " +
	            "AND r.estado IN (" +
	            "estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	            "estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	            "estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL" +
	            ")";

	        Long cantidad = em.createQuery(jpql, Long.class)
	            .setParameter("codigoLugar", codigoLugar)
	            .getSingleResult();

	        return cantidad > 0;

	    } finally {
	        em.close();
	    }
	}

	@Override
	public long contarLugaresActivosPorCochera(int codigoCochera) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        String jpql = "SELECT COUNT(l) FROM Lugar l " +
	                      "WHERE l.cochera.codigo = :codigoCochera " +
	                      "AND l.fechaBaja IS NULL " +
	                      "AND l.cochera.fechaBaja IS NULL";
	        Long cantidad = em.createQuery(jpql, Long.class)
	                          .setParameter("codigoCochera", codigoCochera)
	                          .getSingleResult();
	        return cantidad != null ? cantidad : 0L;
	    } finally {
	        em.close();
	    }
	}

	@Override
	public long contarLugaresActivosDisponiblesParaEventuales(int codigoCochera) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        String jpql = "SELECT COUNT(l) FROM Lugar l " +
	                      "WHERE l.cochera.codigo = :codigoCochera " +
	                      "AND l.fechaBaja IS NULL " +
	                      "AND l.cochera.fechaBaja IS NULL " +
	                      "AND l.codigo NOT IN (" +
	                      "    SELECT s.lugarFijo.codigo FROM Suscripcion s " +
	                      "    WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
	                      "      AND s.lugarFijo IS NOT NULL" +
	                      ")";
	        Long cantidad = em.createQuery(jpql, Long.class)
	                          .setParameter("codigoCochera", codigoCochera)
	                          .getSingleResult();
	        return cantidad != null ? cantidad : 0L;
	    } finally {
	        em.close();
	    }
	}

	@Override
	public Lugar obtenerPrimerLugarDisponibleParaMensualista(int codigoCochera) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        String jpql = "SELECT l FROM Lugar l " +
	                      "WHERE l.cochera.codigo = :codigoCochera " +
	                      "AND l.fechaBaja IS NULL " +
	                      "AND l.cochera.fechaBaja IS NULL " +
	                      "AND l.codigo NOT IN (" +
	                      "    SELECT s.lugarFijo.codigo FROM Suscripcion s " +
	                      "    WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
	                      "      AND s.lugarFijo IS NOT NULL" +
	                      ") " +
	                      "AND l.codigo NOT IN (" +
	                      "    SELECT r.lugar.codigo FROM Reserva r " +
	                      "    WHERE r.lugar IS NOT NULL " +
	                      "    AND r.estado IN (" +
	                      "        estacionamiento.domain.EstadoReserva.PENDIENTE, " +
	                      "        estacionamiento.domain.EstadoReserva.EN_CURSO, " +
	                      "        estacionamiento.domain.EstadoReserva.SALIDA_PARCIAL" +
	                      "    )" +
	                      ") " +
	                      "ORDER BY l.numeroPiso ASC, l.codigo ASC";
	        List<Lugar> resultados = em.createQuery(jpql, Lugar.class)
	                                   .setParameter("codigoCochera", codigoCochera)
	                                   .setMaxResults(1)
	                                   .getResultList();
	        return resultados.isEmpty() ? null : resultados.get(0);
	    } finally {
	        em.close();
	    }
	}
	
	public void reactivar(Integer codigo) {
	    EntityManager em = emf.createEntityManager();

	    try {
	        em.getTransaction().begin();

	        Lugar lugar = em.find(Lugar.class, codigo);

	        if (lugar == null) {
	            throw new IllegalArgumentException(
	                "No se encontró el lugar para reactivar."
	            );
	        }

	        lugar.setFechaBaja(null);

	        em.getTransaction().commit();

	    } catch (Exception e) {
	        if (em.getTransaction().isActive()) {
	            em.getTransaction().rollback();
	        }
	        throw e;
	    } finally {
	        em.close();
	    }
	}
}