<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="estacionamiento.domain.Cochera" %>
<%@ page import="estacionamiento.domain.Lugar" %>
<%@ page import="estacionamiento.domain.Reserva" %>
<%@ page import="estacionamiento.domain.EstadoReserva" %>
<%@ page import="estacionamiento.domain.Suscripcion" %>
<%@ page import="estacionamiento.domain.TipoPlan" %>
<%@ page import="estacionamiento.domain.claves.ReservaId" %>
<%@ page import="estacionamiento.dto.CupoCocheraDTO" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>Panel Operativo de Cochera - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/qrious/4.0.2/qrious.min.js"></script>
    <style>
        .box-lugar {
            transition: transform 0.15s ease, box-shadow 0.15s ease;
            min-height: 115px;
        }
        .box-lugar:hover {
            transform: translateY(-3px);
            box-shadow: 0 .5rem 1rem rgba(0,0,0,.12)!important;
        }
        .box-libre {
            background-color: #e8f5e9;
            border: 2px solid #2e7d32 !important;
            color: #1b5e20;
        }
        .box-ocupado {
            background-color: #ffebee;
            border: 2px solid #c62828 !important;
            color: #b71c1c;
        }
        .box-parcial {
            background-color: #e3f2fd;
            border: 2px solid #1565c0 !important;
            color: #0d47a1;
        }
        .box-inactivo {
            background-color: #eceff1;
            border: 2px dashed #90a4ae !important;
            color: #546e7a;
            opacity: 0.75;
        }
        .box-mensualista {
            background-color: #f3e8ff;
            border: 2px solid #7e22ce !important;
            color: #581c87;
        }
    </style>
