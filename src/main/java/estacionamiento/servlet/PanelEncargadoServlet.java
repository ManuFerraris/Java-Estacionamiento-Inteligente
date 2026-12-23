package estacionamiento.servlet;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import estacionamiento.domain.Cochera;
import estacionamiento.domain.EstadoPago;
import estacionamiento.domain.EstadoReserva;
import estacionamiento.domain.Lugar;
import estacionamiento.domain.Pago;
import estacionamiento.domain.Reserva;
import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Suscripcion;
import estacionamiento.domain.TipoPago;
import estacionamiento.domain.TipoPlan;
import estacionamiento.domain.Usuario;
import estacionamiento.domain.claves.ReservaId;
import estacionamiento.dto.AccesoMensualistaDTO;
import estacionamiento.dto.CupoCocheraDTO;
import estacionamiento.dto.ResultadoCambioPlanDTO;
import estacionamiento.dto.SalidaDTO;
import estacionamiento.repository.mysql.AsignacionCocheraRepositoryMySQL;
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
import estacionamiento.service.*;
import estacionamiento.util.AppLogger;
import estacionamiento.util.QrTokenUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/panel-encargado")
public class PanelEncargadoServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;
    private AsignacionCocheraService asignacionService;
    private CocheraService cocheraService;
    private LugarService lugarService;
    private ReservaService reservaService;
    private SuscripcionService suscripcionService;
    private UsuarioService usuarioService;
    private TipoPlanService tipoPlanService;
    private CocheraRepositoryMySQL cocheraRepo;

    @Override
    public void init() throws ServletException {
        AsignacionCocheraRepositoryMySQL asignacionRepo = new AsignacionCocheraRepositoryMySQL();
        UsuarioRepositoryMySQL usuarioRepo = new UsuarioRepositoryMySQL();
        this.cocheraRepo = new CocheraRepositoryMySQL();
        CocheraTipoEstadiaRepositoryMySQL cocheraTipoEstadiaRepo = new CocheraTipoEstadiaRepositoryMySQL();
        
        ReservaRepositoryMySQL reservaRepo = new ReservaRepositoryMySQL();
        LugarRepositoryMySQL lugarRepo = new LugarRepositoryMySQL();
        VehiculoRepositoryMySQL vehiculoRepo = new VehiculoRepositoryMySQL();
        TipoEstadiaRepositoryMySQL tipoEstadiaRepo = new TipoEstadiaRepositoryMySQL();
        PrecioHistoricoTVRepositoryMySQL precioRepo = new PrecioHistoricoTVRepositoryMySQL();
        PagoRepositoryMySQL pagoRepo = new PagoRepositoryMySQL();
        
        // Inicializamos también los repos de suscripción para que no vayan en null
        SuscripcionRepositoryMySQL suscripcionRepo = new SuscripcionRepositoryMySQL();
        TipoPlanRepositoryMySQL tipoPlanRepo = new TipoPlanRepositoryMySQL();
        PrecioHistoricoTPRepositoryMySQL precioHistRepo = new PrecioHistoricoTPRepositoryMySQL();
        PagoSuscripcionRepositoryMySQL pagoSuscRepo = new PagoSuscripcionRepositoryMySQL();
        
        NotificacionService notifService = new NotificacionService();
        this.suscripcionService = new SuscripcionService(
            suscripcionRepo, usuarioRepo, tipoPlanRepo, precioHistRepo, pagoSuscRepo
        ); 

        this.asignacionService = new AsignacionCocheraService(asignacionRepo, usuarioRepo, this.cocheraRepo);
        this.cocheraService = new CocheraService(this.cocheraRepo, cocheraTipoEstadiaRepo, lugarRepo, tipoEstadiaRepo);
        this.lugarService = new LugarService(lugarRepo, this.cocheraRepo, cocheraTipoEstadiaRepo, suscripcionRepo);
        this.usuarioService = new UsuarioService(usuarioRepo);
        this.tipoPlanService = new TipoPlanService(tipoPlanRepo);
        this.reservaService = new ReservaService(
            reservaRepo,
            lugarRepo,
            vehiculoRepo,
            usuarioRepo,
            tipoEstadiaRepo,
            precioRepo,
            this.suscripcionService,
            pagoRepo,
            notifService,
            cocheraTipoEstadiaRepo
        );
    }

    private List<Cochera> obtenerCocherasAutorizadas(Usuario usuario) {
        if (usuario == null) {
            return List.of();
        }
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
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;

        // Permitimos ENCARGADO (y ADMIN por si quiere supervisar)
        if (usuario == null || (usuario.getRol() != RolesUsuario.ENCARGADO && usuario.getRol() != RolesUsuario.ADMIN)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        
        // Endpoint para consultar si el Webhook ya aprobó el pago del QR
        if ("verificarPagoMP".equals(request.getParameter("accion"))) {
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            try {
                int idPago = Integer.parseInt(request.getParameter("idPago"));
                EstadoPago estado = reservaService.consultarEstadoPago(idPago);
                response.getWriter().write("{\"estado\":\"" + estado.name() + "\"}");
            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                response.getWriter().write("{\"estado\":\"ERROR\"}");
            }
            return;
        }

        try {
            List<Cochera> misCocheras = obtenerCocherasAutorizadas(usuario);
            if (misCocheras.isEmpty()) {
                request.setAttribute("sinAsignacion", true);
                request.getRequestDispatcher("/WEB-INF/views/panelEncargado.jsp").forward(request, response);
                return;
            }

            String idCocheraParam = request.getParameter("idCochera");
            Cochera cocheraActual = misCocheras.get(0);
            if (idCocheraParam != null && !idCocheraParam.isEmpty()) {
                int idSel = Integer.parseInt(idCocheraParam);
                Cochera autorizada = buscarCocheraEnLista(misCocheras, idSel);
                if (autorizada == null) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes autorización para operar esta cochera.");
                    return;
                }
                cocheraActual = autorizada;
            }

            List<Lugar> lugaresCochera = lugarService.obtenerLugaresPorCochera(cocheraActual.getCodigo());
            List<Reserva> reservasActivas = reservaService.obtenerActivasPorCochera(cocheraActual.getCodigo());
            List<CupoCocheraDTO> cuposCochera = cocheraService.obtenerConfiguracionCupos(cocheraActual.getCodigo());
            long lugaresActivosCochera = cocheraService.obtenerLugaresActivosPorCochera(cocheraActual.getCodigo());
            long lugaresDisponiblesCupos = cocheraService.obtenerLugaresDisponiblesParaCupos(cocheraActual.getCodigo());
            List<Suscripcion> mensualistasCochera = suscripcionService.obtenerMensualistasActivosPorCochera(cocheraActual.getCodigo());

            Map<Integer, Suscripcion> mapaMensualistasPorLugar = new HashMap<>();
            if (mensualistasCochera != null) {
                for (Suscripcion s : mensualistasCochera) {
                    if (s.getLugarFijo() != null && s.getLugarFijo().getCodigo() != null) {
                        mapaMensualistasPorLugar.put(s.getLugarFijo().getCodigo(), s);
                    }
                }
            }

            // 3. Armamos un Mapa (idLugar -> Reserva que está ocupando físicamente el lugar ahora)
            // Un lugar está físicamente ocupado (ROJO) si la reserva está EN_CURSO o SALIDA_PARCIAL
            Map<Integer, Reserva> mapaOcupacionFisica = new HashMap<>();
            for (Reserva r : reservasActivas) {
                if (r.getLugar() != null && 
                   (r.getEstado() == EstadoReserva.EN_CURSO || r.getEstado() == EstadoReserva.SALIDA_PARCIAL)) {
                    mapaOcupacionFisica.put(r.getLugar().getCodigo(), r);
                }
            }

            List<Usuario> listaClientesActivos = usuarioService.obtenerTodos().stream()
                    .filter(u -> u.getFechaBaja() == null && u.getRol() == RolesUsuario.CLIENTE)
                    .toList();

            List<TipoPlan> listaPlanesMensualistas = tipoPlanService.obtenerTodosLosTiposDePlan().stream()
                    .filter(p -> p.getFechaBaja() == null && p.isIncluyeBoxMensual())
                    .toList();

            List<Lugar> lugaresDisponiblesMensualista = lugaresCochera.stream()
                    .filter(l -> l.getFechaBaja() == null
                            && !"Inactivo".equalsIgnoreCase(l.getDescripcion())
                            && !mapaMensualistasPorLugar.containsKey(l.getCodigo())
                            && !mapaOcupacionFisica.containsKey(l.getCodigo()))
                    .toList();

            request.setAttribute("cocheraActual", cocheraActual);
            request.setAttribute("misCocheras", misCocheras);
            request.setAttribute("lugaresCochera", lugaresCochera);
            request.setAttribute("reservasActivas", reservasActivas);
            request.setAttribute("mapaOcupacionFisica", mapaOcupacionFisica);
            request.setAttribute("mapaMensualistasPorLugar", mapaMensualistasPorLugar);
            request.setAttribute("mensualistasCochera", mensualistasCochera);
            request.setAttribute("cuposCochera", cuposCochera);
            request.setAttribute("lugaresActivosCochera", lugaresActivosCochera);
            request.setAttribute("lugaresDisponiblesCupos", lugaresDisponiblesCupos);
            request.setAttribute("listaClientesActivos", listaClientesActivos);
            request.setAttribute("listaPlanesMensualistas", listaPlanesMensualistas);
            request.setAttribute("lugaresDisponiblesMensualista", lugaresDisponiblesMensualista);

            request.getRequestDispatcher("/WEB-INF/views/panelEncargado.jsp").forward(request, response);

        } catch (Exception e) {
        	AppLogger.error("Error al cargar el panel operativo del encargado", e);
            request.setAttribute("error", "Ocurrió un error al cargar el panel operativo. Intentá nuevamente.");
            request.getRequestDispatcher("/WEB-INF/views/panelEncargado.jsp").forward(request, response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Usuario usuario = (session != null) ? (Usuario) session.getAttribute("usuarioLogueado") : null;
        if (usuario == null || (usuario.getRol() != RolesUsuario.ENCARGADO && usuario.getRol() != RolesUsuario.ADMIN)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes permisos operativos sobre la cochera.");
            return;
        }

        String accion = request.getParameter("accion");
        String idCocheraActual = request.getParameter("codigoCochera");
        String sufijoRedirect = (idCocheraActual != null && !idCocheraActual.isEmpty()) ? "?idCochera=" + idCocheraActual : "";
        
        try {
            // Validación anti-IDOR (SEC-05): toda operación POST exige codigoCochera autorizado
            if (idCocheraActual == null || idCocheraActual.trim().isEmpty()) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Debe indicar una cochera válida para operar.");
                return;
            }
            int codigoCocheraAutorizada = Integer.parseInt(idCocheraActual.trim());
            List<Cochera> cocherasAutorizadas = obtenerCocherasAutorizadas(usuario);
            if (buscarCocheraEnLista(cocherasAutorizadas, codigoCocheraAutorizada) == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "No tienes autorización para operar sobre esta cochera.");
                return;
            }

            if ("asignarMensualista".equals(accion)) {
                int numeroUsuario = Integer.parseInt(request.getParameter("numeroUsuario"));
                int codigoPlan = Integer.parseInt(request.getParameter("codigoPlan"));
                String codigoLugarParam = request.getParameter("codigoLugar");
                if (codigoLugarParam == null || codigoLugarParam.trim().isEmpty()) {
                    throw new IllegalArgumentException("Debés seleccionar un box físico específico para asignar al mensualista.");
                }
                int codigoLugar = Integer.parseInt(codigoLugarParam.trim());

                ResultadoCambioPlanDTO resultado = suscripcionService.cambiarOContratarPlanPorOperador(
                    numeroUsuario, codigoPlan, codigoCocheraAutorizada, codigoLugar, usuario.getRol()
                );
                request.getSession().setAttribute("exito", resultado.getMensaje());

            } else if ("accesoMensualista".equals(accion)) {
                String entrada = request.getParameter("codigoQRoPatente");
                String operacion = request.getParameter("operacion");
                AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(entrada, operacion, codigoCocheraAutorizada);
                request.getSession().setAttribute("exito", acceso.getMensaje());

            } else if ("registrarIngreso".equals(accion)) {
                String codigoQR = request.getParameter("codigoQR");
                if (esEntradaMensualista(codigoQR)) {
                    AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(codigoQR, "INGRESO", codigoCocheraAutorizada);
                    request.getSession().setAttribute("exito", acceso.getMensaje());
                } else {
                    ReservaId idReserva = construirReservaIdDesdeRequest(request);
                    reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraAutorizada);
                    reservaService.registrarIngreso(idReserva);
                    request.getSession().setAttribute("exito", "¡Ingreso registrado! Barrera abierta para la patente " + idReserva.getPatenteVehiculo());
                }
                
            } else if ("procesarSalida".equals(accion)) {
                String codigoQR = request.getParameter("codigoQR");
                if (esEntradaMensualista(codigoQR)) {
                    AccesoMensualistaDTO acceso = suscripcionService.validarAccesoBarreraMensualista(codigoQR, "SALIDA", codigoCocheraAutorizada);
                    request.getSession().setAttribute("exito", acceso.getMensaje());
                } else {
                    ReservaId idReserva = construirReservaIdDesdeRequest(request);
                    reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraAutorizada);
                    boolean esDefinitiva = Boolean.parseBoolean(request.getParameter("esDefinitiva"));
                    
                    SalidaDTO resultado = reservaService.procesarIntentoSalida(idReserva, esDefinitiva);
                    
                    if (resultado.isBarreraAbierta()) {
                        request.getSession().setAttribute("exito", resultado.getMensaje());
                    } else {
                        request.getSession().setAttribute("error", resultado.getMensaje() + " Monto a cobrar: $" + resultado.getMontoDeuda());
                        request.getSession().setAttribute("reservaPendientePago", idReserva);
                        request.getSession().setAttribute("montoPendientePago", resultado.getMontoDeuda());
                    }
                }
                
            } else if ("cobrarEfectivo".equals(accion)) {
                ReservaId idReserva = construirReservaIdDesdeRequest(request);
                reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraAutorizada);
                String tipoPagoParam = request.getParameter("tipoPago");
                TipoPago tipoPago = (tipoPagoParam != null && !tipoPagoParam.isEmpty())
                        ? TipoPago.valueOf(tipoPagoParam)
                        : TipoPago.EFECTIVO;
                
                SalidaDTO cobro = reservaService.cobrarYLiberarBarrera(idReserva, tipoPago);
                
                request.getSession().setAttribute("exito", cobro.getMensaje());
                request.getSession().removeAttribute("reservaPendientePago");
                request.getSession().removeAttribute("montoPendientePago");
                
            } else if ("generarQrMP".equals(accion)) {
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                try {
                    ReservaId idReserva = construirReservaIdDesdeRequest(request);
                    reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraAutorizada);
                    Reserva reserva = reservaService.obtenerReservaConDeudaPendiente(idReserva);
                    Pago pagoPendiente = reserva.getPagoSaldo();

                    String concepto = "Excedente Estadía - " + idReserva.getPatenteVehiculo();
                    MercadoPagoService mpService = new MercadoPagoService();
                    String urlCheckout = mpService.crearPreferencia(
                        concepto,
                        pagoPendiente.getMonto(),
                        pagoPendiente.getNumero(),
                        reserva.getUsuario().getMail()
                    );

                    String json = "{\"ok\":true,\"idPago\":" + pagoPendiente.getNumero()
                                + ",\"urlCheckout\":\"" + urlCheckout + "\"}";
                    response.getWriter().write(json);
                } catch (SecurityException se) {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    String msg = (se.getMessage() != null) ? se.getMessage().replace("\"", "'") : "Sin autorización.";
                    response.getWriter().write("{\"ok\":false,\"error\":\"" + msg + "\"}");
                } catch (IllegalArgumentException e) {
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    String msg = (e.getMessage() != null) ? e.getMessage().replace("\"", "'") : "Solicitud inválida.";
                    response.getWriter().write("{\"ok\":false,\"error\":\"" + msg + "\"}");
                } catch (Exception e) {
                    AppLogger.error("Error al generar QR de Mercado Pago en barrera", e);
                    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                    response.getWriter().write("{\"ok\":false,\"error\":\"No se pudo generar el QR de pago en este momento.\"}");
                }
                return; // Importante: cortamos acá para NO ejecutar el sendRedirect del final

            } else if ("liberarPorMP".equals(accion)) {
                ReservaId idReserva = construirReservaIdDesdeRequest(request);
                reservaService.validarReservaPerteneceACochera(idReserva, codigoCocheraAutorizada);
                SalidaDTO salida = reservaService.liberarBarreraPorPagoMP(idReserva);

                request.getSession().setAttribute("exito", salida.getMensaje());
                request.getSession().removeAttribute("reservaPendientePago");
                request.getSession().removeAttribute("montoPendientePago"); 
                
            } else if ("crearLugar".equals(accion)) {
                int piso = Integer.parseInt(request.getParameter("numeroPiso"));
                String descripcion = request.getParameter("descripcion");

                Cochera cochera = cocheraRepo.buscarPorClave(codigoCocheraAutorizada);
                if (cochera == null) {
                    throw new IllegalArgumentException("La cochera seleccionada no es válida.");
                }

                Lugar nuevoLugar = new Lugar();
                nuevoLugar.setNumeroPiso(piso);
                nuevoLugar.setDescripcion(descripcion);
                nuevoLugar.setCochera(cochera);
                
                lugarService.registrarLugar(nuevoLugar);
                request.getSession().setAttribute("exito", "Nuevo lugar físico (Piso " + piso + ") registrado en la cochera.");
                
            } else if ("editarLugar".equals(accion)) {
                int codigoLugar = Integer.parseInt(request.getParameter("codigoLugar"));
                int piso = Integer.parseInt(request.getParameter("numeroPiso"));
                String descripcion = request.getParameter("descripcion");

                if (descripcion == null || descripcion.trim().isEmpty()) {
                    throw new IllegalArgumentException("La descripción del lugar no puede estar vacía.");
                }

                Cochera cochera = cocheraRepo.buscarPorClave(codigoCocheraAutorizada);
                if (cochera == null) {
                    throw new IllegalArgumentException("La cochera seleccionada no es válida.");
                }

                Lugar datosActualizados = new Lugar();
                datosActualizados.setNumeroPiso(piso);
                datosActualizados.setDescripcion(descripcion.trim());
                datosActualizados.setCochera(cochera);

                lugarService.actualizarLugarEnCochera(codigoLugar, datosActualizados, codigoCocheraAutorizada);
                request.getSession().setAttribute("exito", "El Box #" + codigoLugar + " fue actualizado/reactivado correctamente.");
                
            } else if ("bajaLugar".equals(accion)) {
                int codigoLugar = Integer.parseInt(request.getParameter("codigoLugar"));
                lugarService.darDeBajaLugarEnCochera(codigoLugar, codigoCocheraAutorizada);
                request.getSession().setAttribute("exito", "El lugar #" + codigoLugar + " fue marcado como Inactivo.");
            }
            
            response.sendRedirect(request.getContextPath() + "/panel-encargado" + sufijoRedirect);
            
        } catch (SecurityException e) {
            AppLogger.warn("[PANEL_ENCARGADO] Validación QR o autorización rechazada (acción=" + accion + "): " + e.getMessage());
            request.getSession().setAttribute("error", e.getMessage());
            response.sendRedirect(request.getContextPath() + "/panel-encargado" + sufijoRedirect);
        } catch (IllegalArgumentException e) {
            if ("registrarIngreso".equals(accion) || "procesarSalida".equals(accion)) {
                AppLogger.warn("[PANEL_ENCARGADO] Lectura QR rechazada (acción=" + accion + "): " + e.getMessage());
            }
            request.getSession().setAttribute("error", e.getMessage());
            response.sendRedirect(request.getContextPath() + "/panel-encargado" + sufijoRedirect);
        } catch (Exception e) {
        	AppLogger.error("Error en la operación de cochera (acción: " + accion + ")", e);
            request.getSession().setAttribute("error", "Ocurrió un error inesperado al procesar la operación de cochera.");
            response.sendRedirect(request.getContextPath() + "/panel-encargado" + sufijoRedirect);
        }
    }

    private boolean esEntradaMensualista(String codigoQR) {
        if (codigoQR == null || codigoQR.trim().isEmpty()) {
            return false;
        }
        String limpio = codigoQR.trim();
        if (QrTokenUtil.pareceTokenReserva(limpio)) {
            return false;
        }
        return limpio.toUpperCase().startsWith("SUSC|") || !limpio.contains("|");
    }

    /**
     * Permite armar el ReservaId validando la firma HMAC-SHA256 del token QR compacto
     * ({@code Base64URL(payload).Base64URL(hmac)}) o desde los campos internos de cabina.
     */
    private ReservaId construirReservaIdDesdeRequest(HttpServletRequest request) {
        String codigoQR = request.getParameter("codigoQR");
        if (codigoQR != null && !codigoQR.trim().isEmpty()) {
            return QrTokenUtil.validarYDecodificar(codigoQR);
        }

        // Si no vino por string QR unificado (ej. modal de cobro de excedente en cabina), leemos los inputs individuales
        String patente = request.getParameter("patente");
        int numUsuario = Integer.parseInt(request.getParameter("numeroUsuario"));
        int numTipoEstadia = Integer.parseInt(request.getParameter("numeroTipoEstadia"));
        LocalDateTime fechaDesde = LocalDateTime.parse(request.getParameter("fechaDesde"));
        
        return new ReservaId(patente, numUsuario, numTipoEstadia, fechaDesde);
    }
}