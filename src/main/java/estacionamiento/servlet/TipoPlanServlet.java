package estacionamiento.servlet;

import estacionamiento.domain.TipoPlan;
import estacionamiento.repository.mysql.TipoPlanRepositoryMySQL;
import estacionamiento.service.TipoPlanService;
import estacionamiento.util.AppLogger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

@WebServlet("/tipoPlanes-oficina")
public class TipoPlanServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;
    private TipoPlanService tipoPlanService;
    
    @Override
    public void init() throws ServletException {
        this.tipoPlanService = new TipoPlanService(new TipoPlanRepositoryMySQL());
    }
    
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String mensajeExito = (String) request.getSession().getAttribute("exito");
        if (mensajeExito != null) {
            request.setAttribute("exito", mensajeExito);
            request.getSession().removeAttribute("exito");
        }
        
        try {
            List<TipoPlan> planes = tipoPlanService.obtenerTodosLosTiposDePlan();
            request.setAttribute("listaTiposPlan", planes);
            request.getRequestDispatcher("/WEB-INF/views/tipoPlanes.jsp").forward(request, response);
        } catch(Exception e) {
        	AppLogger.error("Error al cargar la lista de tipos de planes", e);
            request.setAttribute("error", "Ocurrió un error al cargar los tipos de plan.");
            request.getRequestDispatcher("/WEB-INF/views/tipoPlanes.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        try {
            String accion = request.getParameter("accion");
            if (accion == null || accion.trim().isEmpty()) {
                accion = "crear";
            }

            switch (accion) {
                case "bajaLogica":
                    int codigoBaja = Integer.parseInt(request.getParameter("codigo"));
                    tipoPlanService.darDeBaja(codigoBaja);
                    request.getSession().setAttribute("exito", "El plan fue dado de baja correctamente.");
                    break;
                    
                case "altaLogica":
                    int codigoAlta = Integer.parseInt(request.getParameter("codigo"));
                    tipoPlanService.darDeAltaPostBaja(codigoAlta);
                    request.getSession().setAttribute("exito", "El plan fue reactivado correctamente.");
                    break;

                case "editar":
                    int codigoEditar = Integer.parseInt(request.getParameter("codigo"));
                    TipoPlan planEditado = new TipoPlan();
                    planEditado.setNombre(request.getParameter("nombre"));
                    planEditado.setDetalle(request.getParameter("detalle"));
                    planEditado.setPorcentajeDescuento(parseEnteroOpcional(request.getParameter("porcentajeDescuento"), 0));
                    planEditado.setDiasAnticipacionMax(parseEnteroOpcional(request.getParameter("diasAnticipacionMax"), 7));
                    planEditado.setReembolsoCancelacion24h(request.getParameter("reembolsoCancelacion24h") != null);
                    planEditado.setIncluyeBoxMensual(request.getParameter("incluyeBoxMensual") != null);
                    
                    tipoPlanService.actualizarTipoPlan(codigoEditar, planEditado);
                    request.getSession().setAttribute("exito", "Plan actualizado correctamente.");
                    break;

                case "crear":
                default:
                    TipoPlan nuevoPlan = new TipoPlan();
                    nuevoPlan.setNombre(request.getParameter("nombre"));
                    nuevoPlan.setDetalle(request.getParameter("detalle"));
                    nuevoPlan.setPorcentajeDescuento(parseEnteroOpcional(request.getParameter("porcentajeDescuento"), 0));
                    nuevoPlan.setDiasAnticipacionMax(parseEnteroOpcional(request.getParameter("diasAnticipacionMax"), 7));
                    nuevoPlan.setReembolsoCancelacion24h(request.getParameter("reembolsoCancelacion24h") != null);
                    nuevoPlan.setIncluyeBoxMensual(request.getParameter("incluyeBoxMensual") != null);
                    
                    tipoPlanService.registrarTipoPlan(nuevoPlan);
                    request.getSession().setAttribute("exito", "El plan fue registrado correctamente.");
                    break;
            }
            
            response.sendRedirect(request.getContextPath() + "/tipoPlanes-oficina");
            
        } catch (IllegalArgumentException e) {
            request.setAttribute("error", "Error de validación: " + e.getMessage());
            doGet(request, response);
        } catch (Exception e) {
        	AppLogger.error("Error inesperado en la gestión de tipos de planes (acción: " + request.getParameter("accion") + ")", e);
            request.setAttribute("error", "Ocurrió un error inesperado al procesar el tipo de plan.");
            doGet(request, response);
        }
    }

    private Integer parseEnteroOpcional(String valor, int valorPorDefecto) {
        if (valor == null || valor.trim().isEmpty()) {
            return valorPorDefecto;
        }
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Los parámetros numéricos del plan deben ser números enteros válidos.");
        }
    }
}