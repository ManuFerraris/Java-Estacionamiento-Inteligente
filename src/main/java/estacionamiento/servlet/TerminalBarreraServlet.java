package estacionamiento.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.repository.mysql.AsignacionCocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.AsignacionCocheraService;
import estacionamiento.service.CocheraService;
import estacionamiento.util.AppLogger;

@WebServlet("/terminal-barrera")
public class TerminalBarreraServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private AsignacionCocheraService asignacionService;
    private CocheraService cocheraService;

    @Override
    public void init() throws ServletException {
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        this.asignacionService = new AsignacionCocheraService(
            new AsignacionCocheraRepositoryMySQL(),
            new UsuarioRepositoryMySQL(),
            cocheraRepo
        );
        this.cocheraService = new CocheraService(
            cocheraRepo,
            new CocheraTipoEstadiaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            new TipoEstadiaRepositoryMySQL()
        );
    }

    private List<Cochera> obtenerCocherasAutorizadas(Usuario usuario) {
        if (usuario.getRol() == RolesUsuario.ADMIN) {
            return cocheraService.obtenerTodasActivas();
        }
        if (usuario.getRol() == RolesUsuario.ENCARGADO) {
            return asignacionService.obtenerCocherasDeEncargado(usuario.getNumero()).stream()
                    .filter(c -> c.getFechaBaja() == null)
                    .toList();
        }
        return List.of();
    }

    private Cochera buscarPorCodigo(List<Cochera> cocheras, Integer codigo) {
        if (cocheras == null || codigo == null) return null;
        for (Cochera c : cocheras) {
            if (c.getCodigo() != null && c.getCodigo().equals(codigo)) {
                return c;
            }
        }
        return null;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Usuario usuarioSesion = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        if (usuarioSesion == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        // Solo admin y encargados pueden acceder
        RolesUsuario rol = usuarioSesion.getRol();
        if (rol != RolesUsuario.ADMIN && rol != RolesUsuario.ENCARGADO) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso denegado. Exclusivo para Encargados y Administradores.");
            return;
        }

        // Evitamos que el navegador cachee el tótem al cerrar sesión
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try {
            List<Cochera> cocherasAutorizadas = obtenerCocherasAutorizadas(usuarioSesion);
            if (cocherasAutorizadas.isEmpty()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tenés ninguna cochera activa asignada para operar el tótem de barrera.");
                return;
            }

            Cochera cocheraTerminal = null;
            String idCocheraParam = request.getParameter("idCochera");
            if (idCocheraParam != null && !idCocheraParam.trim().isEmpty()) {
                int idSolicitado = Integer.parseInt(idCocheraParam.trim());
                cocheraTerminal = buscarPorCodigo(cocherasAutorizadas, idSolicitado);
                if (cocheraTerminal == null) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tenés autorización para vincular la terminal a esta cochera.");
                    return;
                }
            } else {
                Integer cocheraEnSesion = (Integer) session.getAttribute("cocheraTerminalId");
                cocheraTerminal = buscarPorCodigo(cocherasAutorizadas, cocheraEnSesion);
                if (cocheraTerminal == null) {
                    cocheraTerminal = cocherasAutorizadas.get(0);
                }
            }

            // Guardamos la cochera autorizada de la terminal en HttpSession (anti-IDOR SEC-05)
            session.setAttribute("cocheraTerminalId", cocheraTerminal.getCodigo());
            request.setAttribute("cocheraTerminal", cocheraTerminal);
            request.setAttribute("cocherasAutorizadas", cocherasAutorizadas);

            request.getRequestDispatcher("/WEB-INF/views/controlBarrera.jsp").forward(request, response);
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "El código de cochera indicado no es válido.");
        } catch (Exception e) {
            AppLogger.error("Error al cargar la terminal de control de barrera", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error interno al cargar la terminal de barrera.");
            }
        }
    }
}