package estacionamiento.servlet.api;

import java.io.IOException;
import java.util.List;

import estacionamiento.domain.PagoSuscripcion;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.Vehiculo;
import estacionamiento.dto.PoliticaReservaPlanDTO;
import estacionamiento.dto.api.MiPlanApiDTO;
import estacionamiento.repository.mysql.CocheraTipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.LugarRepositoryMySQL;
import estacionamiento.repository.mysql.PagoRepositoryMySQL;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTVRepositoryMySQL;
import estacionamiento.repository.mysql.ReservaRepositoryMySQL;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoEstadiaRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.PagoSuscripcionService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.service.VehiculoService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/suscripciones/*")
public class SuscripcionApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private SuscripcionService suscripcionService;
    private ReservaService reservaService;
    private PagoSuscripcionService pagoSuscripcionService;
    private VehiculoService vehiculoService;

    @Override
    public void init() throws ServletException {
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoSuscRepo = new PagoSuscripcionRepositoryMySQL();
        VehiculoRepositoryMySQL vehiculoRepo = new VehiculoRepositoryMySQL();

        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            usuarioRepo,
            new TipoPlanRepositoryMySQL(),
            new PrecioHistoricoTPRepositoryMySQL(),
            pagoSuscRepo
        );
        this.reservaService = new ReservaService(
            new ReservaRepositoryMySQL(),
            new LugarRepositoryMySQL(),
            vehiculoRepo,
            usuarioRepo,
            new TipoEstadiaRepositoryMySQL(),
            new PrecioHistoricoTVRepositoryMySQL(),
            this.suscripcionService,
            new PagoRepositoryMySQL(),
            new NotificacionService(),
            new CocheraTipoEstadiaRepositoryMySQL()
        );
        this.pagoSuscripcionService = new PagoSuscripcionService(pagoSuscRepo);
        this.vehiculoService = new VehiculoService(vehiculoRepo);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String pathInfo = request.getPathInfo();
        if (!"/mi-plan".equals(pathInfo)) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
            return;
        }

        try {
            Integer userId = (Integer) request.getAttribute(JwtUtil.ATTR_USER_ID);
            Suscripcion activa = suscripcionService.obtenerActivaPorUsuario(userId);
            PoliticaReservaPlanDTO politica = reservaService.obtenerPoliticaReservaParaUsuario(userId);
            List<PagoSuscripcion> pendientes = pagoSuscripcionService.obtenerPendientesPorUsuario(userId);
            List<Vehiculo> vehiculos = vehiculoService.obtenerVehiculosPorUsuario(userId);

            MiPlanApiDTO dto = MiPlanApiDTO.construir(activa, politica, pendientes, vehiculos);
            JsonResponseUtil.enviarOk(response, dto);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/suscripciones/mi-plan", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo obtener la información de tu suscripción.");
        }
    }
}
