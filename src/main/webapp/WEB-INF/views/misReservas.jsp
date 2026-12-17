<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="estacionamiento.domain.Usuario" %>
<%@ page import="estacionamiento.domain.Vehiculo" %>
<%@ page import="estacionamiento.domain.TipoEstadia" %>
<%@ page import="estacionamiento.domain.Reserva" %>
<%@ page import="estacionamiento.domain.EstadoReserva" %>
<%@ page import="estacionamiento.domain.Cochera" %>
<%@ page import="estacionamiento.dto.PoliticaReservaPlanDTO" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>Mis Reservas - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
    <script src="https://sdk.mercadopago.com/js/v2"></script>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/qrious/4.0.2/qrious.min.js"></script>
    <script>
	  const mp = new MercadoPago("APP_USR-ccf26b17-befc-49e1-8564-9c3e6d9711ea");
	</script>
    <style>
        .estado-badge { width: 110px; text-align: center; }
    </style>
</head>
<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container px-4 mb-5">
        
        <div class="d-flex justify-content-between align-items-center mb-4 mt-3">
            <h2 class="text-secondary fw-bold"><i class="bi bi-car-front-fill me-2 text-info"></i>Gestión de Reservas</h2>
        </div>

        <% 
            String error = (String) session.getAttribute("error");
            String exito = (String) session.getAttribute("exito");
            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            PoliticaReservaPlanDTO politica = (PoliticaReservaPlanDTO) request.getAttribute("politicaReserva");
            if (politica == null) {
                politica = new PoliticaReservaPlanDTO(false, "Sin suscripción", 0, 2, false);
            }
        %>

        <!-- Banner transparente de condiciones y beneficios según nivel de suscripción -->
        <% if (!politica.isTieneSuscripcionActiva()) { %>
            <div class="alert alert-light border border-info border-start border-4 shadow-sm rounded-4 mb-4 d-flex flex-wrap justify-content-between align-items-center gap-3">
                <div>
                    <h6 class="fw-bold text-dark mb-1">
                        <i class="bi bi-stars text-info me-1"></i>Estás reservando como Cliente Eventual (Sin suscripción)
                    </h6>
                    <p class="small text-muted mb-0">
                        Condiciones actuales: <strong>0% de descuento</strong>, reservas hasta con <strong>48 hs (2 días)</strong> de anticipación y <strong>seña no reembolsable</strong>.
                        Con el <strong>Plan Básico</strong> obtenés <strong>10% de descuento</strong>, hasta <strong>7 días</strong> de anticipación y <strong>seña reembolsable</strong> cancelando con +24 hs (o hasta <strong>30 días</strong> y 20%–100% off con Medium/Premium).
                    </p>
                </div>
                <a href="<%= request.getContextPath() %>/mis-suscripciones-user" class="btn btn-info btn-sm text-white fw-bold px-3">
                    <i class="bi bi-card-checklist me-1"></i>Ver Planes
                </a>
            </div>
        <% } else { %>
            <div class="alert alert-success bg-success bg-opacity-10 border border-success border-start border-4 shadow-sm rounded-4 mb-4 d-flex flex-wrap justify-content-between align-items-center gap-2">
                <div class="small text-dark">
                    <span class="badge bg-success me-2"><i class="bi bi-star-fill me-1"></i>Plan <%= HtmlEscapeUtil.escapeHtml(politica.getNombrePlan()) %></span>
                    <strong><%= politica.getPorcentajeDescuento() %>% de descuento</strong> en tus reservas
                    &nbsp;·&nbsp; Anticipación máxima: <strong><%= politica.getDiasAnticipacionMax() %> días</strong>
                    <% if (politica.isReembolsoCancelacion24h()) { %>
                        &nbsp;·&nbsp; <strong>Seña reembolsable</strong> cancelando con al menos 24 hs
                    <% } %>
                </div>
                <a href="<%= request.getContextPath() %>/mis-suscripciones-user" class="btn btn-outline-success btn-sm fw-semibold">
                    Gestionar Plan
                </a>
            </div>
        <% } %>

        <div class="row g-4">
            
            <!-- COLUMNA IZQUIERDA: Formulario de Cotización y Reserva -->
            <div class="col-lg-4">
                <div class="card border-0 shadow-sm rounded-4" style="top: 20px;">
                    <div class="card-header bg-info text-white py-3 rounded-top-4">
                        <h5 class="mb-0 fw-bold"><i class="bi bi-calendar-plus me-2"></i>Nueva Reserva</h5>
                    </div>
                    <div class="card-body p-4">
                        <form action="<%= request.getContextPath() %>/mis-reservas-user" method="POST" id="formReserva">
                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                            
                            <!-- Selección de Cochera -->
							<div class="mb-3">
							    <label class="form-label text-muted small fw-bold">Cochera Municipal</label>
							    <select class="form-select" name="idCochera" required>
							        <option value="" disabled selected>¿A dónde deseas ir?</option>
							        <% 
							            List<Cochera> cocheras = (List<Cochera>) request.getAttribute("cocheras");
							            if (cocheras != null) {
							                for(Cochera c : cocheras) {
							                    if (c.getFechaBaja() == null) {
							        %>
							            <option value="<%= c.getCodigo() %>"><%= HtmlEscapeUtil.escapeHtml(c.getNombre()) %> - <%= HtmlEscapeUtil.escapeHtml(c.getDireccion()) %></option>
							        <% 
							                    }
							                }
							            } 
							        %>
							    </select>
							</div>

                            <!-- Selección de Vehículo -->
							<div class="mb-3">
							    <label class="form-label text-muted small fw-bold">Vehículo</label>
							    <% 
							        List<Vehiculo> misVehiculos = (List<Vehiculo>) request.getAttribute("misVehiculos");
							        if (misVehiculos != null && !misVehiculos.isEmpty()) {
							    %>
							        <select class="form-select" name="patente" required>
							            <option value="" disabled selected>Selecciona tu vehículo...</option>
							            <% for(Vehiculo v : misVehiculos) { %>
							                <!-- Asegurate de que getDescripcion() exista, sino usá getMarca() + getModelo() -->
							                <option value="<%= HtmlEscapeUtil.escapeHtml(v.getPatente()) %>"><%= HtmlEscapeUtil.escapeHtml(v.getPatente()) %> - <%= HtmlEscapeUtil.escapeHtml(v.getDescripcion()) %></option>
							            <% } %>
							        </select>
							    <% } else { %>
							        <!-- Mensaje cuando el usuario no tiene autos cargados -->
							        <div class="alert alert-warning py-2 mb-0 border-0">
							            <i class="bi bi-exclamation-circle me-1"></i> No tienes vehículos cargados. 
							            <a href="${pageContext.request.contextPath}/mis-vehiculos-user" class="alert-link">Ve a Mis Vehículos y carga uno</a> para poder reservar.
							        </div>
							        <!-- Deshabilitamos el botón de reservar para evitar errores 500 -->
							        <script>
							            document.addEventListener("DOMContentLoaded", function() {
							                let btnReservar = document.querySelector("button[type='submit']");
							                if(btnReservar) {
							                    btnReservar.disabled = true;
							                    btnReservar.innerText = "Falta cargar un vehículo";
							                }
							            });
							        </script>
							    <% } %>
							</div>

                            <!-- Selección de Estadía -->
                            <div class="mb-3">
                                <label class="form-label text-muted small fw-bold">Tipo de Estadía</label>
                                <select class="form-select" name="idTipoEstadia" id="selectTipoEstadia" required>
                                    <option value="" disabled selected>¿Cuánto tiempo te quedas?</option>
                                    <% 
                                        List<TipoEstadia> tipos = (List<TipoEstadia>) request.getAttribute("tiposEstadia");
                                        if (tipos != null) {
                                            for(TipoEstadia t : tipos) {
                                    %>
                                        <option value="<%= t.getNumero() %>"><%= HtmlEscapeUtil.escapeHtml(t.getDescripcion()) %></option>
                                    <% 
                                            }
                                        } 
                                    %>
                                </select>
                            </div>

                            <!-- Fechas y Slots de 1 Hora -->
							<div class="mb-3">
							    <label class="form-label text-muted small fw-bold">Ingreso (Slots de 1 hora)</label>
							    <div class="row g-2">
							        <div class="col-7">
							            <input type="date" class="form-control" id="diaDesde" required>
							        </div>
							        <div class="col-5">
							            <select class="form-select" id="horaDesde" required>
							                <% for(int h = 0; h < 24; h++) { 
							                    String horaStr = String.format("%02d:00", h);
							                %>
							                    <option value="<%= horaStr %>"><%= horaStr %> hs</option>
							                <% } %>
							            </select>
							        </div>
							    </div>
							    <!-- Este input oculto le manda al Servlet el formato exacto que ya espera -->
							    <input type="hidden" id="fechaDesde" name="fechaDesde">
							</div>
							
							<div class="mb-3">
							    <label class="form-label text-muted small fw-bold">Salida (Tentativa)</label>
							    <div class="row g-2">
							        <div class="col-7">
							            <input type="date" class="form-control" id="diaHasta" required>
							        </div>
							        <div class="col-5">
							            <select class="form-select" id="horaHasta" required>
							                <% for(int h = 0; h < 24; h++) { 
							                    String horaStr = String.format("%02d:00", h);
							                %>
							                    <option value="<%= horaStr %>"><%= horaStr %> hs</option>
							                <% } %>
							            </select>
							        </div>
							    </div>
							    <input type="hidden" id="fechaHasta" name="fechaHasta">
							</div>
							
							<!-- Indicador de cupo en tiempo real -->
							<div id="badgeDisponibilidad" class="alert d-none py-2 px-3 small fw-bold mb-3 border-0"></div>

                            <button type="submit" class="btn btn-info w-100 py-2 fw-bold text-white fs-5">
                                <i class="bi bi-check-circle-fill me-2"></i>Reservar Lugar
                            </button>
                            
                            <div class="text-center mt-3 small text-muted">
                                <% if (politica.isTieneSuscripcionActiva()) { %>
                                    *Beneficio de tu plan <strong><%= HtmlEscapeUtil.escapeHtml(politica.getNombrePlan()) %></strong> (<%= politica.getPorcentajeDescuento() %>% OFF) aplicado automáticamente.
                                <% } else { %>
                                    *Sin suscripción activa: tarifa plena y anticipación máxima de 48 hs.
                                <% } %>
                            </div>
                        </form>
                    </div>
                </div>
                
                <!-- NUEVA TARJETA: Pagos Pendientes de Reservas (Señas, Saldos o Multas) -->
                <div class="card border-0 shadow-sm rounded-4 border-start border-warning border-4 mt-4">
                    <div class="card-body p-4">
                        <h5 class="fw-bold text-dark mb-3">
                            <i class="bi bi-receipt me-2 text-warning"></i>Pagos Pendientes
                        </h5>
                        
                        <% 
                            boolean tienePagosPendientes = false;
                            List<Reserva> listaReservas = (List<Reserva>) request.getAttribute("misReservas");
                            
                            if (listaReservas != null) {
                                for (Reserva res : listaReservas) {
                                    // Solo revisamos reservas activas (no canceladas ni ausentes)
                                    if (res.getEstado() != EstadoReserva.CANCELADA && res.getEstado() != EstadoReserva.NO_PRESENTADO) {
                                        
                                        // 1. ¿Tiene la SEÑA pendiente y NO está aprobada?
                                        boolean seniaPendiente = res.getPagoSenia() != null && 
                                                                 res.getPagoSenia().getEstado() != null && 
                                                                 res.getPagoSenia().getEstado() == estacionamiento.domain.EstadoPago.PENDIENTE;
                                        
                                        if (seniaPendiente) {
                                            tienePagosPendientes = true;
                                            String conceptoSenia = "Seña Reserva - " + res.getVehiculo().getPatente();
                        %>
                                            <div class="d-flex justify-content-between align-items-center border-bottom pb-3 mb-3">
                                                <div>
                                                    <span class="badge bg-warning text-dark mb-1">Seña Pendiente</span>
                                                    <h6 class="mb-0 fw-bold"><%= HtmlEscapeUtil.escapeHtml(res.getVehiculo().getPatente()) %> <small class="text-muted fw-normal">(<%= res.getId().getFechaDesde().format(dtf) %>)</small></h6>
                                                    <small class="text-muted fw-bold">$ <%= res.getPagoSenia().getMonto() %></small>
                                                </div>
                                                <form action="<%= request.getContextPath() %>/mis-reservas-user" method="POST" class="m-0">
                                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                    <input type="hidden" name="accion" value="pagarPendiente">
                                                    <input type="hidden" name="idPago" value="<%= res.getPagoSenia().getNumero() %>">
                                                    <input type="hidden" name="concepto" value="<%= HtmlEscapeUtil.escapeHtml(conceptoSenia) %>">
                                                    <button type="submit" class="btn btn-warning btn-sm fw-bold text-dark">
                                                        <i class="bi bi-wallet2 me-1"></i>Pagar
                                                    </button>
                                                </form>
                                            </div>
                        <%              } 
                                        
                                        // 2. ¿Tiene el SALDO DE ESTADÍA o MULTA pendiente y NO está aprobado?
                                        boolean saldoPendiente = res.getPagoSaldo() != null && 
                                                                 res.getPagoSaldo().getEstado() != null && 
                                                                 res.getPagoSaldo().getEstado() == estacionamiento.domain.EstadoPago.PENDIENTE;

                                        if (saldoPendiente) {
                                            tienePagosPendientes = true;
                                            String conceptoSaldo = "Saldo Estadía - " + res.getVehiculo().getPatente();
                        %>
                                            <div class="d-flex justify-content-between align-items-center border-bottom pb-3 mb-3">
                                                <div>
                                                    <span class="badge bg-info text-dark mb-1">Saldo Restante / Estadía</span>
                                                    <h6 class="mb-0 fw-bold"><%= HtmlEscapeUtil.escapeHtml(res.getVehiculo().getPatente()) %> <small class="text-muted fw-normal">(<%= HtmlEscapeUtil.escapeHtml(res.getTipoEstadia().getDescripcion()) %>)</small></h6>
                                                    <small class="text-muted fw-bold">$ <%= res.getPagoSaldo().getMonto() %></small>
                                                </div>
                                                <form action="<%= request.getContextPath() %>/mis-reservas-user" method="POST" class="m-0">
                                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                    <input type="hidden" name="accion" value="pagarPendiente">
                                                    <input type="hidden" name="idPago" value="<%= res.getPagoSaldo().getNumero() %>">
                                                    <input type="hidden" name="concepto" value="<%= HtmlEscapeUtil.escapeHtml(conceptoSaldo) %>">
                                                    <button type="submit" class="btn btn-warning btn-sm fw-bold text-dark">
                                                        <i class="bi bi-wallet2 me-1"></i>Pagar
                                                    </button>
                                                </form>
                                            </div>
                        <%              }
                                    }
                                }
                            }
                            
                            if (!tienePagosPendientes) { 
                        %>
                            <p class="text-muted small mb-0"><i class="bi bi-check2-circle me-1 text-success"></i>Estás al día con tus pagos de cocheras.</p>
                        <% } %>
                    </div>
                </div>
            </div>

            <!-- COLUMNA DERECHA: Historial de Reservas -->
            <div class="col-lg-8">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-body p-4">
                        <h5 class="fw-bold text-dark mb-4"><i class="bi bi-card-list me-2 text-primary"></i>Mis Reservas Activas e Historial</h5>
                        
                        <div class="table-responsive">
                            <table class="table table-hover align-middle">
                                <thead class="table-light text-muted small">
                                    <tr>
                                        <th>Fecha Ingreso</th>
                                        <th>Patente</th>
                                        <th>Lugar Asignado</th>
                                        <th>Estado</th>
                                        <th>Acciones</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <% 
                                        List<Reserva> misReservas = (List<Reserva>) request.getAttribute("misReservas");
                                        if (misReservas != null && !misReservas.isEmpty()) {
                                            for(Reserva r : misReservas) {
                                                
                                                // Definimos el color del badge según tu máquina de estados
                                                String colorBadge = "bg-secondary";
                                                if (r.getEstado() == EstadoReserva.PENDIENTE) colorBadge = "bg-warning text-dark";
                                                else if (r.getEstado() == EstadoReserva.EN_CURSO) colorBadge = "bg-primary";
                                                else if (r.getEstado() == EstadoReserva.SALIDA_PARCIAL) colorBadge = "bg-info text-dark";
                                                else if (r.getEstado() == EstadoReserva.CANCELADA) colorBadge = "bg-danger";
                                                else if (r.getEstado() == EstadoReserva.NO_PRESENTADO) colorBadge = "bg-dark text-white";
                                    %>
                                    <tr>
                                        <!-- 1. Columna: Fecha Ingreso -->
                                        <td>
                                            <div class="fw-bold"><%= r.getId().getFechaDesde().format(dtf) %></div>
                                            <div class="small text-muted"><%= HtmlEscapeUtil.escapeHtml(r.getTipoEstadia().getDescripcion()) %></div>
                                        </td>
                                        
                                        <!-- 2. Columna: Patente -->
                                        <td class="fw-bold"><%= HtmlEscapeUtil.escapeHtml(r.getVehiculo().getPatente()) %></td>
                                        
                                        <!-- 3. Columna: Lugar Asignado -->
                                        <td>
                                            <% if (r.getLugar() != null) { %>
                                                <span class="badge bg-light text-dark border"><i class="bi bi-p-square-fill me-1 text-primary"></i>Lugar <%= r.getLugar().getCodigo() %></span>
                                            <% } else { %>
                                                <span class="text-muted small">N/A</span>
                                            <% } %>
                                        </td>
                                        
                                        <!-- 4. Columna: Estado -->
                                        <td>
                                            <span class="badge <%= colorBadge %> estado-badge rounded-pill"><%= r.getEstado().name() %></span>
                                        </td>
                                        
                                        <!-- 5. Columna: Acciones -->
                                        <td>
                                            <!-- BOTÓN QR: Visible si tiene que entrar, salir o reingresar -->
                                            <% if (r.getEstado() == EstadoReserva.PENDIENTE || r.getEstado() == EstadoReserva.EN_CURSO || r.getEstado() == EstadoReserva.SALIDA_PARCIAL) { %>
                                                <button type="button"
                                                        class="btn btn-primary btn-sm fw-bold shadow-sm me-1 mb-1 btn-pase-qr"
                                                        data-patente="<%= HtmlEscapeUtil.escapeHtml(r.getId().getPatenteVehiculo()) %>"
                                                        data-usuario="<%= r.getId().getNumeroUsuario() %>"
                                                        data-tipo="<%= r.getId().getNumeroTipoEstadia() %>"
                                                        data-desde="<%= HtmlEscapeUtil.escapeHtml(r.getId().getFechaDesde()) %>">
                                                    <i class="bi bi-qr-code"></i> Pase
                                                </button>
                                            <% } %>

                                            <!-- BOTÓN CANCELAR: Solo visible si aún no ingresó -->
                                            <% if (r.getEstado() == EstadoReserva.PENDIENTE) { %>
											    <button type="button"
											            class="btn btn-outline-danger btn-sm mb-1 btn-cancelar-reserva"
											            title="Cancelar reserva"
											            data-patente="<%= HtmlEscapeUtil.escapeHtml(r.getId().getPatenteVehiculo()) %>"
											            data-tipo="<%= r.getId().getNumeroTipoEstadia() %>"
											            data-desde="<%= HtmlEscapeUtil.escapeHtml(r.getId().getFechaDesde()) %>">
											        <i class="bi bi-x-circle"></i>Cancelar
											    </button>
                                            <% } else if (r.getEstado() == EstadoReserva.EN_CURSO) { %>
                                                <span class="small text-muted fst-italic d-block">Vehículo en cochera</span>
                                            <% } else if (r.getEstado() == EstadoReserva.SALIDA_PARCIAL) { %>
                                                <span class="small text-muted fst-italic d-block">Debe regresar</span>
                                            <% } else { %>
                                                <span class="small text-muted">-</span>
                                            <% } %>
                                        </td>
                                    </tr>
                                    <% 
                                            }
                                        } else {
                                    %>
                                    <tr>
                                        <td colspan="5" class="text-center py-5">
                                            <i class="bi bi-cone-striped fs-1 text-muted d-block mb-2"></i>
                                            <span class="text-muted">Aún no tienes reservas registradas.</span>
                                        </td>
                                    </tr>
                                    <% } %>
                                </tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
            
        </div>
    </div>
    
    <!-- Formulario oculto para enviar la cancelación por POST -->
	<form action="<%= request.getContextPath() %>/mis-reservas-user" method="POST" id="formCancelarReserva" class="d-none">
	    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
	    <input type="hidden" name="accion" value="cancelar">
	    <input type="hidden" name="patente" id="cancelPatente">
	    <input type="hidden" name="idTipoEstadia" id="cancelTipoEstadia">
	    <input type="hidden" name="fechaDesde" id="cancelFechaDesde">
	</form>

	<div id="datosPoliticaReserva"
	     data-nombre-plan="<%= HtmlEscapeUtil.escapeHtml(politica.getNombrePlan()) %>"
	     data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
	     data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"
	     class="d-none"></div>
	<%
	    if (error != null) session.removeAttribute("error");
	    if (exito != null) session.removeAttribute("exito");
	%>

    <!-- Script de validaciones -->
	<script>
	        // 1. Declaración de TODAS las referencias al DOM arriba de todo
	        const datosPoliticaEl = document.getElementById('datosPoliticaReserva');
	        const HORAS_ANTICIPACION_MAX = <%= politica.getHorasAnticipacionMax() %>;
	        const DIAS_ANTICIPACION_MAX = <%= politica.getDiasAnticipacionMax() %>;
	        const TIENE_SUSCRIPCION_ACTIVA = <%= politica.isTieneSuscripcionActiva() %>;
	        const TIENE_REEMBOLSO_24H = <%= politica.isTieneSuscripcionActiva() && politica.isReembolsoCancelacion24h() %>;
	        const NOMBRE_PLAN_ACTIVO = datosPoliticaEl ? (datosPoliticaEl.dataset.nombrePlan || '') : '';

	        const selectCochera = document.querySelector('select[name="idCochera"]');
	        const selectTipoEstadia = document.getElementById('selectTipoEstadia');
	        const diaDesde = document.getElementById('diaDesde');
	        const horaDesde = document.getElementById('horaDesde');
	        const diaHasta = document.getElementById('diaHasta');
	        const horaHasta = document.getElementById('horaHasta');
	        const inputFechaDesde = document.getElementById('fechaDesde');
	        const inputFechaHasta = document.getElementById('fechaHasta');
	        const badgeDisp = document.getElementById('badgeDisponibilidad');
	        const btnSubmit = document.querySelector('#formReserva button[type="submit"]');
	
	        // 2. Inicializar fechas mínimas (Hoy) y próximo slot horario disponible
	        const ahora = new Date();
	        // Ajuste local para que no salte al día siguiente después de las 21:00 hs por UTC
	        const offsetMs = ahora.getTimezoneOffset() * 60000;
	        const hoyStr = new Date(ahora.getTime() - offsetMs).toISOString().split('T')[0];
	        
	        diaDesde.min = hoyStr;
	        diaHasta.min = hoyStr;
	        const maxFechaIngreso = new Date(ahora.getTime() + HORAS_ANTICIPACION_MAX * 3600 * 1000);
	        const maxStr = new Date(maxFechaIngreso.getTime() - offsetMs).toISOString().split('T')[0];
	        diaDesde.max = maxStr;
	        diaDesde.value = hoyStr;
	        diaHasta.value = hoyStr;
	
	        // Preseleccionar la próxima hora en punto (ej. si son 15:20, pone 16:00 a 17:00)
	        let proximaHora = ahora.getHours() + 1;
	        if (proximaHora >= 23) proximaHora = 22; 
	        horaDesde.value = String(proximaHora).padStart(2, '0') + ":00";
	        horaHasta.value = String(proximaHora + 1).padStart(2, '0') + ":00";
	
	        // 3. Función que calcula +12hs / +24hs según el Tipo de Estadía
	        function aplicarReglaTipoEstadia() {
	            if (!diaDesde.value || !horaDesde.value) return;
	
	            // Si todavía no eligió tipo de estadía, igual verificamos slots normales
	            if (!selectTipoEstadia || !selectTipoEstadia.value) {
	                actualizarYVerificarSlots();
	                return;
	            }
	
	            const textoTipo = selectTipoEstadia.options[selectTipoEstadia.selectedIndex].text.toLowerCase();
	            
	            let horasASumar = 0;
	            if (textoTipo.includes("media") || textoTipo.includes("12")) {
	                horasASumar = 12;
	            } else if (textoTipo.includes("completa") || textoTipo.includes("24")) {
	                horasASumar = 24;
	            }
	
	            if (horasASumar > 0) {
	                // Creamos la fecha base con el ingreso seleccionado
	                const [anio, mes, dia] = diaDesde.value.split('-').map(Number);
	                const [hora, min] = horaDesde.value.split(':').map(Number);
	                const fechaCalculada = new Date(anio, mes - 1, dia, hora, min);
	
	                // Sumamos las 12 o 24 horas (Date cambia de día/mes/año automáticamente si cruza las 00:00)
	                fechaCalculada.setHours(fechaCalculada.getHours() + horasASumar);
	
	                // Formateamos de vuelta a YYYY-MM-DD y HH:00
	                const anioSalida = fechaCalculada.getFullYear();
	                const mesSalida = String(fechaCalculada.getMonth() + 1).padStart(2, '0');
	                const diaSalida = String(fechaCalculada.getDate()).padStart(2, '0');
	                const horaSalida = String(fechaCalculada.getHours()).padStart(2, '0') + ":00";
	
	                diaHasta.value = anioSalida + "-" + mesSalida + "-" + diaSalida;
	                horaHasta.value = horaSalida;
	
	                // Bloqueamos visualmente los selectores de salida para que no los modifique
	                diaHasta.readOnly = true;
	                diaHasta.style.pointerEvents = 'none';
	                diaHasta.classList.add('bg-light');
	                horaHasta.style.pointerEvents = 'none';
	                horaHasta.classList.add('bg-light');
	            } else {
	                // Es "Por Hora": liberamos los campos para que elija libremente
	                diaHasta.readOnly = false;
	                diaHasta.style.pointerEvents = 'auto';
	                diaHasta.classList.remove('bg-light');
	                horaHasta.style.pointerEvents = 'auto';
	                horaHasta.classList.remove('bg-light');
	            }
	
	            // Disparamos la verificación de cupo con los valores ya actualizados
	            actualizarYVerificarSlots();
	        }
	
	        // 4. Función que une fecha+hora y consulta el cupo por AJAX
	        function actualizarYVerificarSlots() {
	            if (!diaDesde.value || !horaDesde.value || !diaHasta.value || !horaHasta.value) return;
	
	            // Unimos fecha + hora en los inputs ocultos (Formato: YYYY-MM-DDTHH:00)
	            inputFechaDesde.value = diaDesde.value + "T" + horaDesde.value;
	            inputFechaHasta.value = diaHasta.value + "T" + horaHasta.value;
	            diaHasta.min = diaDesde.value;
	
	            const desdeDate = new Date(inputFechaDesde.value);
	            const hastaDate = new Date(inputFechaHasta.value);
	
	            // Validar que no elija un slot en el pasado, salida menor a entrada o fuera de su ventana de anticipación
	            const ahoraReal = new Date();
	            if (desdeDate < ahoraReal) {
	                mostrarEstadoCupo('warning', '<i class="bi bi-clock-history me-1"></i>El horario de ingreso ya pasó.', false);
	                return;
	            }
	            const limiteAnticipacion = new Date(ahoraReal.getTime() + HORAS_ANTICIPACION_MAX * 3600 * 1000);
	            if (desdeDate > limiteAnticipacion) {
	                const msgAnt = TIENE_SUSCRIPCION_ACTIVA
	                    ? 'Tu plan ' + NOMBRE_PLAN_ACTIVO + ' permite reservar con hasta ' + DIAS_ANTICIPACION_MAX + ' días de anticipación.'
	                    : 'Los clientes sin suscripción pueden reservar con hasta 48 hs (2 días) de anticipación. Contratá un Plan Básico para reservar hasta 7 días.';
	                mostrarEstadoCupo('warning', '<i class="bi bi-calendar-x me-1"></i>' + msgAnt, false);
	                return;
	            }
	            if (hastaDate <= desdeDate) {
	                mostrarEstadoCupo('warning', '<i class="bi bi-exclamation-triangle me-1"></i>La salida debe ser al menos 1 hora después del ingreso.', false);
	                return;
	            }
	
	            // Si ya eligió cochera y tipo de estadía, consultamos disponibilidad comercial y física en vivo
	            if (selectCochera.value && selectTipoEstadia && selectTipoEstadia.value) {
	                const url = "<%= request.getContextPath() %>/mis-reservas-user?accion=verificarCupo" +
	                    "&idCochera=" + encodeURIComponent(selectCochera.value) +
	                    "&idTipoEstadia=" + encodeURIComponent(selectTipoEstadia.value) +
	                    "&fechaDesde=" + encodeURIComponent(inputFechaDesde.value) +
	                    "&fechaHasta=" + encodeURIComponent(inputFechaHasta.value);
	
	                fetch(url)
	                    .then(res => res.json())
	                    .then(data => {
	                        if (data.habilitado === false) {
	                            mostrarEstadoCupo('danger', '<i class="bi bi-slash-circle-fill me-1"></i>Esta cochera no tiene habilitada la modalidad de estadía seleccionada.', false);
	                        } else if (data.disponibles > 0) {
	                            mostrarEstadoCupo('success', '<i class="bi bi-check-circle-fill me-1"></i>¡Hay ' + data.disponibles + ' cupo(s) disponible(s) para esta modalidad y horario!', true);
	                        } else if (data.disponibles === 0) {
	                            mostrarEstadoCupo('danger', '<i class="bi bi-x-circle-fill me-1"></i>No hay cupo disponible para esta modalidad en el rango horario seleccionado. Probá otro slot.', false);
	                        } else {
	                            mostrarEstadoCupo('warning', '<i class="bi bi-exclamation-triangle me-1"></i>' + (data.mensaje || 'Verificá los datos seleccionados.'), false);
	                        }
	                    })
	                    .catch(() => mostrarEstadoCupo('secondary', 'Error al verificar cupo.', true));
	            } else if (selectCochera.value && (!selectTipoEstadia || !selectTipoEstadia.value)) {
	                mostrarEstadoCupo('info', '<i class="bi bi-info-circle me-1"></i>Seleccioná un tipo de estadía para verificar disponibilidad.', true);
	            }
	        }
	
	        function mostrarEstadoCupo(tipoAlerta, mensajeHTML, habilitarBoton) {
	            badgeDisp.className = "alert alert-" + tipoAlerta + " py-2 px-3 small fw-bold mb-3 border-0";
	            badgeDisp.innerHTML = mensajeHTML;
	            if (btnSubmit && btnSubmit.innerText !== "Falta cargar un vehículo") {
	                btnSubmit.disabled = !habilitarBoton;
	            }
	        }
	
	        // 5. Asignación de Eventos (Listeners)
	        // Si cambia tipo de estadía o la fecha/hora de entrada -> recalcula salida (+12/+24) y luego verifica cupo
	        if (selectTipoEstadia) {
	            selectTipoEstadia.addEventListener('change', aplicarReglaTipoEstadia);
	        }
	        diaDesde.addEventListener('change', aplicarReglaTipoEstadia);
	        horaDesde.addEventListener('change', aplicarReglaTipoEstadia);
	
	        // Si cambia la cochera o la fecha/hora de salida manualmente (en modo "Por Hora") -> solo verifica cupo
	        selectCochera.addEventListener('change', actualizarYVerificarSlots);
	        diaHasta.addEventListener('change', actualizarYVerificarSlots);
	        horaHasta.addEventListener('change', actualizarYVerificarSlots);
	
	        // Ejecutar una vez al cargar la página
	        actualizarYVerificarSlots();
	
	        // Alertas Flash (leídas desde atributos data-* escapados)
	        const flashErr = datosPoliticaEl ? datosPoliticaEl.dataset.error : '';
	        const flashOk = datosPoliticaEl ? datosPoliticaEl.dataset.exito : '';
	        if (flashErr) {
	            Swal.fire({ icon: 'error', title: 'Operación denegada', text: flashErr });
	        }
	        if (flashOk) {
	            Swal.fire({ icon: 'success', title: '¡Reserva Exitosa!', text: flashOk });
	        }

	        document.querySelectorAll('.btn-pase-qr').forEach(btn => {
	            btn.addEventListener('click', () => {
	                generarPaseQR(btn.dataset.patente, btn.dataset.usuario, btn.dataset.tipo, btn.dataset.desde);
	            });
	        });

	        document.querySelectorAll('.btn-cancelar-reserva').forEach(btn => {
	            btn.addEventListener('click', () => {
	                cancelarReserva(btn.dataset.patente, btn.dataset.tipo, btn.dataset.desde);
	            });
	        });
	        
	        // FUNCIÓN PARA DIBUJAR EL QR
	        let patenteQrActual = '';
	        function generarPaseQR(patente, usuario, tipoEstadia, fechaDesde) {
	        	patenteQrActual = patente;
	            const cadenaQR = patente + "|" + usuario + "|" + tipoEstadia + "|" + fechaDesde;
	
	            new QRious({
	                element: document.getElementById('canvasQR'),
	                value: cadenaQR,
	                size: 240,      
	                padding: 15, 
	                background: 'white', 
	                level: 'M'      
	            });
	
	            const modal = new bootstrap.Modal(document.getElementById('modalQR'));
	            modal.show();
	        }
	        
	        function descargarPaseQR() {
	            const canvas = document.getElementById('canvasQR');
	            if (!canvas) return;

	            const enlace = document.createElement('a');
	            enlace.href = canvas.toDataURL('image/png');
	            enlace.download = 'Pase-QR-' + (patenteQrActual || 'Reserva') + '.png';
	            document.body.appendChild(enlace);
	            enlace.click();
	            document.body.removeChild(enlace);
	        }
	        
	        function cancelarReserva(patente, idTipoEstadia, fechaDesde) {
	            const horasFaltantes = (new Date(fechaDesde).getTime() - Date.now()) / (3600 * 1000);
	            const aplicaReembolso = TIENE_REEMBOLSO_24H && horasFaltantes >= 24;
	            const textoPolitica = aplicaReembolso
	                ? '<small class="text-success fw-semibold">Por tu plan ' + NOMBRE_PLAN_ACTIVO + ' y cancelar con al menos 24 hs de anticipación, tu seña abonada quedará marcada como reembolsable / saldo a favor.</small>'
	                : '<small class="text-muted">Recordá que, por políticas municipales, la seña abonada no es reembolsable (requiere suscripción activa y al menos 24 hs de anticipación).</small>';

	            Swal.fire({
	                title: '¿Cancelar esta reserva?',
	                html: 'Vas a cancelar la reserva del vehículo <strong>' + patente + '</strong>.<br>' + textoPolitica,
	                icon: 'warning',
	                showCancelButton: true,
	                confirmButtonColor: '#dc3545',
	                cancelButtonColor: '#6c757d',
	                confirmButtonText: 'Sí, cancelar reserva',
	                cancelButtonText: 'Volver'
	            }).then((result) => {
	                if (result.isConfirmed) {
	                    document.getElementById('cancelPatente').value = patente;
	                    document.getElementById('cancelTipoEstadia').value = idTipoEstadia;
	                    document.getElementById('cancelFechaDesde').value = fechaDesde;
	                    document.getElementById('formCancelarReserva').submit();
	                }
	            });
	        }
	        
	        
	    </script>

	<!-- Modal para el QR De entrada/salida/entradaParcial-->
	<div class="modal fade" id="modalQR" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered modal-sm">
        <div class="modal-content rounded-4 shadow">
            <div class="modal-header border-0 pb-0">
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Cerrar"></button>
            </div>
            <div class="modal-body text-center pb-4">
                <h5 class="fw-bold text-dark mb-3">Tu Pase de Acceso</h5>
                <canvas id="canvasQR" class="mb-3 shadow-sm rounded-3 border p-2"></canvas>
                <p class="small text-muted mb-3">Acercá este código al lector de la barrera al ingresar y al salir.</p>
                <button type="button" class="btn btn-primary w-100 fw-semibold" onclick="descargarPaseQR()">
                    <i class="bi bi-download me-1"></i>Descargar QR
                </button>
            </div>
        </div>
    </div>
</div>
	<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>

</html>