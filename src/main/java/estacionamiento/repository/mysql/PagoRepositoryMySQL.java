package estacionamiento.repository.mysql;

import java.util.List;
import estacionamiento.domain.Pago;
import estacionamiento.repository.PagoRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

public class PagoRepositoryMySQL implements PagoRepository {
	
    private EntityManagerFactory emf;
    
    public PagoRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }
    
    @Override
    public void guardar(Pago pago) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();
            
            // Si el ID es nulo o 0, significa que es un PAGO NUEVO.
            if (pago.getNumero() == null || pago.getNumero() == 0) {
                em.persist(pago); // Persist inserta y nos DEVUELVE el ID generado por MySQL
            } else {
                // Si ya tiene ID, es una actualización
                em.merge(pago);
            }
            
            em.getTransaction().commit();
            System.out.println("MySQL: Pago guardado correctamente. ID generado: " + pago.getNumero());
            System.out.println("Datos del pago: "+pago);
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
    public Pago buscarPorClave(Integer numero) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Pago.class, numero);
        } finally {
            em.close();
        }
    }
    
    @Override
    public boolean perteneceAlUsuario(Integer idPago, Integer idUsuario) {
        EntityManager em = emf.createEntityManager();

        try {
            Long cantidad = em.createQuery(
                "SELECT COUNT(r) FROM Reserva r " +
                "WHERE r.usuario.numero = :idUsuario " +
                "AND (r.pagoSenia.numero = :idPago OR r.pagoSaldo.numero = :idPago)",
                Long.class
            )
            .setParameter("idUsuario", idUsuario)
            .setParameter("idPago", idPago)
            .getSingleResult();

            return cantidad > 0;

        } finally {
            em.close();
        }
    }
    
    @Override
    public List<Pago> obtenerTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            return em.createQuery("SELECT p FROM Pago p", Pago.class).getResultList();
        } finally {
            em.close();
        }
    }
    
    @Override
    public void actualizar(Pago pagoNuevosDatos) {

        EntityManager em = emf.createEntityManager();
        
        try {
            em.getTransaction().begin();
            
            em.merge(pagoNuevosDatos); 
            
            em.getTransaction().commit();
            System.out.println("MySQL: Pago #" + pagoNuevosDatos.getNumero() + " actualizado con éxito.");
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
    public void eliminar(Integer numero) {
        EntityManager em = emf.createEntityManager();
        try {
            Pago pagoAEliminar = em.find(Pago.class, numero);
            if (pagoAEliminar != null) {
                em.getTransaction().begin();
                em.remove(pagoAEliminar);
                em.getTransaction().commit();
                System.out.println("MySQL: Pago eliminado correctamente.");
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
}