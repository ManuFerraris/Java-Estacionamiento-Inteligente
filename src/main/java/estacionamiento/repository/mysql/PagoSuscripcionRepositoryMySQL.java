package estacionamiento.repository.mysql;

import java.time.LocalDateTime;
import java.util.List;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.repository.PagoSuscripcionRepository;
import estacionamiento.util.AppLogger;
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
            em.persist(pago);
            tx.commit();
            AppLogger.info("PagoSuscripcion persistido en MySQL. ID: " + pago.getId());
        } catch (Exception e) {
            AppLogger.error("Error al persistir PagoSuscripcion en MySQL", e);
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
            tx.begin();
            em.merge(pago);
            tx.commit();
            AppLogger.info("PagoSuscripcion #" + pago.getId() + " actualizado en MySQL.");
        } catch (Exception e) {
            AppLogger.error("Error al actualizar PagoSuscripcion en MySQL", e);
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
