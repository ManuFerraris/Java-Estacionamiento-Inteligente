package estacionamiento.servlet;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.CupoCocheraDTO;
import estacionamiento.repository.mysql.AsignacionCocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.AsignacionCocheraService;
import estacionamiento.service.CocheraService;
import estacionamiento.util.AppLogger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/cupos-cochera-encargado")
public class CuposCocheraServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private CocheraService cocheraService;
    private AsignacionCocheraService asignacionService;

    @Override
    public void init() throws ServletException {
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        this.cocheraService = new CocheraService(
            cocheraRepo,
            new CocheraTipoEstadiaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            new TipoEstadiaRepositoryMySQL()
        );
        this.asignacionService = new AsignacionCocheraService(
            new AsignacionCocheraRepositoryMySQL(),
            new UsuarioRepositoryMySQL(),
            cocheraRepo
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

    private Cochera buscarCocheraEnLista(List<Cochera> cocheras, Integer idCochera) {
        if (idCochera == null || cocheras == null) {
            return null;
        }
        for (Cochera c : cocheras) {
            if (c.getCodigo() != null && c.getCodigo().equals(idCochera)) {
                return c;
            }
        }
        return null;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        if (usuario == null || (usuario.getRol() != RolesUsuario.ADMIN && usuario.getRol() != RolesUsuario.ENCARGADO)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes permisos para configurar cupos de cochera.");
            return;
        }

        String exito = (String) session.getAttribute("exito");
        String error = (String) session.getAttribute("error");
        if (exito != null) {
            request.setAttribute("exito", exito);
            session.removeAttribute("exito");
        }
        if (error != null) {
            request.setAttribute("error", error);
            session.removeAttribute("error");
        }

        try {
            List<Cochera> cocherasAutorizadas = obtenerCocherasAutorizadas(usuario);
            if (cocherasAutorizadas.isEmpty()) {
                request.setAttribute("sinCocheras", true);
                request.getRequestDispatcher("/WEB-INF/views/cuposCochera.jsp").forward(request, response);
                return;
            }

            Cochera cocheraActual = cocherasAutorizadas.get(0);
            String idCocheraParam = request.getParameter("idCochera");
            if (idCocheraParam != null && !idCocheraParam.trim().isEmpty()) {
                int idSolicitado = Integer.parseInt(idCocheraParam.trim());
                Cochera autorizada = buscarCocheraEnLista(cocherasAutorizadas, idSolicitado);
                if (autorizada == null) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes autorización para administrar los cupos de esta cochera.");
                    return;
                }
                cocheraActual = autorizada;
            }

            List<CupoCocheraDTO> cupos = cocheraService.obtenerConfiguracionCupos(cocheraActual.getCodigo());
            long lugaresActivos = cocheraService.obtenerLugaresActivosPorCochera(cocheraActual.getCodigo());
            long lugaresDisponiblesCupos = cocheraService.obtenerLugaresDisponiblesParaCupos(cocheraActual.getCodigo());
            long lugaresMensualistas = Math.max(0L, lugaresActivos - lugaresDisponiblesCupos);
            int cupoMensualistas = cocheraActual.getCupoMensualistas();
            int totalAsignado = cupos.stream().mapToInt(CupoCocheraDTO::getCupo).sum();

            request.setAttribute("cocherasAutorizadas", cocherasAutorizadas);
            request.setAttribute("cocheraActual", cocheraActual);
            request.setAttribute("listaCupos", cupos);
            request.setAttribute("lugaresActivos", lugaresActivos);
            request.setAttribute("lugaresDisponiblesCupos", lugaresDisponiblesCupos);
            request.setAttribute("lugaresMensualistas", lugaresMensualistas);
            request.setAttribute("cupoMensualistas", cupoMensualistas);
            request.setAttribute("totalAsignado", totalAsignado);

            request.getRequestDispatcher("/WEB-INF/views/cuposCochera.jsp").forward(request, response);

        } catch (NumberFormatException e) {
            request.setAttribute("error", "El código de cochera indicado no es válido.");
            request.getRequestDispatcher("/WEB-INF/views/cuposCochera.jsp").forward(request, response);
        } catch (Exception e) {
            AppLogger.error("Error al cargar la configuración de cupos de cochera", e);
            request.setAttribute("error", "Error al cargar los cupos de la cochera: " + e.getMessage());
            request.getRequestDispatcher("/WEB-INF/views/cuposCochera.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        if (usuario == null || (usuario.getRol() != RolesUsuario.ADMIN && usuario.getRol() != RolesUsuario.ENCARGADO)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes permisos para configurar cupos de cochera.");
            return;
        }

        String codigoCocheraParam = request.getParameter("codigoCochera");
        String redirectUrl = request.getContextPath() + "/cupos-cochera-encargado";

        try {
            if (codigoCocheraParam == null || codigoCocheraParam.trim().isEmpty()) {
                throw new IllegalArgumentException("El código de la cochera es obligatorio.");
            }

            int codigoCochera = Integer.parseInt(codigoCocheraParam.trim());
            redirectUrl += "?idCochera=" + codigoCochera;

            // Validación anti-IDOR: el usuario autenticado debe tener permiso explícito sobre la cochera
            List<Cochera> cocherasAutorizadas = obtenerCocherasAutorizadas(usuario);
            if (buscarCocheraEnLista(cocherasAutorizadas, codigoCochera) == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes autorización para modificar los cupos de esta cochera.");
                return;
            }

            String[] idsTipo = request.getParameterValues("idTipoEstadia");
            String[] valoresCupo = request.getParameterValues("cupo");

            if (idsTipo == null || valoresCupo == null || idsTipo.length == 0 || idsTipo.length != valoresCupo.length) {
                throw new IllegalArgumentException("Los datos de cupos enviados están incompletos.");
            }

            Map<Integer, Integer> mapaCupos = new LinkedHashMap<>();
            for (int i = 0; i < idsTipo.length; i++) {
                int idTipo = Integer.parseInt(idsTipo[i].trim());
                int cupo = Integer.parseInt(valoresCupo[i].trim());
                mapaCupos.put(idTipo, cupo);
            }

            String cupoMensualistasParam = request.getParameter("cupoMensualistas");
            int cupoMensualistas = (cupoMensualistasParam != null && !cupoMensualistasParam.trim().isEmpty())
                    ? Integer.parseInt(cupoMensualistasParam.trim())
                    : 0;

            cocheraService.configurarCuposPorCochera(codigoCochera, mapaCupos, cupoMensualistas);
            session.setAttribute("exito", "Los cupos por tipo de estadía y el cupo de mensualistas se actualizaron correctamente.");

        } catch (NumberFormatException e) {
            session.setAttribute("error", "Todos los cupos ingresados deben ser números enteros válidos.");
        } catch (IllegalArgumentException e) {
            session.setAttribute("error", e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado al guardar cupos de cochera", e);
            session.setAttribute("error", "Ocurrió un error inesperado al guardar los cupos.");
        }

        response.sendRedirect(redirectUrl);
    }
}