</head>
<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <%
        Boolean sinAsignacion = (Boolean) request.getAttribute("sinAsignacion");
        Cochera cocheraActual = (Cochera) request.getAttribute("cocheraActual");
        List<Cochera> misCocheras = (List<Cochera>) request.getAttribute("misCocheras");
        List<Lugar> lugaresCochera = (List<Lugar>) request.getAttribute("lugaresCochera");
        List<Reserva> reservasActivas = (List<Reserva>) request.getAttribute("reservasActivas");
        Map<Integer, Reserva> mapaOcupacion = (Map<Integer, Reserva>) request.getAttribute("mapaOcupacionFisica");
        Map<Integer, Suscripcion> mapaMensualistas = (Map<Integer, Suscripcion>) request.getAttribute("mapaMensualistasPorLugar");
        List<CupoCocheraDTO> cuposCochera = (List<CupoCocheraDTO>) request.getAttribute("cuposCochera");
        Long lugaresActivosCochera = (Long) request.getAttribute("lugaresActivosCochera");
        Long lugaresDisponiblesCupos = (Long) request.getAttribute("lugaresDisponiblesCupos");
        List<Usuario> listaClientesActivos = (List<Usuario>) request.getAttribute("listaClientesActivos");
        List<TipoPlan> listaPlanesMensualistas = (List<TipoPlan>) request.getAttribute("listaPlanesMensualistas");
        List<Lugar> lugaresDisponiblesMensualista = (List<Lugar>) request.getAttribute("lugaresDisponiblesMensualista");

        ReservaId reservaPendientePago = (ReservaId) session.getAttribute("reservaPendientePago");
        BigDecimal montoPendientePago = (BigDecimal) session.getAttribute("montoPendientePago");

        String error = (String) session.getAttribute("error");
        String exito = (String) session.getAttribute("exito");
        if (error != null) session.removeAttribute("error");
        if (exito != null) session.removeAttribute("exito");

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    %>

    <div class="container-fluid px-4 mt-4 mb-5">

        <% if (Boolean.TRUE.equals(sinAsignacion) || cocheraActual == null) { %>
            <!-- VISTA CUANDO EL ENCARGADO AÚN NO TIENE COCHERA ASIGNADA -->
            <div class="row justify-content-center mt-5">
                <div class="col-md-6">
                    <div class="card border-0 shadow-sm rounded-4 text-center p-5">
                        <i class="bi bi-building-exclamation text-warning" style="font-size: 4rem;"></i>
                        <h3 class="fw-bold text-dark mt-3">Sin Cochera Asignada</h3>
                        <p class="text-muted">
                            Tu usuario se encuentra activo como <strong>Encargado</strong>, pero todavía no tienes una cochera municipal vinculada para operar hoy.
                        </p>
                        <div class="alert alert-secondary small border-0">
                            Solicitá a un administrativo municipal que te vincule desde el módulo de <em>Administración de Usuarios y Personal</em>.
                        </div>
                    </div>
                </div>
            </div>
        <% } else { 
            // Calculamos métricas rápidas para los contadores superiores
            int totalLugares = (lugaresCochera != null) ? lugaresCochera.size() : 0;
            int ocupados = (mapaOcupacion != null) ? mapaOcupacion.size() : 0;
            int mensualistasCount = (mapaMensualistas != null) ? mapaMensualistas.size() : 0;
            int inactivos = 0;
            if (lugaresCochera != null) {
                for (Lugar l : lugaresCochera) {
                    if ("Inactivo".equalsIgnoreCase(l.getDescripcion())) inactivos++;
                }
            }
            int libres = Math.max(0, totalLugares - ocupados - mensualistasCount - inactivos);
        %>

            <!-- CABECERA OPERATIVA Y SELECTOR DE SEDE -->
            <div class="d-flex flex-wrap justify-content-between align-items-center bg-white p-3 rounded-4 shadow-sm mb-4 border-start border-5 border-primary">
                <div>
                    <span class="badge bg-primary mb-1"><i class="bi bi-shield-lock-fill me-1"></i>Puesto Operativo de Barrera</span>
                    <h3 class="fw-bold text-dark mb-0">
                        <%= HtmlEscapeUtil.escapeHtml(cocheraActual.getNombre()) %> 
                        <small class="text-muted fs-6 fw-normal ms-2"><i class="bi bi-geo-alt-fill text-danger"></i> <%= HtmlEscapeUtil.escapeHtml(cocheraActual.getDireccion()) %></small>
                    </h3>
                </div>

                <div class="d-flex align-items-center gap-3 mt-2 mt-md-0">
                    <!-- Contadores rápidos -->
                    <div class="d-flex gap-2 flex-wrap">
                        <span class="badge bg-success fs-6 py-2 px-3"><i class="bi bi-check-circle me-1"></i>Libres: <%= libres %></span>
                        <span class="badge bg-danger fs-6 py-2 px-3"><i class="bi bi-car-front-fill me-1"></i>Ocupados: <%= ocupados %></span>
                        <span class="badge fs-6 py-2 px-3 text-white" style="background-color:#7e22ce;"><i class="bi bi-star-fill me-1"></i>Mensualistas: <%= mensualistasCount %></span>
                    </div>

                    <a href="<%= request.getContextPath() %>/cupos-cochera-encargado?idCochera=<%= cocheraActual.getCodigo() %>"
                       class="btn btn-outline-primary btn-sm fw-bold">
                        <i class="bi bi-sliders me-1"></i>Configurar Cupos
                    </a>

                    <!-- Selector por si el encargado administra más de una cochera -->
                    <% if (misCocheras != null && misCocheras.size() > 1) { %>
                        <form action="<%= request.getContextPath() %>/panel-encargado" method="GET" class="d-flex align-items-center m-0">
                            <select name="idCochera" class="form-select form-select-sm fw-bold border-primary" onchange="this.form.submit()">
                                <% for (Cochera c : misCocheras) { %>
                                    <option value="<%= c.getCodigo() %>" <%= c.getCodigo().equals(cocheraActual.getCodigo()) ? "selected" : "" %>>
                                        Cambiar a: <%= HtmlEscapeUtil.escapeHtml(c.getNombre()) %>
                                    </option>
                                <% } %>
                            </select>
                        </form>
                    <% } %>
                </div>
            </div>

            <div class="row g-4">
                
                <!-- ================================================================= -->
                <!-- COLUMNA IZQUIERDA: CONTROL DE BARRERA + ALTA DE LUGARES           -->
                <!-- ================================================================= -->
                <div class="col-lg-4 col-md-5">

                    <!-- ALERTA ESPECIAL DE COBRO EN BARRERA (Solo aparece si alguien excedió el horario al salir) -->
                    <% if (reservaPendientePago != null) { %>
					    <div class="card border-0 shadow rounded-4 mb-4 bg-warning bg-opacity-25 border-start border-warning border-5">
					        <div class="card-body p-4">
					            <h5 class="fw-bold text-dark mb-2">
					                <i class="bi bi-exclamation-octagon-fill text-danger me-1"></i>Barrera Retenida por Exceso
					            </h5>
					            <p class="small text-dark mb-2">
					                El vehículo <strong><%= HtmlEscapeUtil.escapeHtml(reservaPendientePago.getPatenteVehiculo()) %></strong> superó el tiempo de tolerancia.
					            </p>
					            <div class="bg-white p-3 rounded-3 mb-3 text-center border">
					                <span class="text-muted small d-block">Recargo / Saldo a cobrar ahora:</span>
					                <span class="fs-3 fw-bold text-danger">$ <%= montoPendientePago != null ? montoPendientePago : "0.00" %></span>
					            </div>
					
					            <!-- Opción 1: Cobro presencial (Efectivo o Transferencia) -->
					            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" class="mb-2">
					                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
					                <input type="hidden" name="accion" value="cobrarEfectivo">
					                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
					                <input type="hidden" name="patente" value="<%= HtmlEscapeUtil.escapeHtml(reservaPendientePago.getPatenteVehiculo()) %>">
					                <input type="hidden" name="numeroUsuario" value="<%= reservaPendientePago.getNumeroUsuario() %>">
					                <input type="hidden" name="numeroTipoEstadia" value="<%= reservaPendientePago.getNumeroTipoEstadia() %>">
					                <input type="hidden" name="fechaDesde" value="<%= HtmlEscapeUtil.escapeHtml(reservaPendientePago.getFechaDesde()) %>">
					
					                <div class="mb-2">
					                    <select class="form-select form-select-sm fw-semibold" name="tipoPago">
					                        <option value="EFECTIVO">Efectivo en cabina</option>
					                        <option value="TRANSFERENCIA">Transferencia bancaria</option>
					                    </select>
					                </div>
					
					                <button type="submit" class="btn btn-success w-100 fw-bold py-2 shadow-sm">
					                    <i class="bi bi-cash-coin me-2"></i>Confirmar Cobro Manual y Abrir
					                </button>
					            </form>
					
					            <!-- Opción 2: Cobro digital con QR de Mercado Pago -->
					            <button type="button"
					                    id="btnCobrarMP"
					                    class="btn w-100 fw-bold py-2 shadow-sm text-white"
					                    style="background-color: #009ee3;"
					                    onclick="iniciarCobroMP()">
					                <i class="bi bi-qr-code me-2"></i>Cobrar con QR (Mercado Pago)
					            </button>
					
					            <!-- Formulario oculto que dispara la apertura automática apenas acredita el Webhook -->
					            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" id="formLiberarMP" class="d-none">
					                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
					                <input type="hidden" name="accion" value="liberarPorMP">
					                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
					                <input type="hidden" name="patente" id="mpPatente" value="<%= HtmlEscapeUtil.escapeHtml(reservaPendientePago.getPatenteVehiculo()) %>">
					                <input type="hidden" name="numeroUsuario" id="mpUsuario" value="<%= reservaPendientePago.getNumeroUsuario() %>">
					                <input type="hidden" name="numeroTipoEstadia" id="mpTipoEstadia" value="<%= reservaPendientePago.getNumeroTipoEstadia() %>">
					                <input type="hidden" name="fechaDesde" id="mpFechaDesde" value="<%= HtmlEscapeUtil.escapeHtml(reservaPendientePago.getFechaDesde()) %>">
					            </form>
					        </div>
					    </div>
					<% } %>

                    <!-- 1. TARJETA LECTOR DE PASE QR / TERMINAL DE BARRERA -->
                    <div class="card border-0 shadow-sm rounded-4 mb-4">
                        <div class="card-header bg-dark text-white py-3 rounded-top-4">
                            <h5 class="mb-0 fw-bold"><i class="bi bi-qr-code-scan me-2 text-info"></i>Control de Barrera (Lector QR)</h5>
                        </div>
                        <div class="card-body p-4">
                            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST">
                                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                
                                <div class="mb-3">
                                    <label class="form-label small fw-bold text-muted">Pase QR o Patente Mensualista</label>
                                    <input type="text" class="form-control font-monospace" name="codigoQR" id="inputCodigoQR"
                                           placeholder="QR Reserva, SUSC|... o Patente" required>
                                    <div class="form-text small">Escaneá un QR de reserva, QR mensualista (<code>SUSC|...</code>) o ingresá directamente la patente de un mensualista.</div>
                                </div>

                                <div class="mb-3">
                                    <label class="form-label small fw-bold text-muted">Operación en Barrera</label>
                                    <select class="form-select" name="accion" id="selectAccionBarrera" onchange="toggleOpcionesSalida()">
                                        <option value="registrarIngreso">🟢 Registrar INGRESO (Levantar Barrera)</option>
                                        <option value="procesarSalida">🔴 Registrar SALIDA de Vehículo</option>
                                    </select>
                                </div>

                                <div class="mb-3 d-none" id="divTipoSalida">
                                    <label class="form-label small fw-bold text-muted">Modalidad de Salida</label>
                                    <select class="form-select" name="esDefinitiva">
                                        <option value="true">Salida Definitiva (Libera el lugar)</option>
                                        <option value="false">Salida Parcial (Retiene el lugar - Estadías 12/24h)</option>
                                    </select>
                                </div>

                                <button type="submit" class="btn btn-primary w-100 fw-bold py-2">
                                    <i class="bi bi-boombox me-2"></i>Ejecutar en Barrera
                                </button>
                            </form>
                        </div>
                    </div>

                    <!-- 2. TARJETA ALTA / EDICIÓN DE LUGARES FÍSICOS -->
                    <div class="card border-0 shadow-sm rounded-4" id="cardFormLugar">
                        <div class="card-header bg-secondary text-white py-3 rounded-top-4" id="headerFormLugar">
                            <h5 class="mb-0 fw-bold" id="tituloFormLugar">
                                <i class="bi bi-plus-square-dotted me-2"></i>Agregar Lugar / Box a la Cochera
                            </h5>
                        </div>
                        <div class="card-body p-4">
                            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" id="formLugar">
                                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                <input type="hidden" name="accion" id="accionLugar" value="crearLugar">
                                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                <input type="hidden" name="codigoLugar" id="inputCodigoLugar" value="">

                                <div class="row g-2 mb-3">
                                    <div class="col-4">
                                        <label class="form-label small fw-bold text-muted">N° de Piso</label>
                                        <input type="number" class="form-control" name="numeroPiso" id="inputPisoLugar" min="0" max="20" value="0" required>
                                    </div>
                                    <div class="col-8">
                                        <label class="form-label small fw-bold text-muted">Descripción / Sector</label>
                                        <input type="text" class="form-control" name="descripcion" id="inputDescLugar" placeholder="Ej: Techado PB - Box A" required>
                                    </div>
                                </div>
                                <div class="form-text small mb-3 d-none text-dark" id="ayudaReactivar">
                                    <i class="bi bi-info-circle-fill text-warning me-1"></i>Si el box estaba <strong>Inactivo</strong>, al guardar una nueva descripción volverá a quedar <strong>Disponible</strong>.
                                </div>

                                <button type="submit" class="btn btn-outline-secondary w-100 fw-bold" id="btnSubmitLugar">
                                    <i class="bi bi-plus-circle me-1"></i>Dar de Alta Lugar
                                </button>
                                <button type="button" class="btn btn-light border w-100 fw-bold mt-2 d-none" id="btnCancelarLugar" onclick="cancelarEdicionLugar()">
                                    <i class="bi bi-x-circle me-1"></i>Cancelar Edición
                                </button>
                            </form>
                        </div>
                    </div>

                    <!-- 3. RESUMEN DE CUPOS POR TIPO DE ESTADÍA Y MENSUALISTAS -->
                    <div class="card border-0 shadow-sm rounded-4 mt-4">
                        <div class="card-header bg-primary text-white py-3 rounded-top-4 d-flex justify-content-between align-items-center">
                            <h6 class="mb-0 fw-bold">
                                <i class="bi bi-sliders me-2"></i>Cupos por Modalidad
                            </h6>
                            <span class="badge bg-light text-primary">
                                Activos: <%= lugaresActivosCochera != null ? lugaresActivosCochera : 0 %>
                            </span>
                        </div>
                        <div class="card-body p-3">
                            <ul class="list-group list-group-flush mb-3">
                                <li class="list-group-item d-flex justify-content-between align-items-center px-0">
                                    <span class="small fw-bold" style="color:#6b21a8;">
                                        <i class="bi bi-star-fill me-1"></i>Mensualistas (Box Fijo)
                                    </span>
                                    <span class="badge rounded-pill text-white" style="background-color:#7e22ce;">
                                        <%= mensualistasCount %> / <%= cocheraActual.getCupoMensualistas() %> cupo(s)
                                    </span>
                                </li>
                                <% if (cuposCochera != null && !cuposCochera.isEmpty()) {
                                    for (CupoCocheraDTO cupoItem : cuposCochera) { %>
                                        <li class="list-group-item d-flex justify-content-between align-items-center px-0">
                                            <span class="small fw-semibold"><%= HtmlEscapeUtil.escapeHtml(cupoItem.getDescripcionTipoEstadia()) %></span>
                                            <span class="badge <%= cupoItem.getCupo() > 0 ? "bg-success" : "bg-secondary" %> rounded-pill">
                                                <%= cupoItem.getCupo() %> cupo(s)
                                            </span>
                                        </li>
                                <%  }
                                   } %>
                            </ul>
                            <a href="<%= request.getContextPath() %>/cupos-cochera-encargado?idCochera=<%= cocheraActual.getCodigo() %>"
                               class="btn btn-outline-primary btn-sm w-100 fw-bold">
                                <i class="bi bi-pencil-square me-1"></i>Editar Cupos de esta Cochera
                            </a>
                        </div>
                    </div>

                    <!-- 4. ALTA PRESENCIAL DE MENSUALISTA (ASIGNACIÓN DE BOX FIJO) -->
                    <div class="card border-0 shadow-sm rounded-4 mt-4">
                        <div class="card-header text-white py-3 rounded-top-4 d-flex justify-content-between align-items-center" style="background-color:#7e22ce;">
                            <h6 class="mb-0 fw-bold">
                                <i class="bi bi-person-plus-fill me-2"></i>Alta Presencial de Mensualista
                            </h6>
                            <span class="badge bg-light text-dark">
                                <%= mensualistasCount %> / <%= cocheraActual.getCupoMensualistas() %>
                            </span>
                        </div>
                        <div class="card-body p-3">
                            <% boolean hayCupoMensual = cocheraActual.getCupoMensualistas() > mensualistasCount; %>
                            <% if (listaPlanesMensualistas == null || listaPlanesMensualistas.isEmpty()) { %>
                                <div class="alert alert-secondary small mb-0">
                                    No existen planes activos configurados con box mensual garantizado.
                                </div>
                            <% } else if (!hayCupoMensual) { %>
                                <div class="alert alert-warning small mb-2">
                                    <i class="bi bi-exclamation-triangle-fill me-1"></i>
                                    Esta cochera alcanzó su cupo de mensualistas (<strong><%= mensualistasCount %> / <%= cocheraActual.getCupoMensualistas() %></strong>).
                                    Ampliá el cupo desde <strong>Configurar Cupos</strong> para asignar nuevos boxes fijos.
                                </div>
                                <a href="<%= request.getContextPath() %>/cupos-cochera-encargado?idCochera=<%= cocheraActual.getCodigo() %>"
                                   class="btn btn-outline-primary btn-sm w-100 fw-bold">
                                    <i class="bi bi-sliders me-1"></i>Ampliar Cupo de Mensualistas
                                </a>
                            <% } else if (lugaresDisponiblesMensualista == null || lugaresDisponiblesMensualista.isEmpty()) { %>
                                <div class="alert alert-warning small mb-0">
                                    <i class="bi bi-exclamation-circle me-1"></i>
                                    No hay boxes físicos libres en este momento para asignar a un nuevo mensualista.
                                </div>
                            <% } else { %>
                                <form action="<%= request.getContextPath() %>/panel-encargado" method="POST">
                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                    <input type="hidden" name="accion" value="asignarMensualista">
                                    <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">

                                    <div class="mb-2">
                                        <label class="form-label small fw-bold text-muted mb-1">Cliente</label>
                                        <select class="form-select form-select-sm" name="numeroUsuario" required>
                                            <option value="" disabled selected>Seleccioná un cliente...</option>
                                            <% if (listaClientesActivos != null) {
                                                for (Usuario cli : listaClientesActivos) { %>
                                                    <option value="<%= cli.getNumero() %>">
                                                        <%= HtmlEscapeUtil.escapeHtml(cli.getApellido()) %>, <%= HtmlEscapeUtil.escapeHtml(cli.getNombre()) %> (<%= HtmlEscapeUtil.escapeHtml(cli.getNombreUsuario()) %>)
                                                    </option>
                                            <%  }
                                               } %>
                                        </select>
                                    </div>

                                    <div class="mb-2">
                                        <label class="form-label small fw-bold text-muted mb-1">Plan Mensualista</label>
                                        <select class="form-select form-select-sm" name="codigoPlan" required>
                                            <option value="" disabled selected>Seleccioná el plan...</option>
                                            <% for (TipoPlan pm : listaPlanesMensualistas) { %>
                                                <option value="<%= pm.getCodigo() %>"><%= HtmlEscapeUtil.escapeHtml(pm.getNombre()) %></option>
                                            <% } %>
                                        </select>
                                    </div>

                                    <div class="mb-3">
                                        <label class="form-label small fw-bold text-muted mb-1">Box Fijo Probado y Disponible</label>
                                        <select class="form-select form-select-sm" name="codigoLugar" required>
                                            <option value="" disabled selected>Seleccioná un box libre...</option>
                                            <% for (Lugar boxLibre : lugaresDisponiblesMensualista) { %>
                                                <option value="<%= boxLibre.getCodigo() %>">
                                                    Box #<%= boxLibre.getCodigo() %> - Piso <%= boxLibre.getNumeroPiso() %> (<%= HtmlEscapeUtil.escapeHtml(boxLibre.getDescripcion()) %>)
                                                </option>
                                            <% } %>
                                        </select>
                                    </div>

                                    <button type="submit"
                                            class="btn btn-sm w-100 fw-bold text-white"
                                            style="background-color:#7e22ce;"
                                            onclick="return confirm('¿Confirmás el alta presencial del mensualista y la asignación permanente del box seleccionado?');">
                                        <i class="bi bi-check2-circle me-1"></i>Confirmar Alta y Asignar Box
                                    </button>
                                </form>
                            <% } %>
                        </div>
                    </div>

                </div><!-- Fin Columna Izquierda -->

                <!-- ================================================================= -->
                <!-- COLUMNA DERECHA: MAPA VISUAL DE LUGARES + TABLA OPERATIVA         -->
                <!-- ================================================================= -->
                <div class="col-lg-8 col-md-7">

                    <!-- 1. MAPA VISUAL DE OCUPACIÓN EN TIEMPO REAL -->
                    <div class="card border-0 shadow-sm rounded-4 mb-4">
                        <div class="card-header bg-white py-3 border-bottom d-flex justify-content-between align-items-center">
                            <h5 class="mb-0 fw-bold text-dark">
                                <i class="bi bi-grid-3x3-gap-fill me-2 text-primary"></i>Mapa de Ocupación Físico
                            </h5>
                            <div class="small">
                                <span class="badge bg-success me-1">🟢 Libre</span>
                                <span class="badge bg-danger me-1">🔴 En Cochera</span>
                                <span class="badge bg-primary me-1">🔵 Salida Parcial</span>
                                <span class="badge me-1 text-white" style="background-color:#7e22ce;">🟣 Mensualista</span>
                                <span class="badge bg-secondary">⚫ Inactivo</span>
                            </div>
                        </div>
                        <div class="card-body p-4">
                            <% if (lugaresCochera != null && !lugaresCochera.isEmpty()) { 
                                Integer pisoActual = null;
                            %>
                                <div class="row g-3">
                                <% for (Lugar l : lugaresCochera) { 
                                    if (pisoActual == null || !pisoActual.equals(l.getNumeroPiso())) {
                                        pisoActual = l.getNumeroPiso();
                                %>
                                    <div class="col-12 mt-3 mb-1">
                                        <h6 class="fw-bold text-secondary border-bottom pb-1 mb-0">
                                            <i class="bi bi-layers-fill me-1"></i>Piso <%= pisoActual == 0 ? "0 (Planta Baja)" : pisoActual %>
                                        </h6>
                                    </div>
                                <%  }

                                    Reserva rOcupante = (mapaOcupacion != null) ? mapaOcupacion.get(l.getCodigo()) : null;
                                    Suscripcion sMensualista = (mapaMensualistas != null) ? mapaMensualistas.get(l.getCodigo()) : null;
                                    boolean esInactivo = "Inactivo".equalsIgnoreCase(l.getDescripcion());
                                    
                                    String claseBox = "box-libre";
                                    String iconoEstado = "bi-check-circle-fill text-success";
                                    String textoEstado = "DISPONIBLE";

                                    if (esInactivo) {
                                        claseBox = "box-inactivo";
                                        iconoEstado = "bi-slash-circle text-secondary";
                                        textoEstado = "INACTIVO";
                                    } else if (sMensualista != null) {
                                        claseBox = "box-mensualista";
                                        iconoEstado = "bi-star-fill";
                                        textoEstado = "MENSUALISTA";
                                    } else if (rOcupante != null) {
                                        if (rOcupante.getEstado() == EstadoReserva.SALIDA_PARCIAL) {
                                            claseBox = "box-parcial";
                                            iconoEstado = "bi-arrow-left-right text-primary";
                                            textoEstado = "SALIDA PARCIAL";
                                        } else {
                                            claseBox = "box-ocupado";
                                            iconoEstado = "bi-car-front-fill text-danger";
                                            textoEstado = "OCUPADO";
                                        }
                                    }
                                %>
                                    <div class="col-6 col-sm-4 col-md-3">
                                        <div class="card box-lugar rounded-3 p-2 h-100 d-flex flex-column justify-content-between <%= claseBox %>">
                                            <div class="d-flex justify-content-between align-items-center">
                                                <span class="fw-bold">Box #<%= l.getCodigo() %></span>
                                                <i class="bi <%= iconoEstado %> fs-5"></i>
                                            </div>

                                            <div class="my-1 text-center">
                                                <% if (sMensualista != null) { %>
                                                    <div class="badge text-white mb-1" style="background-color:#7e22ce;">MENSUALISTA</div>
                                                    <div class="small fw-bold" style="font-size: 0.78rem;">
                                                        <%= HtmlEscapeUtil.escapeHtml(sMensualista.getUsuario().getApellido()) %>, <%= HtmlEscapeUtil.escapeHtml(sMensualista.getUsuario().getNombre()) %>
                                                    </div>
                                                    <div class="text-muted" style="font-size: 0.7rem;"><%= HtmlEscapeUtil.escapeHtml(sMensualista.getTipoPlan().getNombre()) %></div>
                                                <% } else if (rOcupante != null) { %>
                                                    <div class="badge bg-dark text-white fs-6 font-monospace"><%= HtmlEscapeUtil.escapeHtml(rOcupante.getVehiculo().getPatente()) %></div>
                                                    <div class="small mt-1" style="font-size: 0.72rem;">Hasta: <%= rOcupante.getFechaHastaTentativa().format(dtf) %></div>
                                                <% } else { %>
                                                    <div class="small fw-semibold"><%= textoEstado %></div>
                                                    <div class="text-muted" style="font-size: 0.72rem;"><%= HtmlEscapeUtil.escapeHtml(l.getDescripcion()) %></div>
                                                <% } %>
                                            </div>

                                            <div class="d-flex justify-content-between align-items-center mt-1 pt-1 border-top border-secondary border-opacity-25">
                                                <small style="font-size: 0.7rem;">Piso <%= l.getNumeroPiso() %></small>
                                                
                                                <% if (rOcupante == null && sMensualista == null) { %>
                                                    <div class="d-flex align-items-center gap-2">
                                                        <button type="button" class="btn btn-link text-primary p-0 m-0 small fw-semibold btn-editar-lugar" 
                                                                style="font-size: 0.72rem; text-decoration: none;"
                                                                data-codigo="<%= l.getCodigo() %>"
                                                                data-piso="<%= l.getNumeroPiso() %>"
                                                                data-descripcion="<%= HtmlEscapeUtil.escapeHtml(l.getDescripcion()) %>"
                                                                title="Editar o Reactivar este Box">
                                                            <i class="bi <%= esInactivo ? "bi-arrow-counterclockwise text-success" : "bi-pencil-square" %>"></i> 
                                                            <%= esInactivo ? "Reactivar" : "Editar" %>
                                                        </button>

                                                        <% if (!esInactivo) { %>
                                                            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" class="m-0 d-inline">
                                                                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                                <input type="hidden" name="accion" value="bajaLugar">
                                                                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                                                <input type="hidden" name="codigoLugar" value="<%= l.getCodigo() %>">
                                                                <button type="submit" class="btn btn-link text-danger p-0 m-0 small" 
                                                                        style="font-size: 0.72rem; text-decoration: none;"
                                                                        onclick="return confirm('¿Inhabilitar el Box #<%= l.getCodigo() %>?');" title="Inhabilitar lugar">
                                                                    <i class="bi bi-tools"></i> Baja
                                                                </button>
                                                            </form>
                                                        <% } %>
                                                    </div>
                                                <% } %>
                                            </div>
                                        </div>
                                    </div>
                                <% } %>
                                </div>
                            <% } else { %>
                                <div class="text-center py-4 text-muted">
                                    <i class="bi bi-inbox fs-1 d-block mb-2"></i>
                                    Esta cochera aún no tiene lugares dados de alta. Utilizá el formulario de la izquierda para crear el primer box.
                                </div>
                            <% } %>
                        </div>
                    </div>

                    <!-- 2. TABLA DE RESERVAS ACTIVAS Y ACCIONES DE BARRERA EN 1 CLIC -->
                    <div class="card border-0 shadow-sm rounded-4">
                        <div class="card-header bg-white py-3 border-bottom">
                            <h5 class="mb-0 fw-bold text-dark">
                                <i class="bi bi-list-check me-2 text-info"></i>Reservas del Día y Vehículos en Cochera (Acción Rápida)
                            </h5>
                        </div>
                        <div class="card-body p-0 table-responsive">
                            <table class="table table-hover align-middle mb-0">
                                <thead class="table-light small text-muted">
                                    <tr>
                                        <th class="ps-3">Patente / Cliente</th>
                                        <th>Box</th>
                                        <th>Horario Reserva</th>
                                        <th>Estado</th>
                                        <th class="text-center">Operar Barrera (1 Clic)</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% if (reservasActivas != null && !reservasActivas.isEmpty()) {
                                        for (Reserva r : reservasActivas) {
                                            String badgeEst = "bg-warning text-dark";
                                            if (r.getEstado() == EstadoReserva.EN_CURSO) badgeEst = "bg-danger text-white";
                                            else if (r.getEstado() == EstadoReserva.SALIDA_PARCIAL) badgeEst = "bg-primary text-white";

                                            String cadenaQR = r.getId().getPatenteVehiculo() + "|" + 
                                                              r.getId().getNumeroUsuario() + "|" + 
                                                              r.getId().getNumeroTipoEstadia() + "|" + 
                                                              r.getId().getFechaDesde();
                                    %>
                                        <tr>
                                            <td class="ps-3">
                                                <span class="fw-bold font-monospace fs-6"><%= HtmlEscapeUtil.escapeHtml(r.getVehiculo().getPatente()) %></span>
                                                <div class="small text-muted"><%= HtmlEscapeUtil.escapeHtml(r.getUsuario().getApellido()) %>, <%= HtmlEscapeUtil.escapeHtml(r.getUsuario().getNombre()) %></div>
                                            </td>
                                            <td>
                                                <span class="badge bg-light text-dark border">Box #<%= r.getLugar() != null ? r.getLugar().getCodigo() : "-" %></span>
                                            </td>
                                            <td class="small">
                                                <div><strong>De:</strong> <%= r.getId().getFechaDesde().format(dtf) %></div>
                                                <div><strong>A:</strong> <%= r.getFechaHastaTentativa().format(dtf) %> (<%= HtmlEscapeUtil.escapeHtml(r.getTipoEstadia().getDescripcion()) %>)</div>
                                            </td>
                                            <td>
                                                <span class="badge <%= badgeEst %> rounded-pill"><%= r.getEstado().name() %></span>
                                            </td>
                                            <td class="text-center">
                                                <div class="d-flex justify-content-center gap-1 flex-wrap">
                                                    <% if (r.getEstado() == EstadoReserva.PENDIENTE || r.getEstado() == EstadoReserva.SALIDA_PARCIAL) { %>
                                                        <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" class="m-0">
                                                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                            <input type="hidden" name="accion" value="registrarIngreso">
                                                            <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                                            <input type="hidden" name="codigoQR" value="<%= HtmlEscapeUtil.escapeHtml(cadenaQR) %>">
                                                            <button type="submit" class="btn btn-success btn-sm fw-bold">
                                                                <i class="bi bi-box-arrow-in-right me-1"></i>Dar Ingreso
                                                            </button>
                                                        </form>
                                                    <% } %>

                                                    <% if (r.getEstado() == EstadoReserva.EN_CURSO) { %>
                                                        <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" class="m-0">
                                                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                            <input type="hidden" name="accion" value="procesarSalida">
                                                            <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                                            <input type="hidden" name="codigoQR" value="<%= HtmlEscapeUtil.escapeHtml(cadenaQR) %>">
                                                            <input type="hidden" name="esDefinitiva" value="true">
                                                            <button type="submit" class="btn btn-danger btn-sm fw-bold" title="Registrar salida definitiva">
                                                                <i class="bi bi-box-arrow-right me-1"></i>Salida Final
                                                            </button>
                                                        </form>

                                                        <% if (!r.getTipoEstadia().getDescripcion().equalsIgnoreCase("Por Hora")) { %>
                                                            <form action="<%= request.getContextPath() %>/panel-encargado" method="POST" class="m-0">
                                                                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                                <input type="hidden" name="accion" value="procesarSalida">
                                                                <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">
                                                                <input type="hidden" name="codigoQR" value="<%= HtmlEscapeUtil.escapeHtml(cadenaQR) %>">
                                                                <input type="hidden" name="esDefinitiva" value="false">
                                                                <button type="submit" class="btn btn-outline-primary btn-sm" title="Salida temporal (retiene el box)">
                                                                    <i class="bi bi-arrow-left-right"></i> Parcial
                                                                </button>
                                                            </form>
                                                        <% } %>
                                                    <% } %>
                                                </div>
                                            </td>
                                        </tr>
                                    <%  }
                                       } else { %>
                                        <tr>
                                            <td colspan="5" class="text-center py-4 text-muted">
                                                No hay reservas activas ni vehículos pendientes de ingreso en esta cochera.
                                            </td>
                                        </tr>
                                    <% } %>
                                </tbody>
                            </table>
                        </div>
                    </div>

                </div><!-- Fin Columna Derecha -->
            </div><!-- Fin Row Principal -->
        <% } %>
    </div>

    <div id="flashPanelEncargado"
         data-csrf="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>"
         data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
         data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"
         class="d-none"></div>

    <script>
	    let intervaloPollingMP = null;
	
	    function detenerPollingMP() {
	        if (intervaloPollingMP) {
	            clearInterval(intervaloPollingMP);
	            intervaloPollingMP = null;
	        }
	    }
	
	    async function iniciarCobroMP() {
	        const btn = document.getElementById('btnCobrarMP');
	        btn.disabled = true;
	        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Generando QR...';
	
	        try {
	            const params = new URLSearchParams();
	            params.append('accion', 'generarQrMP');
	            params.append('codigoCochera', '<%= cocheraActual != null ? cocheraActual.getCodigo() : "" %>');
	            params.append('patente', document.getElementById('mpPatente').value);
	            params.append('numeroUsuario', document.getElementById('mpUsuario').value);
	            params.append('numeroTipoEstadia', document.getElementById('mpTipoEstadia').value);
	            params.append('fechaDesde', document.getElementById('mpFechaDesde').value);
	
	            const resp = await fetch('<%= request.getContextPath() %>/panel-encargado', {
	                method: 'POST',
	                headers: {
	                    'Content-Type': 'application/x-www-form-urlencoded',
	                    'X-CSRF-Token': document.getElementById('flashPanelEncargado').dataset.csrf
	                },
	                body: params.toString()
	            });
	
	            const data = await resp.json();
	            if (!resp.ok || !data.ok) {
	                throw new Error(data.error || 'No se pudo generar el QR de pago.');
	            }
	
	            // 1. Dibujamos el QR con la URL de Checkout Pro
	            new QRious({
	                element: document.getElementById('canvasQrMP'),
	                value: data.urlCheckout,
	                size: 230,
	                level: 'M'
	            });
	            document.getElementById('linkCheckoutMP').href = data.urlCheckout;
	
	            // 2. Reseteamos el cartel de estado y abrimos el modal
	            const estadoDiv = document.getElementById('estadoCobroMP');
	            estadoDiv.className = 'alert alert-info py-2 px-3 small fw-semibold rounded-3 mb-3';
	            estadoDiv.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status"></span>Esperando acreditación de Mercado Pago...';
	
	            const modalEl = document.getElementById('modalCobroMP');
	            const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
	            modal.show();
	
	            // Si el encargado cierra el modal (ej. el cliente decidió pagar en efectivo), cortamos el polling
	            modalEl.addEventListener('hidden.bs.modal', detenerPollingMP, { once: true });
	
	            // 3. Iniciamos el polling cada 3 segundos contra el backend
	            detenerPollingMP();
	            intervaloPollingMP = setInterval(async () => {
	                try {
	                    const check = await fetch('<%= request.getContextPath() %>/panel-encargado?accion=verificarPagoMP&idPago=' + data.idPago);
	                    const statusData = await check.json();
	
	                    if (statusData.estado === 'APROBADO') {
	                        detenerPollingMP();
	                        estadoDiv.className = 'alert alert-success py-2 px-3 small fw-bold rounded-3 mb-3';
	                        estadoDiv.innerHTML = '<i class="bi bi-check-circle-fill me-2"></i>¡Pago acreditado! Abriendo barrera...';
	
	                        setTimeout(() => {
	                            document.getElementById('formLiberarMP').submit();
	                        }, 900);
	                    }
	                } catch (err) {
	                    console.error('Error consultando estado del pago:', err);
	                }
	            }, 3000);
	
	        } catch (err) {
	            Swal.fire({ icon: 'error', title: 'Error con Mercado Pago', text: err.message });
	        } finally {
	            btn.disabled = false;
	            btn.innerHTML = '<i class="bi bi-qr-code me-2"></i>Cobrar con QR (Mercado Pago)';
	        }
	    }
    
        function toggleOpcionesSalida() {
            const acc = document.getElementById('selectAccionBarrera').value;
            const divSalida = document.getElementById('divTipoSalida');
            if (acc === 'procesarSalida') {
                divSalida.classList.remove('d-none');
            } else {
                divSalida.classList.add('d-none');
            }
        }
        
        function cargarEdicionLugar(codigo, piso, descripcionActual) {
            document.getElementById('accionLugar').value = 'editarLugar';
            document.getElementById('inputCodigoLugar').value = codigo;
            document.getElementById('inputPisoLugar').value = piso;
            
            // Si estaba "Inactivo", le limpiamos el input para obligarlo a escribir la descripción real y reactivarlo
            const inputDesc = document.getElementById('inputDescLugar');
            if (descripcionActual.toLowerCase() === 'inactivo') {
                inputDesc.value = '';
                inputDesc.placeholder = 'Escriba nueva descripción para reactivar...';
            } else {
                inputDesc.value = descripcionActual;
            }

            // Cambiamos el aspecto de la tarjeta a modo Edición (Amarillo)
            const header = document.getElementById('headerFormLugar');
            header.className = 'card-header bg-warning text-dark py-3 rounded-top-4';
            document.getElementById('tituloFormLugar').innerHTML = '<i class="bi bi-pencil-square me-2"></i>Editar / Reactivar Box #' + codigo;
            
            const btnSubmit = document.getElementById('btnSubmitLugar');
            btnSubmit.className = 'btn btn-warning text-dark w-100 fw-bold';
            btnSubmit.innerHTML = '<i class="bi bi-check2-circle me-1"></i>Guardar Cambios del Box #' + codigo;

            document.getElementById('ayudaReactivar').classList.remove('d-none');
            document.getElementById('btnCancelarLugar').classList.remove('d-none');

            // Hacemos foco suave en el campo descripción
            inputDesc.focus();
        }

        function cancelarEdicionLugar() {
            document.getElementById('accionLugar').value = 'crearLugar';
            document.getElementById('inputCodigoLugar').value = '';
            document.getElementById('inputPisoLugar').value = '0';
            
            const inputDesc = document.getElementById('inputDescLugar');
            inputDesc.value = '';
            inputDesc.placeholder = 'Ej: Techado PB - Box A';

            const header = document.getElementById('headerFormLugar');
            header.className = 'card-header bg-secondary text-white py-3 rounded-top-4';
            document.getElementById('tituloFormLugar').innerHTML = '<i class="bi bi-plus-square-dotted me-2"></i>Agregar Lugar / Box a la Cochera';

            const btnSubmit = document.getElementById('btnSubmitLugar');
            btnSubmit.className = 'btn btn-outline-secondary w-100 fw-bold';
            btnSubmit.innerHTML = '<i class="bi bi-plus-circle me-1"></i>Dar de Alta Lugar';

            document.getElementById('ayudaReactivar').classList.add('d-none');
            document.getElementById('btnCancelarLugar').classList.add('d-none');
        }

        document.querySelectorAll('.btn-editar-lugar').forEach(btn => {
            btn.addEventListener('click', () => {
                cargarEdicionLugar(btn.dataset.codigo, btn.dataset.piso, btn.dataset.descripcion || '');
            });
        });

        const flashPanel = document.getElementById('flashPanelEncargado');
        if (flashPanel && flashPanel.dataset.error) {
            Swal.fire({ icon: 'error', title: 'Atención en Barrera', text: flashPanel.dataset.error, confirmButtonColor: '#d33' });
        }
        if (flashPanel && flashPanel.dataset.exito) {
            Swal.fire({ icon: 'success', title: 'Operación Exitosa', text: flashPanel.dataset.exito, confirmButtonColor: '#198754' });
        }
    </script>
    
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
    
    <!-- Modal QR de Cobro con Mercado Pago en Barrera -->
	<div class="modal fade" id="modalCobroMP" data-bs-backdrop="static" tabindex="-1" aria-hidden="true">
	    <div class="modal-dialog modal-dialog-centered">
	        <div class="modal-content rounded-4 shadow border-0">
	            <div class="modal-header border-0 pb-0">
	                <h5 class="modal-title fw-bold text-dark">
	                    <i class="bi bi-qr-code-scan me-2" style="color: #009ee3;"></i>Cobro con Mercado Pago
	                </h5>
	                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Cerrar"></button>
	            </div>
	            <div class="modal-body text-center px-4 pb-4">
	                <p class="text-muted small mb-3">
	                    Mostrá este código al conductor para abonar el excedente. La barrera se abrirá automáticamente al acreditarse.
	                </p>
	
	                <div class="p-3 bg-light rounded-4 d-inline-block border mb-3">
	                    <canvas id="canvasQrMP"></canvas>
	                </div>
	
	                <!-- Estado en tiempo real -->
	                <div id="estadoCobroMP" class="alert alert-info py-2 px-3 small fw-semibold rounded-3 mb-3">
	                    <span class="spinner-border spinner-border-sm me-2" role="status"></span>
	                    Esperando acreditación de Mercado Pago...
	                </div>
	
	                <!-- Útil para probar/demostrar en modo Sandbox desde una ventana de incógnito -->
	                <div class="small">
	                    <a id="linkCheckoutMP" href="#" target="_blank" rel="noopener" class="text-decoration-none text-muted">
	                        <i class="bi bi-box-arrow-up-right me-1"></i>Abrir enlace de pago (prueba Sandbox)
	                    </a>
	                </div>
	            </div>
	        </div>
	    </div>
	</div>
</body>
</html>