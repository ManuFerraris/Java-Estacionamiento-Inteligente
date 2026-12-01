package estacionamiento.servlet;

import java.io.IOException;
import java.util.List;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/padron-morosidad-oficina")
public class PadronServlet extends HttpServlet {
	private static final long serialVersionUID = 1L;
    private SuscripcionService suscripcionService;

    @Override
    public void init() throws ServletException {
        this.suscripcionService = new SuscripcionService(
        	new SuscripcionRepositoryMySQL(), 
        	new UsuarioRepositoryMySQL(), 
        	new TipoPlanRepositoryMySQL(), 
        	new PrecioHistoricoTPRepositoryMySQL(), 
        	new PagoSuscripcionRepositoryMySQL()
        );
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        if (usuario == null) {
            resp.sendRedirect(req.getContextPath() + "/login");
            return;
        }

        if (usuario.getRol() != RolesUsuario.ADMIN) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso exclusivo para administradores.");
            return;
        }

        String filtroSuscripcion = req.getParameter("filtroSuscripcion");
        String filtroPago = req.getParameter("filtroPago");

        try {
            List<PadronMorosidadDTO> padron = suscripcionService.obtenerPadronMorosidad(filtroSuscripcion, filtroPago);
            req.setAttribute("padron", padron);
            req.setAttribute("filtroSuscripcion", filtroSuscripcion != null ? filtroSuscripcion : "");
            req.setAttribute("filtroPago", filtroPago != null ? filtroPago : "");
        } catch (IllegalArgumentException e) {
            req.setAttribute("error", e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error al generar el padrón de morosidad", e);
            req.setAttribute("error", "Ocurrió un error al consultar el padrón de suscriptores.");
        }

        req.getRequestDispatcher("/WEB-INF/views/padronMorosidad.jsp").forward(req, resp);
    }
}
