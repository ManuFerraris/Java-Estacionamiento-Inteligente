package estacionamiento.servlet;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.CocheraService;
import estacionamiento.service.LugarService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.service.TipoPlanService;
import estacionamiento.service.UsuarioService;
import estacionamiento.util.AppLogger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/suscripciones-oficina")
public class SuscripcionOficinaServlet extends HttpServlet {
	
	private static final long serialVersionUID = 1L;
    private SuscripcionService suscripcionService;
    private UsuarioService usuarioService;
    private TipoPlanService tipoPlanService;
    private CocheraService cocheraService;
    private LugarService lugarService;

    @Override
    public void init() throws ServletException {
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        TipoPlanRepositoryMySQL planRepo = new TipoPlanRepositoryMySQL();
        PrecioHistoricoTPRepositoryMySQL precioRepo = new PrecioHistoricoTPRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoRepo = new PagoSuscripcionRepositoryMySQL();
        SuscripcionRepositoryMySQL suscRepo = new SuscripcionRepositoryMySQL();
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        CocheraTipoEstadiaRepositoryMySQL cocheraTipoRepo = new CocheraTipoEstadiaRepositoryMySQL();
        
        this.usuarioService = new UsuarioService(usuarioRepo);
        this.tipoPlanService = new TipoPlanService(planRepo);
        this.cocheraService = new CocheraService(
            cocheraRepo, cocheraTipoRepo, lugarRepo, new TipoEstadiaRepositoryMySQL()
        );
        this.lugarService = new LugarService(lugarRepo, cocheraRepo, cocheraTipoRepo, suscRepo);
        
        this.suscripcionService = new SuscripcionService(
            suscRepo, 
            usuarioRepo, 
            planRepo,
            precioRepo,
            pagoRepo
        );
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String mensajeExito = (String) request.getSession().getAttribute("exito");
        if (mensajeExito != null) {
            request.setAttribute("exito", mensajeExito);
            request.getSession().removeAttribute("exito");
        }

        try {
            // Mandamos los datos para llenar los <select> del formulario
            List<Usuario> usuarios = usuarioService.obtenerTodos();
            List<TipoPlan> planes = tipoPlanService.obtenerTodosLosTiposDePlan();
            List<Suscripcion> suscripciones = suscripcionService.obtenerTodas();
            List<Cochera> cocherasActivas = cocheraService.obtenerTodasActivas();
            List<Lugar> lugaresActivos = lugarService.obtenerTodosLosLugares().stream()
                    .filter(l -> l.getFechaBaja() == null)
                    .toList();

            request.setAttribute("listaUsuarios", usuarios);
            request.setAttribute("listaTiposPlan", planes);
            request.setAttribute("listaSuscripciones", suscripciones);
            request.setAttribute("listaCocherasActivas", cocherasActivas);
            request.setAttribute("listaLugaresActivos", lugaresActivos);

            request.getRequestDispatcher("/WEB-INF/views/suscripcionesOficina.jsp").forward(request, response);
        } catch (Exception e) {
        	AppLogger.error("Error al cargar la pantalla de gestión de suscripciones de oficina", e);
            request.setAttribute("error", "Ocurrió un error al cargar la pantalla de suscripciones.");
            request.getRequestDispatcher("/WEB-INF/views/suscripcionesOficina.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            String accion = request.getParameter("accion");
            if (accion == null || accion.trim().isEmpty()) {
                accion = "crear";
            }

            int numeroUsuario;
            int codigoPlan;

            switch (accion) {
                case "cancelar":
                    numeroUsuario = Integer.parseInt(request.getParameter("numeroUsuario"));
                    codigoPlan = Integer.parseInt(request.getParameter("codigoPlan"));
                    LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));
                    
                    suscripcionService.cancelarSuscripcionManual(numeroUsuario, codigoPlan, fechaDesde);
                    request.getSession().setAttribute("exito", "Suscripción cancelada correctamente.");
                    break;

                case "cancelarDowngrade":
                    numeroUsuario = Integer.parseInt(request.getParameter("numeroUsuario"));
                    suscripcionService.cancelarDowngradeProgramado(numeroUsuario);
                    request.getSession().setAttribute("exito", "El cambio de plan programado fue cancelado correctamente.");
                    break;

                case "crear":
                default:
                    Usuario operador = (Usuario) request.getSession().getAttribute("usuarioLogueado");
                    numeroUsuario = Integer.parseInt(request.getParameter("numeroUsuario"));
                    codigoPlan = Integer.parseInt(request.getParameter("codigoPlan"));
                    Integer codigoCochera = parseEnteroOpcional(request.getParameter("codigoCochera"));
                    Integer codigoLugar = parseEnteroOpcional(request.getParameter("codigoLugar"));
                    
                    ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlanPorOperador(
                        numeroUsuario,
                        codigoPlan,
                        codigoCochera,
                        codigoLugar,
                        operador != null ? operador.getRol() : null
                    );
                    request.getSession().setAttribute("exito", resultado.getMensaje());
                    break;
            }

            response.sendRedirect(request.getContextPath() + "/suscripciones-oficina");

        } catch (IllegalArgumentException e) {
            request.setAttribute("error", "Error de validación: " + e.getMessage());
            doGet(request, response);
        } catch (Exception e) {
        	AppLogger.error("Error inesperado en la gestión administrativa de suscripciones (acción: " + request.getParameter("accion") + ")", e);
            request.setAttribute("error", "Ocurrió un error inesperado al procesar la suscripción.");
            doGet(request, response);
        }
    }

    private Integer parseEnteroOpcional(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Los parámetros seleccionados no son válidos.");
        }
    }
}
