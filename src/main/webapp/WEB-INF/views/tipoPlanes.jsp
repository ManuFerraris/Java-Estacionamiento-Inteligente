
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="estacionamiento.domain.TipoPlan" %>

<%!
    // Escapa valores para utilizarlos de forma segura en atributos HTML.
    private String escaparAtributo(String valor) {
        if (valor == null) return "";
        return valor
            .replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
            .replace("<", "&lt;")
            .replace(">", "&gt;");
    }
%>

<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <title>Gestión de Tipos de Plan</title>

    <!-- CSS Bootstrap -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">

    <!-- Bootstrap Icons -->
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">

    <!-- SweetAlert2 -->
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
</head>

<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container mt-5">
        <h1 class="mb-4 text-secondary">Administración de Tipos de Plan</h1>

        <div class="row">

            <!-- COLUMNA IZQUIERDA: Formulario de Alta/Edición -->
            <div class="col-md-4">
                <div class="card shadow-sm mb-4 border-0">

                    <div class="card-header bg-primary text-white">
                        <h5 class="mb-0" id="tituloFormulario">
                            <i class="bi bi-tag-fill me-2"></i>Registrar Nuevo Plan
                        </h5>
                    </div>

                    <div class="card-body">
                        <form action="<%= request.getContextPath() %>/tipoPlanes-oficina"
                              method="POST"
                              id="formTipoPlan">

                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                            <input type="hidden" name="accion" id="accionForm" value="crear">
                            <input type="hidden" name="codigo" id="codigoTipoPlan" value="">

                            <div class="mb-3">
                                <label for="nombre" class="form-label text-muted fw-bold">
                                    Nombre del Plan
                                </label>

                                <input type="text"
                                       class="form-control"
                                       id="nombre"
                                       name="nombre"
                                       placeholder="Ej. Básico, De Lujo"
                                       required>
                            </div>

                            <div class="mb-3">
                                <label for="detalle" class="form-label text-muted fw-bold">
                                    Detalle / Descripción
                                </label>

                                <textarea class="form-control"
                                          id="detalle"
                                          name="detalle"
                                          rows="3"
                                          placeholder="Ej. Cubre estadía por hora con descuento y cancelación flexible..."
                                          required></textarea>
                            </div>

                            <div class="row g-2 mb-3">
                                <div class="col-6">
                                    <label for="porcentajeDescuento" class="form-label text-muted fw-bold small">
                                        Descuento (%)
                                    </label>
                                    <input type="number"
                                           class="form-control"
                                           id="porcentajeDescuento"
                                           name="porcentajeDescuento"
                                           min="0"
                                           max="100"
                                           value="0"
                                           required>
                                </div>
                                <div class="col-6">
                                    <label for="diasAnticipacionMax" class="form-label text-muted fw-bold small">
                                        Anticipación (días)
                                    </label>
                                    <input type="number"
                                           class="form-control"
                                           id="diasAnticipacionMax"
                                           name="diasAnticipacionMax"
                                           min="1"
                                           max="365"
                                           value="7"
                                           required>
                                </div>
                            </div>

                            <div class="form-check form-switch mb-2">
                                <input class="form-check-input"
                                       type="checkbox"
                                       id="reembolsoCancelacion24h"
                                       name="reembolsoCancelacion24h"
                                       value="true"
                                       checked>
                                <label class="form-check-label small text-muted fw-semibold" for="reembolsoCancelacion24h">
                                    Seña reembolsable cancelando con +24 hs
                                </label>
                            </div>

                            <div class="form-check form-switch mb-3">
                                <input class="form-check-input"
                                       type="checkbox"
                                       id="incluyeBoxMensual"
                                       name="incluyeBoxMensual"
                                       value="true">
                                <label class="form-check-label small text-muted fw-semibold" for="incluyeBoxMensual">
                                    Incluye box fijo mensual garantizado (Mensualista)
                                </label>
                            </div>

                            <button type="submit"
                                    class="btn btn-success w-100 mb-2 mt-2"
                                    id="btnGuardar">
                                <i class="bi bi-save me-2"></i>Guardar Plan
                            </button>

                            <button type="button"
                                    class="btn btn-secondary w-100 d-none"
                                    id="btnCancelar"
                                    onclick="cancelarEdicion()">
                                <i class="bi bi-x-circle me-2"></i>Cancelar Edición
                            </button>

                        </form>
                    </div>
                </div>
            </div>

            <!-- COLUMNA DERECHA: Tabla con el listado -->
            <div class="col-md-8">
                <div class="card shadow-sm border-0">

                    <div class="card-header bg-white border-bottom">
                        <h5 class="mb-0 text-dark">
                            <i class="bi bi-tags-fill me-2"></i>Listado de Planes
                        </h5>
                    </div>

                    <div class="card-body p-0 table-responsive">
                        <table class="table table-striped table-hover mb-0">

                            <thead class="table-light">
                                <tr>
                                    <th class="ps-3">Código</th>
                                    <th>Nombre</th>
                                    <th>Detalle</th>
                                    <th>Reglas de Reserva</th>
                                    <th>Estado</th>
                                    <th class="text-center">Acciones</th>
                                </tr>
                            </thead>

                            <tbody class="align-middle">

                                <%
                                    List<TipoPlan> lista =
                                        (List<TipoPlan>) request.getAttribute("listaTiposPlan");

                                    if (lista != null && !lista.isEmpty()) {
                                        for (TipoPlan plan : lista) {
                                %>

                                    <tr>
                                        <td class="ps-3 fw-bold text-secondary">
                                            <%= plan.getCodigo() %>
                                        </td>

                                        <td class="fw-semibold text-primary">
                                            <%= HtmlEscapeUtil.escapeHtml(plan.getNombre()) %>
                                        </td>

                                        <td>
                                            <span title="<%= HtmlEscapeUtil.escapeHtml(plan.getDetalle()) %>">
                                                <%= HtmlEscapeUtil.escapeHtml(plan.getDetalle() != null && plan.getDetalle().length() > 50
                                                    ? plan.getDetalle().substring(0, 47) + "..."
                                                    : (plan.getDetalle() != null ? plan.getDetalle() : "-")) %>
                                            </span>
                                        </td>

                                        <%
                                            int descPlan = plan.getPorcentajeDescuento() != null ? plan.getPorcentajeDescuento() : 0;
                                            int diasPlan = plan.getDiasAnticipacionMax() != null ? plan.getDiasAnticipacionMax() : 7;
                                            boolean reembPlan = plan.getReembolsoCancelacion24h() != null ? plan.getReembolsoCancelacion24h() : true;
                                            boolean boxMensualPlan = plan.isIncluyeBoxMensual();
                                        %>
                                        <td>
                                            <span class="badge bg-primary bg-opacity-10 text-primary border border-primary me-1"><%= descPlan %>% desc.</span>
                                            <span class="badge bg-info bg-opacity-10 text-dark border border-info me-1"><%= diasPlan %> d</span>
                                            <% if (reembPlan) { %>
                                                <span class="badge bg-success bg-opacity-10 text-success border border-success me-1">Reemb. 24h</span>
                                            <% } else { %>
                                                <span class="badge bg-secondary me-1">Sin reemb.</span>
                                            <% } %>
                                            <% if (boxMensualPlan) { %>
                                                <span class="badge text-white" style="background-color:#7e22ce;">Box Mensual</span>
                                            <% } %>
                                        </td>

                                        <td>
                                            <% if (plan.getFechaBaja() != null) { %>
                                                <span class="badge bg-danger">
                                                    <i class="bi bi-dash-circle me-1"></i>Inactivo
                                                </span>
                                            <% } else { %>
                                                <span class="badge bg-success">
                                                    <i class="bi bi-check-circle me-1"></i>Activo
                                                </span>
                                            <% } %>
                                        </td>

                                        <td>
                                            <div class="d-flex justify-content-center gap-2">

                                                <!-- Botón Editar -->
                                                <button type="button"
                                                        class="btn btn-warning btn-sm text-dark btn-editar-plan"
                                                        title="Editar Plan"
                                                        data-codigo="<%= plan.getCodigo() %>"
                                                        data-nombre="<%= escaparAtributo(plan.getNombre()) %>"
                                                        data-detalle="<%= escaparAtributo(plan.getDetalle()) %>"
                                                        data-descuento="<%= descPlan %>"
                                                        data-anticipacion="<%= diasPlan %>"
                                                        data-reembolso="<%= reembPlan %>"
                                                        data-mensual="<%= boxMensualPlan %>">

                                                    <i class="bi bi-pencil-square"></i>
                                                </button>

                                                <% if (plan.getFechaBaja() != null) { %>

                                                    <!-- Botón Alta Lógica -->
                                                    <form action="<%= request.getContextPath() %>/tipoPlanes-oficina"
                                                          method="POST"
                                                          class="m-0">

                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                        <input type="hidden" name="accion" value="altaLogica">
                                                        <input type="hidden" name="codigo" value="<%= plan.getCodigo() %>">

                                                        <button type="submit"
                                                                class="btn btn-outline-success btn-sm"
                                                                title="Reactivar Plan"
                                                                onclick="return confirm('¿Seguro que deseas volver a habilitar este plan?');">

                                                            <i class="bi bi-check-circle"></i>
                                                        </button>
                                                    </form>

                                                <% } else { %>

                                                    <!-- Botón Baja Lógica -->
                                                    <form action="<%= request.getContextPath() %>/tipoPlanes-oficina"
                                                          method="POST"
                                                          class="m-0">

                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                        <input type="hidden" name="accion" value="bajaLogica">
                                                        <input type="hidden" name="codigo" value="<%= plan.getCodigo() %>">

                                                        <button type="submit"
                                                                class="btn btn-outline-danger btn-sm"
                                                                title="Dar de Baja"
                                                                onclick="return confirm('¿Seguro que deseas dar de baja este plan?');">

                                                            <i class="bi bi-ban"></i>
                                                        </button>
                                                    </form>

                                                <% } %>

                                            </div>
                                        </td>
                                    </tr>

                                <%
                                        }
                                    } else {
                                %>

                                    <tr>
                                        <td colspan="6" class="text-center text-muted py-4">
                                            <i class="bi bi-inbox fs-2 d-block mb-2"></i>
                                            No hay tipos de plan registrados.
                                        </td>
                                    </tr>

                                <%
                                    }
                                %>

                            </tbody>
                        </table>
                    </div>
                </div>
            </div>

        </div>
    </div>

    <%
        String error = (String) request.getAttribute("error");
        String exito = (String) request.getAttribute("exito");
    %>

    <script>

        // Cargar los datos del plan seleccionado en el formulario.
        function cargarDatosEdicion(codigo, nombre, detalle, descuento, anticipacion, reembolso, mensual) {

            document.getElementById('codigoTipoPlan').value = codigo;
            document.getElementById('accionForm').value = 'editar';

            document.getElementById('nombre').value = nombre;
            document.getElementById('detalle').value = detalle;
            document.getElementById('porcentajeDescuento').value = descuento;
            document.getElementById('diasAnticipacionMax').value = anticipacion;
            document.getElementById('reembolsoCancelacion24h').checked = (reembolso === 'true' || reembolso === true);
            document.getElementById('incluyeBoxMensual').checked = (mensual === 'true' || mensual === true);

            // Actualizar título.
            document.getElementById('tituloFormulario').innerHTML =
                '<i class="bi bi-pencil-square me-2"></i>Editar Plan';

            // Actualizar botón.
            let btn = document.getElementById('btnGuardar');

            btn.innerHTML =
                '<i class="bi bi-arrow-clockwise me-2"></i>Actualizar Plan';

            btn.className =
                'btn btn-warning w-100 mb-2 mt-2 fw-bold text-dark';

            // Mostrar botón cancelar.
            document.getElementById('btnCancelar').classList.remove('d-none');

            // Llevar al usuario al formulario.
            document.getElementById('formTipoPlan').scrollIntoView({
                behavior: 'smooth',
                block: 'start'
            });
        }


        // Asociar el evento a todos los botones Editar.
        document.querySelectorAll('.btn-editar-plan').forEach(boton => {

            boton.addEventListener('click', function() {

                cargarDatosEdicion(
                    this.dataset.codigo,
                    this.dataset.nombre,
                    this.dataset.detalle,
                    this.dataset.descuento,
                    this.dataset.anticipacion,
                    this.dataset.reembolso,
                    this.dataset.mensual
                );

            });

        });


        // Cancelar edición y volver al modo de alta.
        function cancelarEdicion() {

            document.getElementById('accionForm').value = 'crear';
            document.getElementById('codigoTipoPlan').value = '';

            document.getElementById('nombre').value = '';
            document.getElementById('detalle').value = '';
            document.getElementById('porcentajeDescuento').value = '0';
            document.getElementById('diasAnticipacionMax').value = '7';
            document.getElementById('reembolsoCancelacion24h').checked = true;
            document.getElementById('incluyeBoxMensual').checked = false;

            document.getElementById('tituloFormulario').innerHTML =
                '<i class="bi bi-tag-fill me-2"></i>Registrar Nuevo Plan';

            let btn = document.getElementById('btnGuardar');

            btn.innerHTML =
                '<i class="bi bi-save me-2"></i>Guardar Plan';

            btn.className =
                'btn btn-success w-100 mb-2 mt-2';

            document.getElementById('btnCancelar').classList.add('d-none');
        }

    </script>

    <div id="flashTipoPlanes" class="d-none"
         data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
         data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"></div>

    <script>
        (function() {
            var flash = document.getElementById('flashTipoPlanes');
            if (!flash) return;
            if (flash.dataset.error) {
                Swal.fire({
                    icon: 'error',
                    title: 'Hubo un problema',
                    text: flash.dataset.error,
                    confirmButtonColor: '#d33'
                });
            }
            if (flash.dataset.exito) {
                Swal.fire({
                    icon: 'success',
                    title: '¡Operación Exitosa!',
                    text: flash.dataset.exito,
                    confirmButtonColor: '#198754'
                });
            }
        })();
    </script>
	<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
