package estacionamiento.servlet;

import java.io.IOException;
import java.util.List;

import estacionamiento.domain.TipoVehiculo;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.Vehiculo;

import estacionamiento.repository.mysql.TipoVehiculoRepositoryMySQL;
import estacionamiento.repository.mysql.VehiculoRepositoryMySQL;
import estacionamiento.service.VehiculoService;
import estacionamiento.util.AppLogger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/mis-vehiculos-user")
public class MisVehiculosServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;
    
    private VehiculoService vehiculoService;

    @Override
    public void init() throws ServletException {
        this.vehiculoService = new VehiculoService(
            new VehiculoRepositoryMySQL(),
            new TipoVehiculoRepositoryMySQL()
        );
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");

        try {
            List<TipoVehiculo> tiposVehiculo = vehiculoService.obtenerTiposVehiculoDisponibles();
            request.setAttribute("tiposVehiculo", tiposVehiculo);

            List<Vehiculo> misVehiculos = vehiculoService.obtenerVehiculosPorUsuario(cliente.getNumero());
            request.setAttribute("misVehiculos", misVehiculos);

            request.getRequestDispatcher("/WEB-INF/views/misVehiculos.jsp").forward(request, response);
            
        } catch (Exception e) {
        	AppLogger.error("Error al cargar la flota de vehículos para el usuario: " + (cliente != null ? cliente.getNombre() : "Desconocido"), e);
            request.setAttribute("error", "Error al cargar tu flota de vehículos.");
            request.getRequestDispatcher("/WEB-INF/views/misVehiculos.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        Usuario cliente = (Usuario) request.getSession().getAttribute("usuarioLogueado");
        String accion = request.getParameter("accion");
        
        try {
            if ("agregar".equals(accion)) {
                String patente = request.getParameter("patente");
                String descripcion = request.getParameter("descripcion");
                Integer idTipoVehiculo = Integer.parseInt(request.getParameter("idTipoVehiculo"));

                vehiculoService.registrarVehiculoCliente(cliente, patente, descripcion, idTipoVehiculo);
                request.getSession().setAttribute("exito", "Vehículo registrado correctamente.");

            } else if ("eliminar".equals(accion)) {
                String patente = request.getParameter("patente");
                vehiculoService.eliminarVehiculoCliente(cliente, patente);
                request.getSession().setAttribute("exito", "Vehículo eliminado de tu flota.");
            }

        } catch (IllegalArgumentException e) {
            request.getSession().setAttribute("error", e.getMessage());
        } catch (Exception e) {
        	AppLogger.error("Error inesperado en la gestión de vehículos (acción: " + accion + ") para el usuario " + (cliente != null ? cliente.getNombre() : "Desconocido"), e);
            request.getSession().setAttribute("error", "Ocurrió un error inesperado. Verifica si el vehículo tiene reservas asociadas.");
        }
        
        response.sendRedirect(request.getContextPath() + "/mis-vehiculos-user");
    }
}