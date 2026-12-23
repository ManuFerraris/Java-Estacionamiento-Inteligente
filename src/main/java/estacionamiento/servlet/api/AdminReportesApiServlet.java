package estacionamiento.servlet.api;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoSuscripcion;
import estacionamiento.dto.EstadisticaResumenDTO;
import estacionamiento.dto.FilaReporteFinancieroDTO;
import estacionamiento.dto.PadronMorosidadDTO;
import estacionamiento.repository.mysql.PagoSuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.PrecioHistoricoTPRepositoryMySQL;
import estacionamiento.repository.mysql.ReporteFinancieroRepository;
import estacionamiento.repository.mysql.SuscripcionRepositoryMySQL;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.repository.mysql.UsuarioRepositoryMySQL;
import estacionamiento.service.EstadisticaService;
import estacionamiento.service.ReporteFinancieroService;
import estacionamiento.service.SuscripcionService;
import estacionamiento.util.AppLogger;
import estacionamiento.util.JsonResponseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/v1/admin/*")
public class AdminReportesApiServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private EstadisticaService estadisticaService;
    private ReporteFinancieroService reporteFinancieroService;
    private SuscripcionService suscripcionService;

    @Override
    public void init() throws ServletException {
        this.estadisticaService = new EstadisticaService();
        this.reporteFinancieroService = new ReporteFinancieroService(new ReporteFinancieroRepository());
        this.suscripcionService = new SuscripcionService(
            new SuscripcionRepositoryMySQL(),
            new UsuarioRepositoryMySQL(),
            new TipoPlanRepositoryMySQL(),
            new PrecioHistoricoTPRepositoryMySQL(),
            new PagoSuscripcionRepositoryMySQL()
        );
    }

    private LocalDateTime parsearInicioDia(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return null;
        return LocalDate.parse(fechaStr.trim()).atStartOfDay();
    }

    private LocalDateTime parsearFinDia(String fechaStr) {
        if (fechaStr == null || fechaStr.trim().isEmpty()) return null;
        return LocalDate.parse(fechaStr.trim()).atTime(LocalTime.MAX);
    }

    private String limpiarOpcional(String val) {
        return (val != null && !val.trim().isEmpty()) ? val.trim() : null;
    }

    private BigDecimal sumarRecaudadoAprobado(List<FilaReporteFinancieroDTO> filas) {
        BigDecimal total = BigDecimal.ZERO;
        if (filas == null) return total;
        for (FilaReporteFinancieroDTO f : filas) {
            if ("APROBADO".equalsIgnoreCase(f.getEstadoPago()) && f.getMonto() != null) {
                total = total.add(f.getMonto());
            }
        }
        return total;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = request.getPathInfo();
        try {
            if ("/reportes".equals(path)) {
                LocalDateTime desde = parsearInicioDia(request.getParameter("desde"));
                LocalDateTime hasta = parsearFinDia(request.getParameter("hasta"));
                String tipoVehiculo = limpiarOpcional(request.getParameter("tipoVehiculo"));
                String estado = limpiarOpcional(request.getParameter("estado"));
                String origenIngreso = limpiarOpcional(request.getParameter("origenIngreso"));
                if (origenIngreso == null) origenIngreso = "TODOS";

                EstadisticaResumenDTO resumenDemanda = estadisticaService.obtenerResumen(desde, hasta, tipoVehiculo, estado);
                List<FilaReporteFinancieroDTO> filasFinanciero = reporteFinancieroService.generarReporte(desde, hasta, origenIngreso);
                BigDecimal totalRecaudado = sumarRecaudadoAprobado(filasFinanciero);
                List<PadronMorosidadDTO> padronCompleto = suscripcionService.obtenerPadronMorosidad(null, null);

                long suscriptoresActivos = padronCompleto.stream()
                    .filter(p -> p.getEstadoSuscripcion() == EstadoSuscripcion.ACTIVA)
                    .count();
                long comprobantesPendientesOVencidos = padronCompleto.stream()
                    .filter(p -> p.getEstadoUltimoPago() == EstadoPago.PENDIENTE
                        || p.getEstadoUltimoPago() == EstadoPago.VENCIDO)
                    .count();

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("demandaResumen", resumenDemanda);
                data.put("demandaPorVehiculo", estadisticaService.obtenerReservasPorTipoVehiculo(desde, hasta, estado));
                data.put("demandaPorEstado", estadisticaService.obtenerReservasPorEstado(desde, hasta, tipoVehiculo));
                data.put("totalRecaudado", totalRecaudado);
                data.put("cantidadMovimientosFinancieros", filasFinanciero.size());
                data.put("totalSuscriptoresPadron", padronCompleto.size());
                data.put("suscriptoresActivos", suscriptoresActivos);
                data.put("comprobantesConDeuda", comprobantesPendientesOVencidos);
                JsonResponseUtil.enviarOk(response, data);
                return;
            }

            if ("/reportes/demanda".equals(path)) {
                LocalDateTime desde = parsearInicioDia(request.getParameter("desde"));
                LocalDateTime hasta = parsearFinDia(request.getParameter("hasta"));
                String tipoVehiculo = limpiarOpcional(request.getParameter("tipoVehiculo"));
                String estado = limpiarOpcional(request.getParameter("estado"));

                Map<String, Object> data = new LinkedHashMap<>();
                data.put("resumen", estadisticaService.obtenerResumen(desde, hasta, tipoVehiculo, estado));
                data.put("porVehiculo", estadisticaService.obtenerReservasPorTipoVehiculo(desde, hasta, estado));
                data.put("porEstado", estadisticaService.obtenerReservasPorEstado(desde, hasta, tipoVehiculo));
                JsonResponseUtil.enviarOk(response, data);
                return;
            }

            if ("/reportes/financiero".equals(path)) {
                LocalDateTime desde = parsearInicioDia(request.getParameter("fechaDesde"));
                LocalDateTime hasta = parsearFinDia(request.getParameter("fechaHasta"));
                String origenIngreso = limpiarOpcional(request.getParameter("origenIngreso"));
                if (origenIngreso == null) origenIngreso = "TODOS";

                List<FilaReporteFinancieroDTO> filas = reporteFinancieroService.generarReporte(desde, hasta, origenIngreso);
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("filas", filas);
                data.put("totalRecaudado", sumarRecaudadoAprobado(filas));
                JsonResponseUtil.enviarOk(response, data);
                return;
            }

            if ("/padron-morosidad".equals(path)) {
                String filtroSuscripcion = limpiarOpcional(request.getParameter("filtroSuscripcion"));
                String filtroPago = limpiarOpcional(request.getParameter("filtroPago"));
                List<PadronMorosidadDTO> padron = suscripcionService.obtenerPadronMorosidad(filtroSuscripcion, filtroPago);
                JsonResponseUtil.enviarOk(response, padron);
                return;
            }

            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint no encontrado.");
        } catch (IllegalArgumentException e) {
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (Exception e) {
            AppLogger.error("Error en GET /api/v1/admin" + (path != null ? path : ""), e);
            JsonResponseUtil.enviarError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "No se pudo generar el reporte administrativo.");
        }
    }
}
