package estacionamiento.repository.mysql;

import java.util.List;

import estacionamiento.domain.Usuario;
import estacionamiento.repository.UsuarioRepository;
import estacionamiento.util.JPAUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;

public class UsuarioRepositoryMySQL implements UsuarioRepository{

	private EntityManagerFactory emf;
    
    public UsuarioRepositoryMySQL() {
    	this.emf = JPAUtil.getEntityManagerFactory();
    }
    
	@Override
	public void guardar(Usuario usuario) {
		EntityManager em = emf.createEntityManager();
		EntityTransaction tx = em.getTransaction();
		
		try {
			tx.begin();
			if(usuario.getNumero() == null) {
				em.persist(usuario);
			}else {
				em.merge(usuario);
			}
			tx.commit();
			System.out.println("MySQL: Usuario guardado correctamente en la base de datos.");
		}catch(Exception e){
			if(tx != null && tx.isActive()) {
				tx.rollback();
			}
			throw e;
		}finally {
			em.close();
		}
	}

	@Override
	public Usuario buscarPorNumero(Integer numero) {
		EntityManager em = emf.createEntityManager();
		try {
			return em.find(Usuario.class, numero);
		}finally {
			em.close();
		}
	}

	@Override
	public List<Usuario> obtenerTodos() {
		EntityManager em = emf.createEntityManager();
		try {
			return em.createQuery("SELECT u FROM Usuario u", Usuario.class).getResultList();
		}finally {
			em.close();
		}
	}

	@Override
	public void actualizar(Integer numero, Usuario usuarioNuevosDatos) {
		EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
        	tx.begin();
        	Usuario usuarioExistente = em.find(Usuario.class, numero);
        	if(usuarioExistente != null) {
        		usuarioExistente.setNombre(usuarioNuevosDatos.getNombre());
    			usuarioExistente.setApellido(usuarioNuevosDatos.getApellido());
    			usuarioExistente.setNumeroTelefono(usuarioNuevosDatos.getNumeroTelefono());
    			usuarioExistente.setDireccion(usuarioNuevosDatos.getDireccion());
    			usuarioExistente.setMail(usuarioNuevosDatos.getMail());
    			usuarioExistente.setMailRecuperacion(usuarioNuevosDatos.getMailRecuperacion());
    			usuarioExistente.setFechaBaja(usuarioNuevosDatos.getFechaBaja());
    			usuarioExistente.setNombreUsuario(usuarioNuevosDatos.getNombreUsuario());
    			usuarioExistente.setContrasenia(usuarioNuevosDatos.getContrasenia());
    			usuarioExistente.setRol(usuarioNuevosDatos.getRol());
    			usuarioExistente.setTokenRecuperacion(usuarioNuevosDatos.getTokenRecuperacion());
    			usuarioExistente.setTokenExpiracion(usuarioNuevosDatos.getTokenExpiracion());
    			tx.commit();
        	}else {
        		throw new IllegalArgumentException("MySQL: No se encontro el usuario.");
        	}
        }catch(Exception e) {
        	if (tx != null && tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
	}

	@Override
	public void eliminar(Integer numero) {
		EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();

        try {
        	Usuario usuarioAEliminar = em.find(Usuario.class, numero);
        	if(usuarioAEliminar != null) {
        		tx.begin();
        		em.remove(usuarioAEliminar);
        		tx.commit();
        	}
        }catch(Exception e) {
        	if (tx != null && tx.isActive()) tx.rollback();
        	throw e;
        }finally {
        	em.close();
        }
	}

	@Override
	public Usuario buscarPorNombreUsuario(String nombreUsuario) {
		
		EntityManager em = emf.createEntityManager();
        try {
            // Buscamos al usuario por su nombre de usuario y verificamos de que no esté dado de baja
            return em.createQuery("SELECT u FROM Usuario u WHERE u.nombreUsuario = :nombre", Usuario.class)
                     .setParameter("nombre", nombreUsuario)
                     .getSingleResult();
        } catch (jakarta.persistence.NoResultException e) {
            return null; // Devolvemos null en caso de no encontrarlo
        } finally {
            em.close();
        }
	}
	
	@Override
	public Usuario buscarUsuarioConReservas(Integer idUsuario) {
	    EntityManager em = emf.createEntityManager();
	    try {
	        String jpql = "SELECT u FROM Usuario u LEFT JOIN FETCH u.reservas WHERE u.numero = :id";
	        return em.createQuery(jpql, Usuario.class)
	                .setParameter("id", idUsuario)
	                .getSingleResult();
	    } catch (jakarta.persistence.NoResultException e) {
	        return null;
	    } finally {
	        em.close();
	    }
	}
	
	@Override
	public Usuario buscarPorMail(String mail) {
		EntityManager em = emf.createEntityManager();
        try {
            // Buscamos al usuario por su mail y verificamos que no esté dado de baja
            return em.createQuery("SELECT u FROM Usuario u WHERE u.mail = :mail", Usuario.class)
                     .setParameter("mail", mail)
                     .getSingleResult();
        } catch (jakarta.persistence.NoResultException e) {
            return null;
        } finally {
            em.close();
        }
	}

	// Para recuperar la contrasenia
	@Override
	public Usuario buscarPorTokenRecuperacion(String token) {
		
		if(token == null || token.trim().isEmpty()) {
			return null;
		}
		
		EntityManager em = emf.createEntityManager();
		try{
			return em.createQuery("SELECT u FROM Usuario u WHERE u.tokenRecuperacion = :token", Usuario.class)
					.setParameter("token", token.trim())
					.getSingleResult();
		} catch (jakarta.persistence.NoResultException e) {
            return null;
        } finally {
            em.close();
        }

	}

}
