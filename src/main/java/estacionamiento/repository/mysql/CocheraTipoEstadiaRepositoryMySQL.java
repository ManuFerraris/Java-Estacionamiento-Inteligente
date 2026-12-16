package estacionamiento.repository.mysql;

import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.CocheraTipoEstadia;
import estacionamiento.domain.TipoEstadia;
import estacionamiento.domain.claves.CocheraTipoEstadiaId;
import estacionamiento.repository.CocheraTipoEstadiaRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

public class CocheraTipoEstadiaRepositoryMySQL implements CocheraTipoEstadiaRepository {

    private final EntityManagerFactory emf;

    public CocheraTipoEstadiaRepositoryMySQL() {
        this.emf = JPAUtil.getEntityManagerFactory();
    }

    @Override
    public void guardarOActualizar(CocheraTipoEstadia configuracion) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            upsertEnContexto(em, configuracion);
            tx.commit();
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public void guardarConfiguracionCochera(int codigoCochera, List<CocheraTipoEstadia> configuraciones) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            for (CocheraTipoEstadia item : configuraciones) {
                if (item.getId() == null) {
                    item.setId(new CocheraTipoEstadiaId(codigoCochera, item.getTipoEstadia().getNumero()));
                } else {
                    item.getId().setCodigoCochera(codigoCochera);
                }
                upsertEnContexto(em, item);
            }
            tx.commit();
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    private void upsertEnContexto(EntityManager em, CocheraTipoEstadia configuracion) {
        Integer codigoCochera = (configuracion.getId() != null && configuracion.getId().getCodigoCochera() != null)
                ? configuracion.getId().getCodigoCochera()
                : configuracion.getCochera().getCodigo();
        int numeroTipoEstadia = (configuracion.getId() != null && configuracion.getId().getNumeroTipoEstadia() > 0)
                ? configuracion.getId().getNumeroTipoEstadia()
                : configuracion.getTipoEstadia().getNumero();

        CocheraTipoEstadiaId id = new CocheraTipoEstadiaId(codigoCochera, numeroTipoEstadia);
        CocheraTipoEstadia existente = em.find(CocheraTipoEstadia.class, id);

        if (existente != null) {
            existente.setCupo(configuracion.getCupo());
        } else {
            Cochera refCochera = em.getReference(Cochera.class, codigoCochera);
            TipoEstadia refTipo = em.getReference(TipoEstadia.class, numeroTipoEstadia);
            CocheraTipoEstadia nuevo = new CocheraTipoEstadia(refCochera, refTipo, configuracion.getCupo());
            em.persist(nuevo);
        }
    }

    @Override
    public CocheraTipoEstadia buscarPorClave(int codigoCochera, int numeroTipoEstadia) {
        EntityManager em = emf.createEntityManager();
        try {
            CocheraTipoEstadiaId id = new CocheraTipoEstadiaId(codigoCochera, numeroTipoEstadia);
            return em.find(CocheraTipoEstadia.class, id);
        } finally {
            em.close();
        }
    }

    @Override
    public List<CocheraTipoEstadia> obtenerPorCochera(int codigoCochera) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT cte FROM CocheraTipoEstadia cte " +
                          "JOIN FETCH cte.cochera " +
                          "JOIN FETCH cte.tipoEstadia " +
                          "WHERE cte.id.codigoCochera = :codigoCochera " +
                          "ORDER BY cte.tipoEstadia.numero ASC";
            return em.createQuery(jpql, CocheraTipoEstadia.class)
                     .setParameter("codigoCochera", codigoCochera)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public List<CocheraTipoEstadia> obtenerTodos() {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT cte FROM CocheraTipoEstadia cte " +
                          "JOIN FETCH cte.cochera " +
                          "JOIN FETCH cte.tipoEstadia " +
                          "ORDER BY cte.id.codigoCochera ASC, cte.tipoEstadia.numero ASC";
            return em.createQuery(jpql, CocheraTipoEstadia.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public int sumarCuposPorCochera(int codigoCochera) {
        EntityManager em = emf.createEntityManager();
        try {
            Long suma = em.createQuery(
                "SELECT COALESCE(SUM(cte.cupo), 0) FROM CocheraTipoEstadia cte " +
                "WHERE cte.id.codigoCochera = :codigoCochera",
                Long.class
            )
            .setParameter("codigoCochera", codigoCochera)
            .getSingleResult();
            return suma != null ? suma.intValue() : 0;
        } finally {
            em.close();
        }
    }

    @Override
    public int sumarCuposPorCocheraExcluyendoTipo(int codigoCochera, int numeroTipoEstadia) {
        EntityManager em = emf.createEntityManager();
        try {
            Long suma = em.createQuery(
                "SELECT COALESCE(SUM(cte.cupo), 0) FROM CocheraTipoEstadia cte " +
                "WHERE cte.id.codigoCochera = :codigoCochera " +
                "AND cte.id.numeroTipoEstadia <> :numeroTipoEstadia",
                Long.class
            )
            .setParameter("codigoCochera", codigoCochera)
            .setParameter("numeroTipoEstadia", numeroTipoEstadia)
            .getSingleResult();
            return suma != null ? suma.intValue() : 0;
        } finally {
            em.close();
        }
    }

    @Override
    public boolean tieneCuposActivosPorTipoEstadia(int numeroTipoEstadia) {
        EntityManager em = emf.createEntityManager();
        try {
            Long cantidad = em.createQuery(
                "SELECT COUNT(cte) FROM CocheraTipoEstadia cte " +
                "WHERE cte.id.numeroTipoEstadia = :numeroTipoEstadia " +
                "AND cte.cupo > 0",
                Long.class
            )
            .setParameter("numeroTipoEstadia", numeroTipoEstadia)
            .getSingleResult();
            return cantidad != null && cantidad > 0;
        } finally {
            em.close();
        }
    }
}
