package estacionamiento.servlet.api;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.dto.CupoCocheraDTO;
import estacionamiento.dto.api.CocheraApiDTO;
import estacionamiento.repository.mysql.CocheraRepositoryMySQL;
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
import estacionamiento.service.CocheraService;
import estacionamiento.service.NotificacionService;
import estacionamiento.service.ReservaService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/cocheras")
public class CocheraApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private CocheraService cocheraService;
    private ReservaService reservaService;

    @Override
    public void init() throws ServletException {
        CocheraRepositoryMySQL cocheraRepo = new CocheraRepositoryMySQL();
        CocheraTipoEstadiaRepositoryMySQL cocheraTipoRepo = new CocheraTipoEstadiaRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        TipoEstadiaRepositoryMySQL tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();

        this.cocheraService = new CocheraService(cocheraRepo, cocheraTipoRepo, lugarRepo, tipoEstadiaRepo);

        SuscripcionService suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            usuarioRepo,
            new TipoPlanRepositoryMySQL(),
            new PrecioHistoricoTPRepositoryMySQL(),
            new PagoSuscripcionRepositoryMySQL()
        );
        this.reservaService = new ReservaService(
            new ReservaRepositoryMySQL(),
            lugarRepo,
            new VehiculoRepositoryMySQL(),
            usuarioRepo,
            tipoEstadiaRepo,
            new PrecioHistoricoTVRepositoryMySQL(),
            suscripcionService,
            new PagoRepositoryMySQL(),
            new NotificacionService(),
            cocheraTipoRepo
        );
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            String idCocheraParam = request.getParameter("idCochera");
            String idTipoParam = request.getParameter("idTipoEstadia");
            String desdeParam = request.getParameter("fechaDesde");
            String hastaParam = request.getParameter("fechaHasta");

            if (idCocheraParam != null && idTipoParam != null && desdeParam != null && hastaParam != null) {
                int idCochera = Integer.parseInt(idCocheraParam.trim());
                int idTipoEstadia = Integer.parseInt(idTipoParam.trim());
                LocalDateTime desde = LocalDateTime.parse(desdeParam.trim());
                LocalDateTime hasta = LocalDateTime.parse(hastaParam.trim());

                boolean habilitado = reservaService.esModalidadHabilitadaEnCochera(idCochera, idTipoEstadia);
                long disponibles = habilitado
                        ? reservaService.consultarDisponibilidad(idCochera, idTipoEstadia, desde, hasta)
                        : 0L;

                Map<String, Object> disponibilidad = new LinkedHashMap<>();
                disponibilidad.put("idCochera", idCochera);
                disponibilidad.put("idTipoEstadia", idTipoEstadia);
                disponibilidad.put("habilitado", habilitado);
                disponibilidad.put("disponibles", disponibles);
                JsonResponseUtil.enviarOk(response, disponibilidad);
                return;
            }

            List<Cochera> activas = cocheraService.obtenerTodasActivas();
            List<CocheraApiDTO> resultado = new ArrayList<>();
            for (Cochera c : activas) {
                long lugaresActivos = cocheraService.obtenerLugaresActivosPorCochera(c.getCodigo());
                List<CupoCocheraDTO> cupos = cocheraService.obtenerConfiguracionCupos(c.getCodigo());
                resultado.add(new CocheraApiDTO(c, lugaresActivos, cupos));
            }
            JsonResponseUtil.enviarOk(response, resultado);
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error inesperado en GET /api/v1/cocheras", e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo consultar el catálogo de cocheras.");
        }
    }
}
