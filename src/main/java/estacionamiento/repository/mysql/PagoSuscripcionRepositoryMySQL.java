package estacionamiento.repository.mysql;

import java.time.LocalDateTime;
import java.util.List;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

public class PagoSuscripcionRepositoryMySQL implements PagoSuscripcionRepository {

    private EntityManagerFactory emf;

    public PagoSuscripcionRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }

    @Override
    public void guardar(PagoSuscripcion pago) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            System.out.println("\n--- DEBUG REPOSITORIO: ANTES DEL MERGE ---");
            System.out.println("Suscripción Tipo de plan (Codigo): " + pago.getSuscripcion().getTipoPlan().getCodigo());
            System.out.println("Suscripción Usuario (Numero): " + pago.getSuscripcion().getUsuario().getNumero());
            System.out.println("Monto: " + pago.getMonto());
            System.out.println("Estado: " + pago.getEstado());
            System.out.println("Tipo Pago: " + pago.getTipoPago());
            
            em.persist(pago);
            tx.commit();
            
            System.out.println("--- DEBUG REPOSITORIO: COMMIT EXITOSO ---\n");
            System.out.println("Datos del pago de suscripion guardado: " + pago.toString());
        } catch (Exception e) {
        	System.err.println("\n--- DEBUG REPOSITORIO: EXPLOTÓ LA TRANSACCIÓN ---");
        	System.out.println("Ocurrio un error al guardar el pago de la suscripcion.");
            System.err.println("Mensaje de Exception: " + e.getMessage());
            if (e.getCause() != null) {
                System.err.println("Causa Raíz: " + e.getCause().getMessage());
            }
            if (tx != null && tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public void actualizar(PagoSuscripcion pago) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
        	System.out.println("Pago de suscripcion por actualizar...");
            tx.begin();
            em.merge(pago);
            tx.commit();
            System.out.println("Datos del pago actualizado: " + pago.toString());
        } catch (Exception e) {
        	System.out.println("Ocurrio un error al actualizar el pago de la suscripcion");
            if (tx != null && tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public PagoSuscripcion buscarPorClave(Integer id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(PagoSuscripcion.class, id);
        } finally {
            em.close();
        }
    }

    @Override
    public List<PagoSuscripcion> obtenerTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            return em.createQuery(
                "SELECT p FROM PagoSuscripcion p ORDER BY p.fechaHoraEmision DESC", PagoSuscripcion.class)
                .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<PagoSuscripcion> buscarPorSuscripcionYEstado(SuscripcionId suscripcionId, EstadoPago estado) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT p FROM PagoSuscripcion p " +
                          "JOIN FETCH p.suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "WHERE p.suscripcion.id.numero = :numero " +
                          "AND p.suscripcion.id.codigo = :codigo " +
                          "AND p.suscripcion.id.fechaDesde = :fechaDesde " +
                          "AND p.estado = :estado " +
                          "ORDER BY p.fechaHoraEmision ASC";
            return em.createQuery(jpql, PagoSuscripcion.class)
                     .setParameter("numero", suscripcionId.getNumero())
                     .setParameter("codigo", suscripcionId.getCodigo())
                     .setParameter("fechaDesde", suscripcionId.getFechaDesde())
                     .setParameter("estado", estado)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public boolean existeComprobanteEmitidoDesde(SuscripcionId suscripcionId, LocalDateTime desde) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT COUNT(p) FROM PagoSuscripcion p " +
                          "WHERE p.suscripcion.id.numero = :numero " +
                          "AND p.suscripcion.id.codigo = :codigo " +
                          "AND p.suscripcion.id.fechaDesde = :fechaDesde " +
                          "AND p.fechaHoraEmision >= :desde " +
                          "AND p.estado <> estacionamiento.domain.EstadoPago.CANCELADO";
            Long cantidad = em.createQuery(jpql, Long.class)
                              .setParameter("numero", suscripcionId.getNumero())
                              .setParameter("codigo", suscripcionId.getCodigo())
                              .setParameter("fechaDesde", suscripcionId.getFechaDesde())
                              .setParameter("desde", desde)
                              .getSingleResult();
            return cantidad != null && cantidad > 0;
        } finally {
            em.close();
        }
    }
}
