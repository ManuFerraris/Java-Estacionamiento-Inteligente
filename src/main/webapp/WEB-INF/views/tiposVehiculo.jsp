<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="estacionamiento.domain.TipoVehiculo" %>

<!DOCTYPE html>
<html lang="es">

<head>
    <meta charset="UTF-8">
    <title>Gestión de Tipos de Vehículo</title>

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css"
          rel="stylesheet">

    <link rel="stylesheet"
          href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">

    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
</head>

<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container mt-5">

        <h1 class="mb-4 text-secondary">
            Administración de Tipos de Vehículo
        </h1>

        <div class="row">

            <!-- COLUMNA IZQUIERDA: Alta / Edición -->
            <div class="col-md-4">

                <div class="card shadow-sm mb-4 border-0">

                    <div class="card-header bg-primary text-white">

                        <h5 class="mb-0" id="tituloFormulario">
                            <i class="bi bi-car-front-fill me-2"></i>
                            Registrar Nuevo Tipo de Vehículo
                        </h5>

                    </div>

                    <div class="card-body">

                        <form action="<%= request.getContextPath() %>/tiposVehiculo-oficina"
                              method="POST"
                              id="formTipoVehiculo">

                            <input type="hidden"
                                   name="_csrf"
                                   value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">

                            <input type="hidden"
                                   name="accion"
                                   id="accionForm"
                                   value="crear">

                            <input type="hidden"
                                   name="numero"
                                   id="numeroTipoVehiculo"
                                   value="">

                            <div class="mb-3">

                                <label for="nombre"
                                       class="form-label text-muted fw-bold">
                                    Nombre del Tipo de Vehículo
                                </label>

                                <input type="text"
                                       class="form-control"
                                       id="nombre"
                                       name="nombre"
                                       placeholder="Ej. Auto, Moto, Camioneta"
                                       required>

                            </div>

                            <button type="submit"
                                    class="btn btn-success w-100 mb-2 mt-2"
                                    id="btnGuardar">

                                <i class="bi bi-save me-2"></i>
                                Guardar Tipo de Vehículo

                            </button>

                            <button type="button"
                                    class="btn btn-secondary w-100 d-none"
                                    id="btnCancelar"
                                    onclick="cancelarEdicion()">

                                <i class="bi bi-x-circle me-2"></i>
                                Cancelar Edición

                            </button>

                        </form>

                    </div>

                </div>

            </div>


            <!-- COLUMNA DERECHA: Listado -->
            <div class="col-md-8">

                <div class="card shadow-sm border-0">

                    <div class="card-header bg-white border-bottom">

                        <h5 class="mb-0 text-dark">
                            <i class="bi bi-car-front-fill me-2"></i>
                            Listado de Tipos de Vehículo
                        </h5>

                    </div>

                    <div class="card-body p-0 table-responsive">

                        <table class="table table-striped table-hover mb-0">

                            <thead class="table-light">

                                <tr>

                                    <th class="ps-3">
                                        Número
                                    </th>

                                    <th>
                                        Nombre
                                    </th>

                                    <th class="text-center">
                                        Acciones
                                    </th>

                                </tr>

                            </thead>

                            <tbody class="align-middle">

                                <%

                                    List<TipoVehiculo> lista =
                                        (List<TipoVehiculo>)
                                        request.getAttribute("listaTiposVehiculo");

                                    if (lista != null && !lista.isEmpty()) {

                                        for (TipoVehiculo tipoVehiculo : lista) {

                                %>

                                <tr>

                                    <td class="ps-3 fw-bold text-secondary">
                                        <%= tipoVehiculo.getNumero() %>
                                    </td>

                                    <td class="fw-semibold text-primary">
                                        <%= HtmlEscapeUtil.escapeHtml(tipoVehiculo.getNombre()) %>
                                    </td>

                                    <td>

                                        <div class="d-flex justify-content-center gap-2">

                                            <!-- Editar -->
                                            <button type="button"
                                                    class="btn btn-warning btn-sm text-dark btn-editar-tv"
                                                    title="Editar Tipo de Vehículo"
                                                    data-numero="<%= tipoVehiculo.getNumero() %>"
                                                    data-nombre="<%= HtmlEscapeUtil.escapeHtml(tipoVehiculo.getNombre()) %>">

                                                <i class="bi bi-pencil-square"></i>

                                            </button>


                                            <!-- Eliminar -->
                                            <form action="<%= request.getContextPath() %>/tiposVehiculo-oficina"
                                                  method="POST"
                                                  class="m-0">

                                                <input type="hidden"
                                                       name="_csrf"
                                                       value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">

                                                <input type="hidden"
                                                       name="accion"
                                                       value="eliminar">

                                                <input type="hidden"
                                                       name="numero"
                                                       value="<%= tipoVehiculo.getNumero() %>">

                                                <button type="submit"
                                                        class="btn btn-outline-danger btn-sm"
                                                        title="Eliminar Tipo de Vehículo"
                                                        onclick="return confirm('¿Seguro que deseas eliminar este tipo de vehículo?');">

                                                    <i class="bi bi-trash"></i>

                                                </button>

                                            </form>

                                        </div>

                                    </td>

                                </tr>

                                <%

                                        }

                                    } else {

                                %>

                                <tr>

                                    <td colspan="3"
                                        class="text-center text-muted py-4">

                                        <i class="bi bi-inbox fs-2 d-block mb-2"></i>

                                        No hay tipos de vehículo registrados.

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


    <div id="flashMensajesTV"
         data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
         data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"
         class="d-none"></div>

    <script>

        function cargarDatosEdicion(numero, nombre) {

            document.getElementById('numeroTipoVehiculo').value = numero;

            document.getElementById('accionForm').value = 'editar';

            document.getElementById('nombre').value = nombre;


            document.getElementById('tituloFormulario').innerHTML =
                '<i class="bi bi-pencil-square me-2"></i>Editar Tipo de Vehículo';


            let btn = document.getElementById('btnGuardar');

            btn.innerHTML =
                '<i class="bi bi-arrow-clockwise me-2"></i>Actualizar Tipo de Vehículo';

            btn.className =
                'btn btn-warning w-100 mb-2 mt-2 fw-bold text-dark';


            document.getElementById('btnCancelar')
                    .classList.remove('d-none');
        }


        function cancelarEdicion() {

            document.getElementById('accionForm').value = 'crear';

            document.getElementById('numeroTipoVehiculo').value = '';

            document.getElementById('nombre').value = '';


            document.getElementById('tituloFormulario').innerHTML =
                '<i class="bi bi-car-front-fill me-2"></i>Registrar Nuevo Tipo de Vehículo';


            let btn = document.getElementById('btnGuardar');

            btn.innerHTML =
                '<i class="bi bi-save me-2"></i>Guardar Tipo de Vehículo';

            btn.className =
                'btn btn-success w-100 mb-2 mt-2';


            document.getElementById('btnCancelar')
                    .classList.add('d-none');
        }


        document.querySelectorAll('.btn-editar-tv').forEach(btn => {
            btn.addEventListener('click', () => {
                cargarDatosEdicion(btn.dataset.numero, btn.dataset.nombre || '');
            });
        });

        const flashTV = document.getElementById('flashMensajesTV');
        if (flashTV && flashTV.dataset.error) {
            Swal.fire({
                icon: 'error',
                title: 'Hubo un problema',
                text: flashTV.dataset.error,
                confirmButtonColor: '#d33'
            });
        }
        if (flashTV && flashTV.dataset.exito) {
            Swal.fire({
                icon: 'success',
                title: '¡Operación Exitosa!',
                text: flashTV.dataset.exito,
                confirmButtonColor: '#198754'
            });
        }

    </script>
	<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>

</html>