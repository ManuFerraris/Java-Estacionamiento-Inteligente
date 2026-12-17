package estacionamiento.repository.mysql;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.claves.SuscripcionId;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.repository.SuscripcionRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;

public class SuscripcionRepositoryMySQL implements SuscripcionRepository {

    private EntityManagerFactory emf;

    public SuscripcionRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }

    @Override
    public void guardar(Suscripcion suscripcion) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            em.merge(suscripcion);
            tx.commit();
        } catch (Exception e) {
            if (tx != null && tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public void actualizar(Suscripcion suscripcion) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            // Como mandamos el objeto modificado desde el service, merge actualiza los datos.
            em.merge(suscripcion);
            tx.commit();
        } catch (Exception e) {
            if (tx != null && tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    @Override
    public Suscripcion buscarPorClave(SuscripcionId id) {
        EntityManager em = emf.createEntityManager();
        try {
            return em.find(Suscripcion.class, id);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Suscripcion> obtenerTodas() {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT s FROM Suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "LEFT JOIN FETCH s.tipoPlanSiguiente " +
                          "LEFT JOIN FETCH s.cocheraFija " +
                          "LEFT JOIN FETCH s.lugarFijo " +
                          "ORDER BY s.id.fechaDesde DESC";
            return em.createQuery(jpql, Suscripcion.class).getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public Suscripcion buscarActivaPorUsuario(int numeroUsuario) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT s FROM Suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "LEFT JOIN FETCH s.tipoPlanSiguiente " +
                          "LEFT JOIN FETCH s.cocheraFija " +
                          "LEFT JOIN FETCH s.lugarFijo " +
                          "WHERE s.id.numero = :numUsuario " +
                          "AND s.estado = :estadoActiva";
            return em.createQuery(jpql, Suscripcion.class)
                .setParameter("numUsuario", numeroUsuario)
                .setParameter("estadoActiva", EstadoSuscripcion.ACTIVA)
                .getSingleResult();
        } catch (NoResultException e) {
            return null;
        } finally {
            em.close();
        }
    }

    @Override
    public Suscripcion buscarUltimaPorUsuario(int numeroUsuario) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT s FROM Suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "LEFT JOIN FETCH s.tipoPlanSiguiente " +
                          "LEFT JOIN FETCH s.cocheraFija " +
                          "LEFT JOIN FETCH s.lugarFijo " +
                          "WHERE s.id.numero = :numUsuario " +
                          "ORDER BY s.id.fechaDesde DESC";
            List<Suscripcion> res = em.createQuery(jpql, Suscripcion.class)
                .setParameter("numUsuario", numeroUsuario)
                .setMaxResults(1)
                .getResultList();
            return res.isEmpty() ? null : res.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Suscripcion> obtenerPorEstado(EstadoSuscripcion estado) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT s FROM Suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "LEFT JOIN FETCH s.tipoPlanSiguiente " +
                          "LEFT JOIN FETCH s.cocheraFija " +
                          "LEFT JOIN FETCH s.lugarFijo " +
                          "WHERE s.estado = :estado " +
                          "ORDER BY s.id.fechaDesde ASC";
            return em.createQuery(jpql, Suscripcion.class)
                     .setParameter("estado", estado)
                     .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public boolean estaLugarAsignadoAMensualistaActivo(int codigoLugar) {
        EntityManager em = emf.createEntityManager();
        try {
            Long cantidad = em.createQuery(
                "SELECT COUNT(s) FROM Suscripcion s " +
                "WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
                "AND s.lugarFijo.codigo = :codigoLugar",
                Long.class
            )
            .setParameter("codigoLugar", codigoLugar)
            .getSingleResult();
            return cantidad != null && cantidad > 0;
        } finally {
            em.close();
        }
    }

    @Override
    public List<Suscripcion> obtenerMensualistasActivosPorCochera(int codigoCochera) {
        EntityManager em = emf.createEntityManager();
        try {
            String jpql = "SELECT s FROM Suscripcion s " +
                          "JOIN FETCH s.usuario " +
                          "JOIN FETCH s.tipoPlan " +
                          "LEFT JOIN FETCH s.tipoPlanSiguiente " +
                          "LEFT JOIN FETCH s.cocheraFija " +
                          "LEFT JOIN FETCH s.lugarFijo " +
                          "WHERE s.estado = estacionamiento.domain.EstadoSuscripcion.ACTIVA " +
                          "AND s.cocheraFija.codigo = :codigoCochera " +
                          "AND s.lugarFijo IS NOT NULL " +
                          "ORDER BY s.lugarFijo.codigo ASC";
            return em.createQuery(jpql, Suscripcion.class)
                     .setParameter("codigoCochera", codigoCochera)
                     .getResultList();
        } finally {
            em.close();
        }
    }

	@Override
	public void eliminar(int codigoTP, int numeroUsuario, LocalDateTime fechaDesde) {
		// Como para auditoria no lo vamos a usar, simplemente lo nombramos aqui para mantener consistencia.
	}
	
	@Override
	public List<PadronMorosidadDTO> filtrarPadronMorosidad(EstadoSuscripcion estadoSub, EstadoPago estadoPago, boolean soloSinPagos) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        StringBuilder jpql = new StringBuilder(
	            "SELECT s, p " +
	            "FROM Suscripcion s " +
	            "LEFT JOIN PagoSuscripcion p " +
	            "  ON p.suscripcion = s " +
	            " AND p.idPagoSuscripcion = (" +
	            "      SELECT MAX(p2.idPagoSuscripcion) " +
	            "      FROM PagoSuscripcion p2 " +
	            "      WHERE p2.suscripcion = s" +
	            " ) " +
	            "WHERE 1=1"
	        );

	        if (estadoSub != null) {
	            jpql.append(" AND s.estado = :estadoSub");
	        }
	        if (soloSinPagos) {
	            jpql.append(" AND p IS NULL");
	        } else if (estadoPago != null) {
	            jpql.append(" AND p.estado = :estadoPago");
	        }

	        jpql.append(" ORDER BY s.usuario.apellido ASC, s.usuario.nombre ASC");

	        TypedQuery<Object[]> query = em.createQuery(jpql.toString(), Object[].class);

	        if (estadoSub != null) {
	            query.setParameter("estadoSub", estadoSub);
	        }
	        if (!soloSinPagos && estadoPago != null) {
	            query.setParameter("estadoPago", estadoPago);
	        }

	        List<Object[]> filas = query.getResultList();
	        List<PadronMorosidadDTO> resultado = new ArrayList<>();

	        for (Object[] fila : filas) {
	            Suscripcion s = (Suscripcion) fila[0];
	            PagoSuscripcion p = (PagoSuscripcion) fila[1];

	            String nombreCompleto = s.getUsuario().getApellido() + ", " + s.getUsuario().getNombre();

	            resultado.add(new PadronMorosidadDTO(
	                s.getUsuario().getNumero(),
	                nombreCompleto,
	                s.getUsuario().getMail(),
	                s.getTipoPlan().getCodigo(),
	                s.getFechaHasta(),
	                s.getEstado(),
	                (p != null) ? p.getEstado() : null,
	                (p != null) ? p.getFechaHoraEmision() : null,
	                (p != null) ? p.getMonto() : null
	            ));
	        }

	        return resultado;
	    } finally {
	        em.close();
	    }
	}
	
}