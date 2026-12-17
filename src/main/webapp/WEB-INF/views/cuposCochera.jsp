<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="estacionamiento.domain.Cochera" %>
<%@ page import="estacionamiento.dto.CupoCocheraDTO" %>

<%!
    private String escaparHTML(Object valor) {
        if (valor == null) return "";
        return valor.toString()
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
%>

<%
    Boolean sinCocheras = (Boolean) request.getAttribute("sinCocheras");
    List<Cochera> cocherasAutorizadas = (List<Cochera>) request.getAttribute("cocherasAutorizadas");
    Cochera cocheraActual = (Cochera) request.getAttribute("cocheraActual");
    List<CupoCocheraDTO> listaCupos = (List<CupoCocheraDTO>) request.getAttribute("listaCupos");
    Long lugaresActivosObj = (Long) request.getAttribute("lugaresActivos");
    Long lugaresDisponiblesCuposObj = (Long) request.getAttribute("lugaresDisponiblesCupos");
    Long lugaresMensualistasObj = (Long) request.getAttribute("lugaresMensualistas");
    Integer cupoMensualistasObj = (Integer) request.getAttribute("cupoMensualistas");
    Integer totalAsignadoObj = (Integer) request.getAttribute("totalAsignado");

    long lugaresActivos = (lugaresActivosObj != null) ? lugaresActivosObj : 0L;
    long lugaresDisponiblesCupos = (lugaresDisponiblesCuposObj != null) ? lugaresDisponiblesCuposObj : lugaresActivos;
    long lugaresMensualistas = (lugaresMensualistasObj != null) ? lugaresMensualistasObj : Math.max(0L, lugaresActivos - lugaresDisponiblesCupos);
    int cupoMensualistas = (cupoMensualistasObj != null) ? cupoMensualistasObj : (int) lugaresMensualistas;
    int totalAsignado = (totalAsignadoObj != null) ? totalAsignadoObj : 0;

    String error = (String) request.getAttribute("error");
    String exito = (String) request.getAttribute("exito");
%>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>Cupos por Tipo de Estadía - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
</head>
<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container mt-4 mb-5">

        <div class="d-flex flex-wrap justify-content-between align-items-center mb-4">
            <div>
                <h2 class="text-secondary fw-bold mb-1">
                    <i class="bi bi-sliders me-2 text-primary"></i>Configuración de Cupos por Cochera
                </h2>
                <p class="text-muted small mb-0">
                    Definí cuántos lugares de la cochera se destinan a cada modalidad eventual y cuántos al cupo de mensualistas. La suma (<code>cuposEventuales + cupoMensualistas</code>) no puede superar los lugares físicos activos.
                </p>
            </div>
            <div class="mt-2 mt-md-0">
                <% if (usuarioSesion != null && usuarioSesion.getRol() == RolesUsuario.ADMIN) { %>
                    <a href="<%= request.getContextPath() %>/cocheras-oficina" class="btn btn-outline-secondary btn-sm">
                        <i class="bi bi-building me-1"></i>Volver a Cocheras
                    </a>
                <% } else { %>
                    <a href="<%= request.getContextPath() %>/panel-encargado" class="btn btn-outline-secondary btn-sm">
                        <i class="bi bi-arrow-left-circle me-1"></i>Volver a Mi Puesto
                    </a>
                <% } %>
            </div>
        </div>

        <% if (Boolean.TRUE.equals(sinCocheras) || cocheraActual == null) { %>
            <div class="card border-0 shadow-sm rounded-4 text-center p-5">
                <i class="bi bi-building-exclamation text-warning" style="font-size: 3.5rem;"></i>
                <h4 class="fw-bold text-dark mt-3">Sin Cocheras Activas Disponibles</h4>
                <p class="text-muted mb-0">
                    No tenés cocheras activas asignadas o registradas para configurar cupos en este momento.
                </p>
            </div>
        <% } else { %>

            <!-- Selector de cochera -->
            <div class="card border-0 shadow-sm rounded-4 mb-4 border-start border-4 border-primary">
                <div class="card-body p-4 d-flex flex-wrap justify-content-between align-items-center gap-3">
                    <div>
                        <span class="badge bg-primary mb-1">Cochera Seleccionada</span>
                        <h4 class="fw-bold text-dark mb-0">
                            <%= escaparHTML(cocheraActual.getNombre()) %>
                            <small class="text-muted fs-6 fw-normal ms-2">
                                <i class="bi bi-geo-alt-fill text-danger"></i> <%= escaparHTML(cocheraActual.getDireccion()) %>
                            </small>
                        </h4>
                    </div>

                    <% if (cocherasAutorizadas != null && cocherasAutorizadas.size() > 1) { %>
                        <form action="<%= request.getContextPath() %>/cupos-cochera-encargado" method="GET" class="m-0">
                            <label class="form-label small text-muted fw-bold mb-1">Cambiar Cochera</label>
                            <select name="idCochera" class="form-select form-select-sm fw-semibold border-primary" onchange="this.form.submit()">
                                <% for (Cochera c : cocherasAutorizadas) { %>
                                    <option value="<%= c.getCodigo() %>" <%= c.getCodigo().equals(cocheraActual.getCodigo()) ? "selected" : "" %>>
                                        #<%= c.getCodigo() %> - <%= escaparHTML(c.getNombre()) %>
                                    </option>
                                <% } %>
                            </select>
                        </form>
                    <% } %>
                </div>
            </div>

            <div class="row g-4">
                <!-- Columna resumen de capacidad -->
                <div class="col-lg-4">
                    <div class="card border-0 shadow-sm rounded-4 h-100">
                        <div class="card-header bg-dark text-white py-3 rounded-top-4">
                            <h5 class="mb-0 fw-bold">
                                <i class="bi bi-speedometer2 me-2 text-info"></i>Capacidad de la Cochera
                            </h5>
                        </div>
                        <div class="card-body p-4">
                            <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom">
                                <span class="text-muted fw-semibold">Lugares físicos activos</span>
                                <span class="badge bg-primary fs-6 px-3 py-2" id="badgeLugaresActivos"><%= lugaresActivos %></span>
                            </div>

                            <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom">
                                <div>
                                    <span class="text-muted fw-semibold d-block">Cupo mensualistas</span>
                                    <small class="text-muted">Boxes asignados hoy: <strong><%= lugaresMensualistas %></strong></small>
                                </div>
                                <span class="badge fs-6 px-3 py-2 text-white" style="background-color:#7e22ce;" id="badgeCupoMensualistas"><%= cupoMensualistas %></span>
                            </div>

                            <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom">
                                <span class="text-muted fw-semibold">Cupos eventuales</span>
                                <span class="badge bg-info text-dark fs-6 px-3 py-2" id="badgeTotalEventuales"><%= totalAsignado %></span>
                            </div>

                            <div class="d-flex justify-content-between align-items-center mb-3 pb-2 border-bottom">
                                <span class="text-muted fw-semibold">Total asignado</span>
                                <span class="badge bg-success fs-6 px-3 py-2" id="badgeTotalAsignado"><%= totalAsignado + cupoMensualistas %></span>
                            </div>

                            <div class="d-flex justify-content-between align-items-center mb-3">
                                <span class="text-muted fw-semibold">Sin asignar</span>
                                <span class="badge bg-secondary fs-6 px-3 py-2" id="badgeRestante"><%= Math.max(0L, lugaresActivos - (totalAsignado + cupoMensualistas)) %></span>
                            </div>

                            <div class="progress mb-3" style="height: 12px;">
                                <div id="barraCapacidad" class="progress-bar bg-success" role="progressbar" style="width: 0%;"></div>
                            </div>

                            <div id="alertaCapacidad" class="alert alert-info py-2 px-3 small mb-0 border-0">
                                <i class="bi bi-info-circle me-1"></i>
                                Ingresá <strong>0</strong> en una modalidad para deshabilitarla en esta cochera.
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Columna formulario de cupos -->
                <div class="col-lg-8">
                    <div class="card border-0 shadow-sm rounded-4">
                        <div class="card-header bg-white py-3 border-bottom">
                            <h5 class="mb-0 fw-bold text-dark">
                                <i class="bi bi-clock-history me-2 text-primary"></i>Distribución de Cupos por Modalidad
                            </h5>
                        </div>
                        <div class="card-body p-4">
                            <% if (listaCupos == null || listaCupos.isEmpty()) { %>
                                <div class="alert alert-warning mb-0">
                                    <i class="bi bi-exclamation-triangle me-1"></i>
                                    Todavía no existen Tipos de Estadía cargados en el sistema.
                                </div>
                            <% } else { %>
                                <form action="<%= request.getContextPath() %>/cupos-cochera-encargado" method="POST" id="formCupos">
                                    <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                    <input type="hidden" name="codigoCochera" value="<%= cocheraActual.getCodigo() %>">

                                    <div class="table-responsive">
                                        <table class="table table-hover align-middle mb-4">
                                            <thead class="table-light">
                                                <tr>
                                                    <th>ID</th>
                                                    <th>Tipo de Estadía</th>
                                                    <th>Estado en Cochera</th>
                                                    <th style="width: 190px;">Cupo Habilitado</th>
                                                </tr>
                                            </thead>
                                            <tbody>
                                                <% for (CupoCocheraDTO dto : listaCupos) { %>
                                                    <tr>
                                                        <td class="fw-bold text-primary">#<%= dto.getNumeroTipoEstadia() %></td>
                                                        <td class="fw-semibold"><%= escaparHTML(dto.getDescripcionTipoEstadia()) %></td>
                                                        <td>
                                                            <span class="badge estado-modalidad <%= dto.getCupo() > 0 ? "bg-success" : "bg-secondary" %>"
                                                                  data-tipo="<%= dto.getNumeroTipoEstadia() %>">
                                                                <%= dto.getCupo() > 0 ? "Habilitada" : "Deshabilitada" %>
                                                            </span>
                                                        </td>
                                                        <td>
                                                            <input type="hidden" name="idTipoEstadia" value="<%= dto.getNumeroTipoEstadia() %>">
                                                            <input type="number"
                                                                   class="form-control input-cupo fw-bold"
                                                                   name="cupo"
                                                                   min="0"
                                                                   max="<%= lugaresActivos %>"
                                                                   value="<%= dto.getCupo() %>"
                                                                   data-tipo="<%= dto.getNumeroTipoEstadia() %>"
                                                                   required>
                                                        </td>
                                                    </tr>
                                                <% } %>
                                                    <tr style="background-color:#f3e8ff;">
                                                        <td class="fw-bold" style="color:#6b21a8;"><i class="bi bi-star-fill"></i></td>
                                                        <td class="fw-bold" style="color:#581c87;">
                                                            Mensualistas (Box Fijo Garantizado)
                                                            <div class="small fw-normal text-muted">
                                                                Boxes actualmente asignados: <strong><%= lugaresMensualistas %></strong> (mínimo permitido)
                                                            </div>
                                                        </td>
                                                        <td>
                                                            <span id="badgeEstadoMensualistas" class="badge <%= cupoMensualistas > 0 ? "text-white" : "bg-secondary" %>"
                                                                  style="<%= cupoMensualistas > 0 ? "background-color:#7e22ce;" : "" %>">
                                                                <%= cupoMensualistas > 0 ? "Habilitado (" + lugaresMensualistas + " usados)" : "Deshabilitado" %>
                                                            </span>
                                                        </td>
                                                        <td>
                                                            <input type="number"
                                                                   id="inputCupoMensualistas"
                                                                   class="form-control fw-bold border-2"
                                                                   style="border-color:#7e22ce;"
                                                                   name="cupoMensualistas"
                                                                   min="<%= lugaresMensualistas %>"
                                                                   max="<%= lugaresActivos %>"
                                                                   value="<%= cupoMensualistas %>"
                                                                   required>
                                                        </td>
                                                    </tr>
                                            </tbody>
                                        </table>
                                    </div>

                                    <div class="d-flex justify-content-end">
                                        <button type="submit" class="btn btn-primary fw-bold px-4 py-2" id="btnGuardarCupos">
                                            <i class="bi bi-save me-2"></i>Guardar Configuración de Cupos
                                        </button>
                                    </div>
                                </form>
                            <% } %>
                        </div>
                    </div>
                </div>
            </div>
        <% } %>
    </div>

    <div id="mensajeError" data-mensaje="<%= escaparHTML(error) %>" style="display:none;"></div>
    <div id="mensajeExito" data-mensaje="<%= escaparHTML(exito) %>" style="display:none;"></div>

    <script>
        const lugaresActivos = <%= lugaresActivos %>;
        const boxesMensualistasAsignados = <%= lugaresMensualistas %>;
        const inputsCupo = document.querySelectorAll('.input-cupo');
        const inputCupoMensualistas = document.getElementById('inputCupoMensualistas');
        const badgeCupoMensual = document.getElementById('badgeCupoMensualistas');
        const badgeTotalEventuales = document.getElementById('badgeTotalEventuales');
        const badgeEstadoMensual = document.getElementById('badgeEstadoMensualistas');
        const badgeTotal = document.getElementById('badgeTotalAsignado');
        const badgeRestante = document.getElementById('badgeRestante');
        const barra = document.getElementById('barraCapacidad');
        const alerta = document.getElementById('alertaCapacidad');
        const btnGuardar = document.getElementById('btnGuardarCupos');

        function recalcularCapacidad() {
            if (!badgeTotal) return;

            let sumaEventuales = 0;
            let hayNegativo = false;

            inputsCupo.forEach(input => {
                const val = parseInt(input.value, 10);
                const tipo = input.dataset.tipo;
                const badgeEstado = document.querySelector('.estado-modalidad[data-tipo="' + tipo + '"]');

                if (isNaN(val) || val < 0) {
                    hayNegativo = true;
                } else {
                    sumaEventuales += val;
                }

                if (badgeEstado) {
                    if (!isNaN(val) && val > 0) {
                        badgeEstado.className = 'badge estado-modalidad bg-success';
                        badgeEstado.textContent = 'Habilitada';
                    } else {
                        badgeEstado.className = 'badge estado-modalidad bg-secondary';
                        badgeEstado.textContent = 'Deshabilitada';
                    }
                }
            });

            const cupoMensual = inputCupoMensualistas ? parseInt(inputCupoMensualistas.value, 10) : 0;
            const cupoMensualValido = !isNaN(cupoMensual) && cupoMensual >= 0;
            const cupoMensualSeguro = cupoMensualValido ? cupoMensual : 0;
            const mensualBajoMinimo = !cupoMensualValido || cupoMensual < boxesMensualistasAsignados;

            if (badgeCupoMensual) badgeCupoMensual.textContent = cupoMensualSeguro;
            if (badgeTotalEventuales) badgeTotalEventuales.textContent = sumaEventuales;
            if (badgeEstadoMensual) {
                if (cupoMensualSeguro > 0) {
                    badgeEstadoMensual.className = 'badge text-white';
                    badgeEstadoMensual.style.backgroundColor = '#7e22ce';
                    badgeEstadoMensual.textContent = 'Habilitado (' + boxesMensualistasAsignados + ' usados)';
                } else {
                    badgeEstadoMensual.className = 'badge bg-secondary';
                    badgeEstadoMensual.style.backgroundColor = '';
                    badgeEstadoMensual.textContent = 'Deshabilitado';
                }
            }

            const sumaTotal = sumaEventuales + cupoMensualSeguro;
            badgeTotal.textContent = sumaTotal;
            const restante = lugaresActivos - sumaTotal;
            badgeRestante.textContent = restante;

            const porcentaje = lugaresActivos > 0 ? Math.min(100, Math.round((sumaTotal / lugaresActivos) * 100)) : (sumaTotal > 0 ? 100 : 0);
            barra.style.width = porcentaje + '%';

            if (mensualBajoMinimo) {
                badgeTotal.className = 'badge bg-danger fs-6 px-3 py-2';
                barra.className = 'progress-bar bg-danger';
                alerta.className = 'alert alert-danger py-2 px-3 small mb-0 border-0 fw-semibold';
                alerta.innerHTML = '<i class="bi bi-exclamation-octagon-fill me-1"></i>El cupo de mensualistas no puede ser menor a los boxes ya asignados (' + boxesMensualistasAsignados + ').';
                if (btnGuardar) btnGuardar.disabled = true;
            } else if (hayNegativo || sumaTotal > lugaresActivos) {
                badgeTotal.className = 'badge bg-danger fs-6 px-3 py-2';
                badgeRestante.className = 'badge bg-danger fs-6 px-3 py-2';
                barra.className = 'progress-bar bg-danger';
                alerta.className = 'alert alert-danger py-2 px-3 small mb-0 border-0 fw-semibold';
                alerta.innerHTML = '<i class="bi bi-exclamation-octagon-fill me-1"></i>La suma de cupos eventuales (' + sumaEventuales + ') + mensualistas (' + cupoMensualSeguro + ') = ' + sumaTotal + ' supera los lugares físicos activos (' + lugaresActivos + ').';
                if (btnGuardar) btnGuardar.disabled = true;
            } else {
                badgeTotal.className = 'badge bg-success fs-6 px-3 py-2';
                badgeRestante.className = 'badge bg-secondary fs-6 px-3 py-2';
                barra.className = 'progress-bar bg-success';
                alerta.className = 'alert alert-info py-2 px-3 small mb-0 border-0';
                alerta.innerHTML = '<i class="bi bi-info-circle me-1"></i>Ingresá <strong>0</strong> en una modalidad para deshabilitarla en esta cochera.';
                if (btnGuardar) btnGuardar.disabled = false;
            }
        }

        inputsCupo.forEach(input => input.addEventListener('input', recalcularCapacidad));
        if (inputCupoMensualistas) inputCupoMensualistas.addEventListener('input', recalcularCapacidad);
        recalcularCapacidad();

        const msgError = document.getElementById('mensajeError').dataset.mensaje;
        const msgExito = document.getElementById('mensajeExito').dataset.mensaje;

        if (msgError) {
            Swal.fire({ icon: 'error', title: 'Error de validación', text: msgError, confirmButtonColor: '#d33' });
        }
        if (msgExito) {
            Swal.fire({ icon: 'success', title: '¡Configuración Guardada!', text: msgExito, confirmButtonColor: '#198754' });
        }
    </script>
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
