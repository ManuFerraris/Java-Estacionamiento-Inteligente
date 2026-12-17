<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="estacionamiento.dto.PadronMorosidadDTO" %>
<%@ page import="estacionamiento.domain.EstadoSuscripcion" %>
<%@ page import="estacionamiento.domain.EstadoPago" %>
<%@ page import="estacionamiento.util.HtmlEscapeUtil" %>
<%
    @SuppressWarnings("unchecked")
    List<PadronMorosidadDTO> padron = (List<PadronMorosidadDTO>) request.getAttribute("padron");
    String filtroSuscripcion = (String) request.getAttribute("filtroSuscripcion");
    String filtroPago = (String) request.getAttribute("filtroPago");
    String error = (String) request.getAttribute("error");

    if (filtroSuscripcion == null) filtroSuscripcion = "";
    if (filtroPago == null) filtroPago = "";

    int total = (padron != null) ? padron.size() : 0;
    int cantMorosos = 0;
    int cantAlDia = 0;
    if (padron != null) {
        for (PadronMorosidadDTO item : padron) {
            if (item.esMoroso()) cantMorosos++;
            else if (item.estaAlDia()) cantAlDia++;
        }
    }

    DateTimeFormatter fmtFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy");
%>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Padrón de Morosidad - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <style>
        @media print {
            .no-print { display: none !important; }
            .card { box-shadow: none !important; border: 1px solid #dee2e6 !important; }
        }
    </style>
</head>
<body class="bg-light">

    <div class="container py-4">

        <!-- Encabezado -->
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
            <div>
                <h2 class="fw-bold mb-1">
                    <i class="bi bi-shield-exclamation text-danger me-2"></i>Padrón de Suscriptores y Morosidad
                </h2>
                <p class="text-muted small mb-0">Reporte en tiempo real cruzando estado de suscripción con el último comprobante emitido.</p>
            </div>
            <div class="d-flex gap-2 no-print">
                <button type="button" class="btn btn-outline-dark btn-sm fw-semibold" onclick="window.print()">
                    <i class="bi bi-printer me-1"></i>Imprimir / PDF
                </button>
                <a href="<%= request.getContextPath() %>/dashboard-oficina" class="btn btn-secondary btn-sm fw-semibold">
                    <i class="bi bi-arrow-left me-1"></i>Volver al Panel
                </a>
            </div>
        </div>

        <% if (error != null) { %>
            <div class="alert alert-danger rounded-3 shadow-sm"><%= HtmlEscapeUtil.escapeHtml(error) %></div>
        <% } %>

        <!-- Resumen KPI -->
        <div class="row g-3 mb-4">
            <div class="col-md-4">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-body py-3 px-4">
                        <span class="text-muted small fw-semibold text-uppercase">Suscripciones listadas</span>
                        <h3 class="fw-bold mb-0 mt-1 text-dark"><%= total %></h3>
                    </div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="card border-0 shadow-sm rounded-4 border-start border-success border-4">
                    <div class="card-body py-3 px-4">
                        <span class="text-muted small fw-semibold text-uppercase">Activas al día</span>
                        <h3 class="fw-bold mb-0 mt-1 text-success"><%= cantAlDia %></h3>
                    </div>
                </div>
            </div>
            <div class="col-md-4">
                <div class="card border-0 shadow-sm rounded-4 border-start border-danger border-4">
                    <div class="card-body py-3 px-4">
                        <span class="text-muted small fw-semibold text-uppercase">En mora / Vencidas</span>
                        <h3 class="fw-bold mb-0 mt-1 text-danger"><%= cantMorosos %></h3>
                    </div>
                </div>
            </div>
        </div>

        <!-- Filtros -->
        <div class="card border-0 shadow-sm rounded-4 mb-4 no-print">
            <div class="card-body p-4">
                <form action="<%= request.getContextPath() %>/padron-morosidad-oficina" method="GET" class="row g-3 align-items-end">
                    <div class="col-md-4">
                        <label class="form-label small fw-bold text-muted">Estado de Suscripción</label>
                        <select name="filtroSuscripcion" class="form-select">
                            <option value="">-- Todos --</option>
                            <% for (EstadoSuscripcion est : EstadoSuscripcion.values()) { %>
                                <option value="<%= est.name() %>" <%= est.name().equals(filtroSuscripcion) ? "selected" : "" %>>
                                    <%= est.name() %>
                                </option>
                            <% } %>
                        </select>
                    </div>
                    <div class="col-md-4">
                        <label class="form-label small fw-bold text-muted">Estado del Último Pago</label>
                        <select name="filtroPago" class="form-select">
                            <option value="">-- Todos --</option>
                            <% for (EstadoPago ep : EstadoPago.values()) { %>
                                <option value="<%= ep.name() %>" <%= ep.name().equals(filtroPago) ? "selected" : "" %>>
                                    <%= ep.name() %>
                                </option>
                            <% } %>
                            <option value="SIN_PAGOS" <%= "SIN_PAGOS".equals(filtroPago) ? "selected" : "" %>>SIN PAGOS EMITIDOS</option>
                        </select>
                    </div>
                    <div class="col-md-4 d-flex gap-2">
                        <button type="submit" class="btn btn-primary fw-semibold flex-grow-1">
                            <i class="bi bi-funnel-fill me-1"></i>Filtrar
                        </button>
                        <a href="<%= request.getContextPath() %>/padron-morosidad-oficina" class="btn btn-outline-secondary">
                            Limpiar
                        </a>
                    </div>
                </form>
            </div>
        </div>

        <!-- Tabla del Padrón -->
        <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0">
                    <thead class="table-dark">
                        <tr>
                            <th class="ps-4">Suscriptor</th>
                            <th>Plan</th>
                            <th>Vencimiento</th>
                            <th>Estado Suscripción</th>
                            <th>Último Pago</th>
                            <th>Situación</th>
                            <th class="text-end pe-4 no-print">Gestión</th>
                        </tr>
                    </thead>
                    <tbody class="bg-white">
                        <% if (padron == null || padron.isEmpty()) { %>
                            <tr>
                                <td colspan="7" class="text-center py-5 text-muted">
                                    <i class="bi bi-inbox fs-2 d-block mb-2 opacity-50"></i>
                                    No se encontraron suscriptores con los filtros seleccionados.
                                </td>
                            </tr>
                        <% } else {
                            for (PadronMorosidadDTO item : padron) {
                                String badgeSub = "bg-secondary";
                                if (item.getEstadoSuscripcion() == EstadoSuscripcion.ACTIVA) badgeSub = "bg-success";
                                else if (item.getEstadoSuscripcion() == EstadoSuscripcion.VENCIDA) badgeSub = "bg-danger";
                                else if (item.getEstadoSuscripcion() == EstadoSuscripcion.PAUSADA) badgeSub = "bg-warning text-dark";

                                EstadoPago ep = item.getEstadoUltimoPago();
                                String badgePago = "bg-secondary";
                                if (ep == EstadoPago.APROBADO || ep == EstadoPago.PAGADO) badgePago = "bg-success";
                                else if (ep == EstadoPago.RECHAZADO || ep == EstadoPago.VENCIDO) badgePago = "bg-danger";
                                else if (ep == EstadoPago.PENDIENTE) badgePago = "bg-warning text-dark";
                        %>
                            <tr class="<%= item.esMoroso() ? "table-danger bg-opacity-10" : "" %>">
                                <td class="ps-4">
                                    <div class="fw-bold text-dark">
                                        #<%= item.getNumeroUsuario() %> · <%= HtmlEscapeUtil.escapeHtml(item.getNombreCompleto()) %>
                                    </div>
                                    <div class="small text-muted"><%= HtmlEscapeUtil.escapeHtml(item.getMailUsuario()) %></div>
                                </td>
                                <td><span class="badge bg-light text-dark border">Plan #<%= item.getCodigoPlan() %></span></td>
                                <td class="small">
                                    <%= item.getFechaHasta() != null ? item.getFechaHasta().format(fmtFecha) : "Sin fecha" %>
                                </td>
                                <td>
                                    <span class="badge <%= badgeSub %>"><%= item.getEstadoSuscripcion() %></span>
                                </td>
                                <td>
                                    <% if (ep != null) { %>
                                        <span class="badge <%= badgePago %>"><%= ep.name() %></span>
                                        <div class="small text-muted mt-1">
                                            $<%= item.getMontoUltimoPago() %>
                                            <% if (item.getFechaEmisionUltimoPago() != null) { %>
                                                · <%= item.getFechaEmisionUltimoPago().format(fmtFecha) %>
                                            <% } %>
                                        </div>
                                    <% } else { %>
                                        <span class="badge bg-light text-muted border">Sin pagos</span>
                                    <% } %>
                                </td>
                                <td>
                                    <% if (item.esMoroso()) { %>
                                        <span class="text-danger fw-bold small">
                                            <i class="bi bi-exclamation-octagon-fill me-1"></i>Moroso / Revisar
                                        </span>
                                    <% } else if (item.estaAlDia()) { %>
                                        <span class="text-success fw-bold small">
                                            <i class="bi bi-check-circle-fill me-1"></i>Acceso Habilitado
                                        </span>
                                    <% } else { %>
                                        <span class="text-muted small">Seguimiento</span>
                                    <% } %>
                                </td>
                                <td class="text-end pe-4 no-print">
                                    <a href="<%= request.getContextPath() %>/suscripciones-oficina" class="btn btn-outline-primary btn-sm">
                                        <i class="bi bi-gear me-1"></i>Gestionar
                                    </a>
                                </td>
                            </tr>
                        <%  }
                           } %>
                    </tbody>
                </table>
            </div>
        </div>
    </div>

    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>