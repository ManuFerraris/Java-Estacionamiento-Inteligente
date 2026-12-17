
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="java.util.Map" %>
<%@ page import="java.math.BigDecimal" %>
<%@ page import="estacionamiento.domain.Usuario" %>
<%@ page import="estacionamiento.domain.Suscripcion" %>
<%@ page import="estacionamiento.domain.PagoSuscripcion" %>
<%@ page import="estacionamiento.domain.TipoPlan" %>
<%@ page import="estacionamiento.domain.TipoPago" %>
<%@ page import="estacionamiento.domain.Beneficio" %>
<%@ page import="estacionamiento.domain.Vehiculo" %>

<!DOCTYPE html>
<html lang="es">

<head>
    <meta charset="UTF-8">
    <title>Mis Suscripciones - MR Estacionamiento</title>

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
    <script src="https://cdnjs.cloudflare.com/ajax/libs/qrious/4.0.2/qrious.min.js"></script>

    <style>
        .hover-card {
            transition: all 0.3s ease-in-out;
            cursor: pointer;
        }

        .hover-card:hover {
            transform: translateY(-5px);
            box-shadow: 0 0.5rem 1rem rgba(0,0,0,0.15) !important;
            border-color: #0d6efd !important;
        }
    </style>
</head>

<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container px-4 mb-5">

        <div class="d-flex justify-content-between align-items-center mb-4 mt-3">
            <h2 class="text-secondary fw-bold">
                <i class="bi bi-card-checklist me-2 text-success"></i>Mis Suscripciones
            </h2>
        </div>

        <%
            String error = (String) session.getAttribute("error");
            String exito = (String) session.getAttribute("exito");
        %>

        <div class="row g-4">

            <!-- COLUMNA IZQUIERDA: Estado Actual y Pagos Pendientes -->
            <div class="col-lg-4">

                <!-- Tarjeta de Plan Actual -->
                <div class="card border-0 shadow-sm rounded-4 mb-4">

                    <div class="card-header bg-success text-white py-3 rounded-top-4">
                        <h5 class="mb-0">
                            <i class="bi bi-star-fill me-2"></i>Plan Actual
                        </h5>
                    </div>

                    <div class="card-body p-4 text-center">

                        <%
                            Suscripcion activa = (Suscripcion) request.getAttribute("suscripcionActiva");

                            if (activa != null) {
                        %>

                            <h3 class="fw-bold text-dark mb-1">
                                <%= HtmlEscapeUtil.escapeHtml(activa.getTipoPlan().getNombre()) %>
                            </h3>

                            <p class="text-muted mb-3">
                                Vence el: <%= activa.getFechaHasta().toLocalDate() %>
                            </p>

                            <span class="badge bg-success bg-opacity-10 text-success border border-success px-3 py-2 rounded-pill">
                                Activa
                            </span>

                            <% if (activa.getCocheraFija() != null && activa.getLugarFijo() != null) { %>
                                <div class="mt-3 p-3 rounded-3 text-start border" style="background-color:#f3e8ff; border-color:#c084fc !important;">
                                    <div class="small fw-bold" style="color:#6b21a8;">
                                        <i class="bi bi-p-square-fill me-1"></i>Box Mensual Garantizado
                                    </div>
                                    <div class="fw-bold text-dark mt-1">
                                        <%= HtmlEscapeUtil.escapeHtml(activa.getCocheraFija().getNombre()) %>
                                    </div>
                                    <div class="small text-muted mb-2">
                                        Box #<%= activa.getLugarFijo().getCodigo() %> · Piso <%= activa.getLugarFijo().getNumeroPiso() %>
                                        (<%= HtmlEscapeUtil.escapeHtml(activa.getLugarFijo().getDescripcion()) %>)
                                    </div>
                                    <button type="button"
                                            class="btn btn-sm w-100 fw-bold text-white"
                                            style="background-color:#7e22ce;"
                                            data-bs-toggle="modal"
                                            data-bs-target="#modalQrMensualista"
                                            onclick="generarQrMensualista()">
                                        <i class="bi bi-qr-code me-1"></i>Ver Pase QR Mensualista
                                    </button>
                                </div>
                            <% } %>

                            <% if (activa.getTipoPlanSiguiente() != null) { %>
                                <div class="alert alert-info text-start small mt-3 mb-0 rounded-3 border-0 shadow-sm">
                                    <div class="fw-bold mb-1">
                                        <i class="bi bi-calendar-event me-1"></i>Cambio programado
                                    </div>
                                    <p class="mb-2">
                                        Pasarás al plan <strong><%= HtmlEscapeUtil.escapeHtml(activa.getTipoPlanSiguiente().getNombre()) %></strong>
                                        el <strong><%= activa.getFechaHasta().toLocalDate() %></strong>.
                                        Mantenés tus beneficios actuales hasta esa fecha.
                                    </p>
                                    <form action="<%= request.getContextPath() %>/mis-suscripciones-user" method="POST" class="m-0">
                                        <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                        <input type="hidden" name="accion" value="cancelarDowngrade">
                                        <button type="submit"
                                                class="btn btn-outline-danger btn-sm w-100 fw-semibold"
                                                onclick="return confirm('¿Deseas cancelar el cambio programado y continuar con tu plan actual?');">
                                            <i class="bi bi-x-circle me-1"></i>Cancelar cambio programado
                                        </button>
                                    </form>
                                </div>
                            <% } %>

                        <% } else { %>

                            <i class="bi bi-slash-circle text-muted fs-1 mb-2 d-block"></i>
                            <h5 class="text-muted">Sin plan activo</h5>
                            <p class="small text-muted mb-0">
                                Selecciona un plan del catálogo para comenzar.
                            </p>

                        <% } %>

                    </div>
                </div>

                <!-- Tarjeta de Pagos Pendientes -->
                <div class="card border-0 shadow-sm rounded-4 border-start border-warning border-4">

                    <div class="card-body p-4">

                        <h5 class="fw-bold text-dark mb-3">
                            <i class="bi bi-receipt me-2 text-warning"></i>Facturas Pendientes
                        </h5>

                        <%
                            List<PagoSuscripcion> pendientes =
                                (List<PagoSuscripcion>) request.getAttribute("pagosPendientes");

                            if (pendientes != null && !pendientes.isEmpty()) {

                                for (PagoSuscripcion p : pendientes) {

                                    String nombrePlan = p.getSuscripcion().getTipoPlan().getNombre();
                        %>

                            <div class="d-flex justify-content-between align-items-center border-bottom pb-3 mb-3">

                                <div>
                                    <h6 class="mb-0 fw-bold"><%= HtmlEscapeUtil.escapeHtml(nombrePlan) %></h6>
                                    <small class="text-muted">$ <%= p.getMonto() %></small>
                                </div>

                                <form action="<%= request.getContextPath() %>/mis-suscripciones-user"
                                      method="POST" class="m-0">

                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                    <input type="hidden" name="accion" value="pagar">
                                    <input type="hidden" name="idPagoSuscripcion" value="<%= p.getId() %>">

                                    <button type="submit" class="btn btn-warning btn-sm fw-bold text-dark">
                                        <i class="bi bi-wallet2 me-1"></i>Pagar
                                    </button>

                                </form>

                            </div>

                        <%
                                }

                            } else {
                        %>

                            <p class="text-muted small mb-0">
                                <i class="bi bi-check2-circle me-1"></i>
                                Estás al día con tus pagos.
                            </p>

                        <% } %>

                    </div>
                </div>

            </div>

            <!-- COLUMNA DERECHA: Catálogo de Planes -->
            <div class="col-lg-8">

                <div class="card border-0 shadow-sm rounded-4">

                    <div class="card-body p-4">

                        <h5 class="fw-bold text-dark mb-4">
                            <i class="bi bi-shop me-2 text-primary"></i>Catálogo de Planes
                        </h5>

                        <div class="row g-3">

                            <%
                                List<TipoPlan> planes =
                                    (List<TipoPlan>) request.getAttribute("listaPlanes");
                                Map<Integer, BigDecimal> preciosPorPlan =
                                    (Map<Integer, BigDecimal>) request.getAttribute("preciosVigentesPorPlan");
                                List<Vehiculo> misVehiculos =
                                    (List<Vehiculo>) request.getAttribute("misVehiculos");
                                BigDecimal precioActualPlan = (activa != null && preciosPorPlan != null)
                                    ? preciosPorPlan.get(activa.getTipoPlan().getCodigo())
                                    : null;

                                boolean hayPlanesActivos = false;

                                if (planes != null && !planes.isEmpty()) {

                                    for (TipoPlan plan : planes) {

                                        // Solamente mostramos planes que no tengan fecha de baja.
                                        if (plan.getFechaBaja() == null) {

                                            hayPlanesActivos = true;
                                            BigDecimal precioPlan = (preciosPorPlan != null) ? preciosPorPlan.get(plan.getCodigo()) : null;
                                            boolean esPlanActual = (activa != null && activa.getTipoPlan().getCodigo().equals(plan.getCodigo()));
                                            boolean esDowngradeProgramado = (activa != null
                                                    && activa.getTipoPlanSiguiente() != null
                                                    && activa.getTipoPlanSiguiente().getCodigo().equals(plan.getCodigo()));
                                            boolean esUpgrade = (!esPlanActual && activa != null && precioPlan != null && precioActualPlan != null
                                                    && precioPlan.compareTo(precioActualPlan) > 0);
                                            boolean esDowngrade = (!esPlanActual && activa != null && precioPlan != null && precioActualPlan != null
                                                    && precioPlan.compareTo(precioActualPlan) < 0);
                                            boolean esCambioLateral = (!esPlanActual && activa != null && precioPlan != null && precioActualPlan != null
                                                    && precioPlan.compareTo(precioActualPlan) == 0);
                            %>

                                <div class="col-md-6">

                                    <div class="card h-100 border <%= esPlanActual ? "border-success border-2" : "" %> bg-white shadow-sm hover-card">

                                        <div class="card-body p-4 d-flex flex-column">

                                            <div class="text-center mb-3">

                                                <h5 class="fw-bold text-primary mb-1">
                                                    <%= HtmlEscapeUtil.escapeHtml(plan.getNombre()) %>
                                                </h5>

                                                <% if (plan.isIncluyeBoxMensual()) { %>
                                                    <span class="badge rounded-pill mb-2 text-white" style="background-color:#7e22ce;">
                                                        <i class="bi bi-p-square-fill me-1"></i>Box Fijo Mensual Garantizado
                                                    </span>
                                                <% } %>

                                                <% if (precioPlan != null) { %>
                                                    <div class="fs-5 fw-bold text-dark mb-1">
                                                        $ <%= precioPlan %> <span class="small text-muted fw-normal">/ mes</span>
                                                    </div>
                                                <% } %>

                                                <p class="text-muted small mb-0">
                                                    <%= HtmlEscapeUtil.escapeHtml(plan.getDetalle()) %>
                                                </p>

                                            </div>

                                            <div class="bg-light rounded-3 p-3 flex-grow-1 mb-4">

                                                <span class="d-block small fw-bold text-secondary mb-2">
                                                    Beneficios incluidos:
                                                </span>

                                                <ul class="list-unstyled small mb-0 text-start">

                                                    <%
                                                        if (plan.getBeneficios() != null
                                                            && !plan.getBeneficios().isEmpty()) {

                                                            for (Beneficio beneficio : plan.getBeneficios()) {
                                                    %>

                                                        <li class="mb-2 text-muted d-flex align-items-start">
                                                            <i class="bi bi-check-circle-fill text-success me-2 mt-1"></i>
                                                            <span><%= HtmlEscapeUtil.escapeHtml(beneficio.getDescripcion()) %></span>
                                                        </li>

                                                    <%
                                                            }

                                                        } else {
                                                    %>

                                                        <li class="text-muted small fst-italic">
                                                            Beneficios estándar de cochera.
                                                        </li>

                                                    <% } %>

                                                </ul>

                                            </div>

                                            <% if (esPlanActual) { %>
                                                <button type="button" class="btn btn-success w-100 fw-bold mt-auto" disabled>
                                                    <i class="bi bi-check-circle-fill me-2"></i>Plan Actual
                                                </button>
                                            <% } else if (plan.isIncluyeBoxMensual()) { %>
                                                <div class="alert small text-start rounded-3 mb-2 mt-auto border"
                                                     style="background-color:#f3e8ff; border-color:#c084fc !important; color:#581c87;">
                                                    <i class="bi bi-building-check me-1 fw-bold"></i>
                                                    <strong>Alta presencial:</strong> acercate a la cochera para probar el espacio y que el encargado te asigne tu box fijo.
                                                </div>
                                                <button type="button" class="btn btn-outline-secondary w-100 fw-bold" disabled>
                                                    <i class="bi bi-person-badge me-2"></i>Gestión Presencial en Cochera
                                                </button>
                                            <% } else if (esDowngradeProgramado) { %>
                                                <button type="button" class="btn btn-outline-info w-100 fw-bold mt-auto" disabled>
                                                    <i class="bi bi-calendar-check me-2"></i>Programado para Próximo Ciclo
                                                </button>
                                            <% } else { 
                                                String claseBoton = "btn-outline-primary";
                                                String iconoBoton = "bi-cart-plus";
                                                String textoBoton = "Seleccionar Plan";
                                                String textoConfirm = "¿Deseas contratar este plan? Se generará una factura pendiente por 30 días.";

                                                if (esUpgrade) {
                                                    claseBoton = "btn-primary";
                                                    iconoBoton = "bi-arrow-up-circle-fill";
                                                    textoBoton = "Mejorar Plan (Upgrade)";
                                                    textoConfirm = "¿Confirmás el Upgrade inmediato a " + plan.getNombre()
                                                            + "? Se cobrará únicamente la diferencia prorrateada por los días restantes del ciclo actual.";
                                                } else if (esDowngrade) {
                                                    claseBoton = "btn-outline-secondary";
                                                    iconoBoton = "bi-arrow-down-circle";
                                                    textoBoton = "Programar Cambio (Downgrade)";
                                                    textoConfirm = "¿Deseas programar el cambio a " + plan.getNombre()
                                                            + " para el próximo ciclo? Seguirás con tu plan actual hasta el vencimiento sin cargos hoy.";
                                                } else if (esCambioLateral) {
                                                    claseBoton = "btn-outline-primary";
                                                    iconoBoton = "bi-arrow-left-right";
                                                    textoBoton = "Cambiar a este Plan";
                                                    textoConfirm = "¿Confirmás el cambio inmediato a " + plan.getNombre()
                                                            + " sin cargo adicional (misma tarifa mensual)?";
                                                }
                                            %>
                                                <form action="<%= request.getContextPath() %>/mis-suscripciones-user"
                                                      method="POST" class="mt-auto form-confirmar-plan"
                                                      data-confirm="<%= HtmlEscapeUtil.escapeHtml(textoConfirm) %>">

                                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                    <input type="hidden" name="accion" value="contratar">
                                                    <input type="hidden" name="codigoPlan" value="<%= plan.getCodigo() %>">

                                                    <button type="submit"
                                                            class="btn <%= claseBoton %> w-100 fw-bold">

                                                        <i class="bi <%= iconoBoton %> me-2"></i><%= textoBoton %>

                                                    </button>

                                                </form>
                                            <% } %>

                                        </div>
                                    </div>
                                </div>

                            <%
                                        } // Fin del if de plan activo

                                    } // Fin del for de planes
                                }

                                if (!hayPlanesActivos) {
                            %>

                                <div class="col-12 text-center py-5">

                                    <i class="bi bi-inbox text-muted fs-1 d-block mb-3"></i>

                                    <h6 class="text-muted">
                                        No hay planes disponibles en este momento.
                                    </h6>

                                </div>

                            <% } %>

                        </div>

                    </div>
                </div>

            </div>

        </div>
    </div>

    <% if (activa != null && activa.getCocheraFija() != null && activa.getLugarFijo() != null) { %>
        <!-- Modal Pase QR Mensualista -->
        <div class="modal fade" id="modalQrMensualista" tabindex="-1" aria-hidden="true">
            <div class="modal-dialog modal-dialog-centered">
                <div class="modal-content border-0 rounded-4 shadow">
                    <div class="modal-header text-white rounded-top-4" style="background-color:#7e22ce;">
                        <h5 class="modal-title fw-bold">
                            <i class="bi bi-qr-code-scan me-2"></i>Pase QR Mensualista
                        </h5>
                        <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Cerrar"></button>
                    </div>
                    <div class="modal-body p-4 text-center">
                        <p class="small text-muted mb-2">
                            Presentá este pase en el tótem de barrera o en cabina para ingreso y egreso libre en
                            <strong><%= HtmlEscapeUtil.escapeHtml(activa.getCocheraFija().getNombre()) %></strong> (Box #<%= activa.getLugarFijo().getCodigo() %>).
                        </p>

                        <%
                            Map<String, String> qrsMensualistaPorPatente = (Map<String, String>) request.getAttribute("qrsMensualistaPorPatente");
                            if (misVehiculos != null && !misVehiculos.isEmpty()) {
                        %>
                            <div class="mb-3 text-start">
                                <label for="selectPatenteQrMensual" class="form-label small fw-bold text-secondary">Vehículo registrado:</label>
                                <select id="selectPatenteQrMensual" class="form-select form-select-sm" onchange="generarQrMensualista()">
                                    <% for (Vehiculo v : misVehiculos) {
                                           String qrFirmado = (qrsMensualistaPorPatente != null) ? qrsMensualistaPorPatente.get(v.getPatente()) : "";
                                    %>
                                        <option value="<%= HtmlEscapeUtil.escapeHtml(v.getPatente()) %>"
                                                data-qr="<%= HtmlEscapeUtil.escapeHtml(qrFirmado) %>"><%= HtmlEscapeUtil.escapeHtml(v.getPatente()) %><%= (v.getDescripcion() != null && !v.getDescripcion().isEmpty()) ? " - " + HtmlEscapeUtil.escapeHtml(v.getDescripcion()) : "" %></option>
                                    <% } %>
                                </select>
                            </div>
                            <div class="p-3 bg-light rounded-4 d-inline-block border mb-2">
                                <canvas id="canvasQrMensualista"></canvas>
                            </div>
                            <div class="small font-monospace text-muted mt-1" id="textoCadenaQrMensualista"></div>
                        <% } else { %>
                            <div class="alert alert-warning small mb-0">
                                Registrá al menos un vehículo en <strong>Mis Vehículos</strong> para emitir tu Pase QR Mensualista.
                            </div>
                        <% } %>
                    </div>
                </div>
            </div>
        </div>
    <% } %>

    <div id="flashMensajesSusc"
         data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
         data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"
         class="d-none"></div>
    <%
        if (error != null) session.removeAttribute("error");
        if (exito != null) session.removeAttribute("exito");
    %>

    <script>
        document.querySelectorAll('.form-confirmar-plan').forEach(form => {
            form.addEventListener('submit', (e) => {
                const msg = form.dataset.confirm || '¿Confirmás esta operación?';
                if (!confirm(msg)) e.preventDefault();
            });
        });

        function generarQrMensualista() {
            const selectPatente = document.getElementById('selectPatenteQrMensual');
            const canvas = document.getElementById('canvasQrMensualista');
            if (!selectPatente || !canvas) return;

            const opcion = selectPatente.options[selectPatente.selectedIndex];
            const cadenaQr = opcion ? (opcion.dataset.qr || '') : '';
            if (!cadenaQr) return;

            new QRious({
                element: canvas,
                value: cadenaQr,
                size: 220,
                level: 'M'
            });
            const textoEl = document.getElementById('textoCadenaQrMensualista');
            if (textoEl) textoEl.textContent = cadenaQr;
        }

        const flashSusc = document.getElementById('flashMensajesSusc');
        if (flashSusc && flashSusc.dataset.error) {
            Swal.fire({ icon: 'error', title: 'Oops...', text: flashSusc.dataset.error });
        }
        if (flashSusc && flashSusc.dataset.exito) {
            Swal.fire({ icon: 'success', title: '¡Éxito!', text: flashSusc.dataset.exito });
        }

    </script>

    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>

</body>
</html>
