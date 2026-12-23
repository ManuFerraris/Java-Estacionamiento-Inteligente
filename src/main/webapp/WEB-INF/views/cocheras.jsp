
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="estacionamiento.domain.Cochera" %>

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

<!DOCTYPE html>
<html lang="es">

<head>
    <meta charset="UTF-8">
    <title>Gestión de Cocheras</title>

    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.min.css">
    <script src="https://cdn.jsdelivr.net/npm/sweetalert2@11"></script>
    <style>
        #mapaCochera {
            height: 260px;
            width: 100%;
            border-radius: 0.5rem;
            border: 1px solid #dee2e6;
            z-index: 1;
        }
    </style>
</head>

<body class="bg-light">

    <%@ include file="navbar.jsp" %>

    <div class="container mt-5 mb-5">

        <h1 class="mb-4 text-secondary">Administración de Cocheras</h1>

        <div class="row">

            <!-- FORMULARIO -->
            <div class="col-lg-5">

                <div class="card shadow-sm mb-4 border-0">

                    <div class="card-header bg-primary text-white">
                        <h5 class="mb-0" id="tituloFormulario">
                            <i class="bi bi-plus-circle me-2"></i>
                            Registrar Nueva Cochera
                        </h5>
                    </div>

                    <div class="card-body">

                        <form action="<%= request.getContextPath() %>/cocheras-oficina"
                              method="POST" id="formCochera">

                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                            <input type="hidden" name="accion" id="accionForm" value="crear">
                            <input type="hidden" name="codigo" id="codigoCochera">

                            <div class="mb-3">
                                <label for="nombre" class="form-label text-muted fw-bold">
                                    Nombre de la Cochera
                                </label>
                                <input type="text" class="form-control"
                                       id="nombre" name="nombre"
                                       placeholder="Ej. Estacionamiento Centro"
                                       maxlength="50" required>
                            </div>

                            <div class="mb-3">
                                <label for="descripcion" class="form-label text-muted fw-bold">
                                    Descripción
                                </label>
                                <input type="text" class="form-control"
                                       id="descripcion" name="descripcion"
                                       placeholder="Ej. Abierto 24hs, solo autos"
                                       maxlength="255" required>
                            </div>

                            <div class="mb-3">
                                <label for="direccion" class="form-label text-muted fw-bold">
                                    Dirección
                                </label>
                                <div class="input-group">
                                    <input type="text" class="form-control"
                                           id="direccion" name="direccion"
                                           placeholder="Ej. Sarmiento 1553"
                                           maxlength="50" required>
                                    <button type="button"
                                            class="btn btn-outline-primary"
                                            id="btnBuscarDireccion"
                                            title="Ubicar dirección en el mapa">
                                        <i class="bi bi-geo-alt me-1"></i>
                                        Buscar en mapa
                                    </button>
                                </div>
                                <div id="estadoGeocoding" class="form-text mt-1"></div>
                            </div>

                            <!-- UBICACIÓN EN MAPA (OPCIONAL) -->
                            <div class="mb-3">
                                <div class="d-flex justify-content-between align-items-center mb-1">
                                    <label class="form-label text-muted fw-bold mb-0">
                                        <i class="bi bi-map me-1"></i>Ubicación en el Mapa (opcional)
                                    </label>
                                    <button type="button"
                                            class="btn btn-link btn-sm text-decoration-none p-0 text-secondary"
                                            id="btnLimpiarPin">
                                        <i class="bi bi-x-circle me-1"></i>Limpiar pin
                                    </button>
                                </div>
                                <div id="mapaCochera"></div>
                                <div class="form-text">
                                    Hacé clic en el mapa o arrastrá el marcador para ajustar la ubicación exacta en Rosario.
                                </div>
                            </div>

                            <div class="row g-2 mb-3">
                                <div class="col-6">
                                    <label for="latitud" class="form-label text-muted fw-bold small mb-1">
                                        Latitud
                                    </label>
                                    <input type="number" class="form-control form-control-sm"
                                           id="latitud" name="latitud"
                                           step="any" min="-90" max="90"
                                           placeholder="Ej. -32.94682">
                                </div>
                                <div class="col-6">
                                    <label for="longitud" class="form-label text-muted fw-bold small mb-1">
                                        Longitud
                                    </label>
                                    <input type="number" class="form-control form-control-sm"
                                           id="longitud" name="longitud"
                                           step="any" min="-180" max="180"
                                           placeholder="Ej. -60.63932">
                                </div>
                            </div>

                            <button type="submit" class="btn btn-success w-100 mb-2"
                                    id="btnGuardar">
                                <i class="bi bi-save me-2"></i>
                                Guardar Cochera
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

            <!-- LISTADO -->
            <div class="col-lg-7">

                <div class="card shadow-sm border-0">

                    <div class="card-header bg-white border-bottom">
                        <h5 class="mb-0 text-dark">
                            <i class="bi bi-list-ul me-2"></i>
                            Listado de Cocheras
                        </h5>
                    </div>

                    <div class="card-body p-0">

                        <div class="table-responsive">

                            <table class="table table-striped table-hover mb-0">

                                <thead class="table-light">
                                    <tr>
                                        <th class="ps-3">Código</th>
                                        <th>Nombre</th>
                                        <th>Descripción</th>
                                        <th>Dirección / GPS</th>
                                        <th>Estado</th>
                                        <th class="text-center">Acciones</th>
                                    </tr>
                                </thead>

                                <tbody class="align-middle">

                                    <%
                                        List<Cochera> lista =
                                            (List<Cochera>) request.getAttribute("listaCocheras");

                                        if (lista != null && !lista.isEmpty()) {
                                            for (Cochera cochera : lista) {

                                                boolean inactiva = cochera.getFechaBaja() != null;
                                                boolean tieneGps = cochera.getLatitud() != null && cochera.getLongitud() != null;
                                    %>

                                    <tr>

                                        <td class="ps-3 fw-bold text-secondary">
                                            <%= cochera.getCodigo() %>
                                        </td>

                                        <td class="fw-semibold">
                                            <%= escaparHTML(cochera.getNombre()) %>
                                        </td>

                                        <td>
                                            <%= escaparHTML(cochera.getDescripcion()) %>
                                        </td>

                                        <td>
                                            <div><%= escaparHTML(cochera.getDireccion()) %></div>
                                            <% if (tieneGps) { %>
                                                <small class="text-success fw-semibold">
                                                    <i class="bi bi-geo-alt-fill"></i>
                                                    <%= String.format(java.util.Locale.US, "%.5f, %.5f", cochera.getLatitud(), cochera.getLongitud()) %>
                                                </small>
                                            <% } else { %>
                                                <small class="text-muted">
                                                    <i class="bi bi-geo-alt"></i> Sin GPS
                                                </small>
                                            <% } %>
                                        </td>

                                        <td>
                                            <% if (inactiva) { %>
                                                <span class="badge bg-danger">
                                                    <i class="bi bi-dash-circle me-1"></i>
                                                    Inactiva
                                                </span>
                                            <% } else { %>
                                                <span class="badge bg-success">
                                                    <i class="bi bi-check-circle me-1"></i>
                                                    Activa
                                                </span>
                                            <% } %>
                                        </td>

                                        <td>
                                            <div class="d-flex justify-content-center gap-2">

                                                <% if (!inactiva) { %>

                                                    <% if (usuarioSesion != null && usuarioSesion.getRol() == RolesUsuario.ADMIN) { %>
                                                        <!-- CONFIGURAR CUPOS POR TIPO DE ESTADÍA -->
                                                        <a href="<%= request.getContextPath() %>/cupos-cochera-encargado?idCochera=<%= cochera.getCodigo() %>"
                                                           class="btn btn-outline-primary btn-sm"
                                                           title="Configurar Cupos por Tipo de Estadía">
                                                            <i class="bi bi-sliders"></i>
                                                        </a>
                                                    <% } %>

                                                    <!-- EDITAR -->
                                                    <button type="button"
                                                            class="btn btn-warning btn-sm text-dark btn-editar"
                                                            title="Editar Cochera"
                                                            data-codigo="<%= cochera.getCodigo() %>"
                                                            data-nombre="<%= escaparHTML(cochera.getNombre()) %>"
                                                            data-descripcion="<%= escaparHTML(cochera.getDescripcion()) %>"
                                                            data-direccion="<%= escaparHTML(cochera.getDireccion()) %>"
                                                            data-latitud="<%= cochera.getLatitud() != null ? escaparHTML(cochera.getLatitud()) : "" %>"
                                                            data-longitud="<%= cochera.getLongitud() != null ? escaparHTML(cochera.getLongitud()) : "" %>">

                                                        <i class="bi bi-pencil-square"></i>
                                                    </button>

                                                    <!-- BAJA LÓGICA -->
                                                    <form action="<%= request.getContextPath() %>/cocheras-oficina"
                                                          method="POST" class="m-0">

                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                        <input type="hidden" name="accion" value="bajaLogica">
                                                        <input type="hidden" name="codigo"
                                                               value="<%= cochera.getCodigo() %>">

                                                        <button type="submit"
                                                                class="btn btn-outline-danger btn-sm"
                                                                title="Dar de Baja"
                                                                onclick="return confirm('¿Seguro que deseas dar de baja esta cochera?');">

                                                            <i class="bi bi-ban"></i>
                                                        </button>

                                                    </form>

                                                <% } else { %>

                                                    <!-- REACTIVAR -->
                                                    <form action="<%= request.getContextPath() %>/cocheras-oficina"
                                                          method="POST" class="m-0">

                                                        <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                                        <input type="hidden" name="accion" value="altaLogica">
                                                        <input type="hidden" name="codigo"
                                                               value="<%= cochera.getCodigo() %>">

                                                        <button type="submit"
                                                                class="btn btn-outline-success btn-sm"
                                                                title="Reactivar Cochera"
                                                                onclick="return confirm('¿Deseas reactivar esta cochera?');">

                                                            <i class="bi bi-arrow-counterclockwise"></i>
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
                                            No hay cocheras registradas en el sistema.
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

    <%
        String error = (String) request.getAttribute("error");
        String exito = (String) request.getAttribute("exito");
    %>
    <div id="flashCocheras" class="d-none"
         data-error="<%= HtmlEscapeUtil.escapeHtml(error) %>"
         data-exito="<%= HtmlEscapeUtil.escapeHtml(exito) %>"></div>

    <script src="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.min.js"></script>
    <script>
        var ROSARIO_LAT = -32.9468;
        var ROSARIO_LNG = -60.6393;
        var ROSARIO_ZOOM = 13;
        var ROSARIO_VIEWBOX = "-60.79,-32.86,-60.61,-33.04";

        var inputLat = document.getElementById("latitud");
        var inputLng = document.getElementById("longitud");
        var inputDireccion = document.getElementById("direccion");
        var estadoGeocoding = document.getElementById("estadoGeocoding");
        var btnBuscarDireccion = document.getElementById("btnBuscarDireccion");
        var btnLimpiarPin = document.getElementById("btnLimpiarPin");

        // Inicialización de Leaflet centrado en Rosario
        var mapa = L.map("mapaCochera").setView([ROSARIO_LAT, ROSARIO_LNG], ROSARIO_ZOOM);
        L.tileLayer("https://tile.openstreetmap.org/{z}/{x}/{y}.png", {
            maxZoom: 19,
            attribution: "&copy; OpenStreetMap"
        }).addTo(mapa);

        var marcador = null;

        function mostrarEstadoGeocoding(texto, tipoClase) {
            estadoGeocoding.textContent = texto || "";
            estadoGeocoding.className = "form-text mt-1 " + (tipoClase || "text-muted");
        }

        function parsearNumeroInput(val) {
            if (val === null || val === undefined) return NaN;
            var str = String(val).trim().replace(",", ".");
            if (!str) return NaN;
            return Number(str);
        }

        function esCoordValida(lat, lng) {
            return Number.isFinite(lat) && Number.isFinite(lng)
                && lat >= -90 && lat <= 90
                && lng >= -180 && lng <= 180;
        }

        function fijarMarcador(lat, lng, centrar, actualizarInputs) {
            if (!esCoordValida(lat, lng)) return;

            if (!marcador) {
                marcador = L.marker([lat, lng], { draggable: true }).addTo(mapa);
                marcador.on("dragend", function(ev) {
                    var pos = ev.target.getLatLng();
                    inputLat.value = pos.lat.toFixed(7);
                    inputLng.value = pos.lng.toFixed(7);
                });
            } else {
                marcador.setLatLng([lat, lng]);
            }

            if (actualizarInputs) {
                inputLat.value = lat.toFixed(7);
                inputLng.value = lng.toFixed(7);
            }
            if (centrar) {
                mapa.setView([lat, lng], Math.max(mapa.getZoom(), 16));
            }
        }

        function limpiarMarcador(centrarRosario) {
            if (marcador) {
                mapa.removeLayer(marcador);
                marcador = null;
            }
            inputLat.value = "";
            inputLng.value = "";
            mostrarEstadoGeocoding("", "text-muted");
            if (centrarRosario) {
                mapa.setView([ROSARIO_LAT, ROSARIO_LNG], ROSARIO_ZOOM);
            }
        }

        // Clic en el mapa fija o mueve el marcador
        mapa.on("click", function(e) {
            fijarMarcador(e.latlng.lat, e.latlng.lng, false, true);
        });

        // Edición manual en inputs mueve el marcador automáticamente
        function sincronizarDesdeInputs() {
            var latStr = inputLat.value.trim();
            var lngStr = inputLng.value.trim();
            if (!latStr && !lngStr) {
                if (marcador) {
                    mapa.removeLayer(marcador);
                    marcador = null;
                }
                return;
            }
            var lat = parsearNumeroInput(latStr);
            var lng = parsearNumeroInput(lngStr);
            if (esCoordValida(lat, lng)) {
                fijarMarcador(lat, lng, true, false);
            }
        }

        inputLat.addEventListener("change", sincronizarDesdeInputs);
        inputLng.addEventListener("change", sincronizarDesdeInputs);
        inputLat.addEventListener("input", sincronizarDesdeInputs);
        inputLng.addEventListener("input", sincronizarDesdeInputs);

        btnLimpiarPin.addEventListener("click", function() {
            limpiarMarcador(true);
        });

        function normalizarDireccionRosario(texto) {
            var s = String(texto || "").trim();
            s = s.replace(/\bal\s+(\d{1,5})\b/gi, "$1");
            s = s.replace(/\bavda\.?\s+/gi, "Avenida ");
            s = s.replace(/\bav\.?\s+/gi, "Avenida ");
            s = s.replace(/\bblvd\.?\s+/gi, "Boulevard ");
            s = s.replace(/\bbv\.?\s+/gi, "Boulevard ");
            s = s.replace(/\bgral\.?\s+/gi, "General ");
            s = s.replace(/\bpte\.?\s+/gi, "Presidente ");
            return s.replace(/\s+/g, " ").trim();
        }

        async function buscarEnGeoref(dirNorm) {
            var url = "https://apis.datos.gob.ar/georef/api/direcciones?direccion="
                + encodeURIComponent(dirNorm)
                + "&provincia=Santa%20Fe&departamento=Rosario&max=1";
            var res = await fetch(url, { headers: { "Accept": "application/json" } });
            if (!res.ok) return null;
            var data = await res.json();
            if (data && Array.isArray(data.direcciones) && data.direcciones.length > 0) {
                var item = data.direcciones[0];
                if (item.ubicacion && Number.isFinite(item.ubicacion.lat) && Number.isFinite(item.ubicacion.lon)) {
                    return {
                        lat: item.ubicacion.lat,
                        lng: item.ubicacion.lon,
                        label: item.nomenclatura || dirNorm
                    };
                }
            }
            return null;
        }

        async function buscarEnNominatim(dirNorm) {
            var q = dirNorm.toLowerCase().indexOf("rosario") >= 0
                ? dirNorm
                : (dirNorm + ", Rosario, Santa Fe, Argentina");
            var url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=ar&viewbox="
                + encodeURIComponent(ROSARIO_VIEWBOX)
                + "&bounded=1&q=" + encodeURIComponent(q);
            var res = await fetch(url, { headers: { "Accept": "application/json" } });
            if (!res.ok) return null;
            var data = await res.json();
            if (Array.isArray(data) && data.length > 0) {
                var lat = parseFloat(data[0].lat);
                var lng = parseFloat(data[0].lon);
                if (esCoordValida(lat, lng)) {
                    return {
                        lat: lat,
                        lng: lng,
                        label: data[0].display_name || dirNorm
                    };
                }
            }
            return null;
        }

        btnBuscarDireccion.addEventListener("click", async function() {
            var raw = inputDireccion.value.trim();
            if (!raw) {
                mostrarEstadoGeocoding("Ingresá una dirección antes de buscar en el mapa.", "text-warning fw-semibold");
                inputDireccion.focus();
                return;
            }
            var dirNorm = normalizarDireccionRosario(raw);
            btnBuscarDireccion.disabled = true;
            mostrarEstadoGeocoding("Buscando \"" + dirNorm + "\" en Rosario...", "text-primary");
            try {
                var resultado = null;
                try {
                    resultado = await buscarEnGeoref(dirNorm);
                } catch (e) {
                    resultado = null;
                }
                if (!resultado) {
                    try {
                        resultado = await buscarEnNominatim(dirNorm);
                    } catch (e) {
                        resultado = null;
                    }
                }

                if (resultado) {
                    fijarMarcador(resultado.lat, resultado.lng, true, true);
                    mostrarEstadoGeocoding("Ubicado: " + resultado.label + " (podés arrastrar el pin para ajustar).", "text-success fw-semibold");
                } else {
                    mostrarEstadoGeocoding("No se encontró \"" + raw + "\" en Rosario. Hacé clic en el mapa para fijar el pin manualmente.", "text-warning fw-semibold");
                }
            } finally {
                btnBuscarDireccion.disabled = false;
            }
        });

        // Cargar datos para editar
        document.querySelectorAll(".btn-editar").forEach(function(boton) {

            boton.addEventListener("click", function() {

                document.getElementById("nombre").value =
                    this.dataset.nombre;

                document.getElementById("descripcion").value =
                    this.dataset.descripcion;

                document.getElementById("direccion").value =
                    this.dataset.direccion;

                document.getElementById("codigoCochera").value =
                    this.dataset.codigo;

                var latData = parsearNumeroInput(this.dataset.latitud);
                var lngData = parsearNumeroInput(this.dataset.longitud);
                if (esCoordValida(latData, lngData)) {
                    fijarMarcador(latData, lngData, true, true);
                    mostrarEstadoGeocoding("Coordenadas actuales cargadas en el mapa.", "text-muted");
                } else {
                    limpiarMarcador(true);
                }

                document.getElementById("accionForm").value = "editar";

                document.getElementById("tituloFormulario").innerHTML =
                    '<i class="bi bi-pencil-square me-2"></i>Editar Cochera';

                var btn = document.getElementById("btnGuardar");

                btn.innerHTML =
                    '<i class="bi bi-arrow-clockwise me-2"></i>Actualizar Cochera';

                btn.className =
                    "btn btn-warning w-100 mb-2 fw-bold text-dark";

                document.getElementById("btnCancelar").classList.remove("d-none");

                window.scrollTo({
                    top: 0,
                    behavior: "smooth"
                });

            });

        });

        // Cancelar edición
        function cancelarEdicion() {

            document.getElementById("formCochera").reset();

            document.getElementById("codigoCochera").value = "";
            document.getElementById("accionForm").value = "crear";

            limpiarMarcador(true);

            document.getElementById("tituloFormulario").innerHTML =
                '<i class="bi bi-plus-circle me-2"></i>Registrar Nueva Cochera';

            var btn = document.getElementById("btnGuardar");

            btn.innerHTML =
                '<i class="bi bi-save me-2"></i>Guardar Cochera';

            btn.className = "btn btn-success w-100 mb-2";

            document.getElementById("btnCancelar").classList.add("d-none");
        }

        (function() {
            var flash = document.getElementById("flashCocheras");
            if (!flash) return;
            if (flash.dataset.error) {
                Swal.fire({
                    icon: "error",
                    title: "Hubo un problema",
                    text: flash.dataset.error,
                    confirmButtonColor: "#d33"
                });
            }
            if (flash.dataset.exito) {
                Swal.fire({
                    icon: "success",
                    title: "¡Operación Exitosa!",
                    text: flash.dataset.exito,
                    confirmButtonColor: "#198754"
                });
            }
        })();

    </script>
	<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>
