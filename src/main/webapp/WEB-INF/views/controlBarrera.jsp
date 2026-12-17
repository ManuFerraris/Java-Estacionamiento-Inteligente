<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="estacionamiento.domain.Cochera" %>
<%@ page import="estacionamiento.domain.Usuario" %>
<%@ page import="estacionamiento.domain.RolesUsuario" %>
<%@ page import="estacionamiento.util.HtmlEscapeUtil" %>
<%@ page import="estacionamiento.util.CsrfTokenUtil" %>
<%
    Usuario uTerminal = (Usuario) session.getAttribute("usuarioLogueado");
    Cochera cocheraTerminal = (Cochera) request.getAttribute("cocheraTerminal");
    List<Cochera> cocherasAutorizadas = (List<Cochera>) request.getAttribute("cocherasAutorizadas");
    String rutaVolver = (uTerminal != null && uTerminal.getRol() == RolesUsuario.ENCARGADO)
                        ? request.getContextPath() + "/panel-encargado"
                        : request.getContextPath() + "/dashboard-oficina";
%>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="csrf-token" content="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
    <title>Tótem Autoservicio Nocturno - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
    <script src="https://cdnjs.cloudflare.com/ajax/libs/qrious/4.0.2/qrious.min.js"></script>
    <style>
        body {
            background: linear-gradient(135deg, #0b192c 0%, #102a4c 60%, #163a66 100%);
            min-height: 100vh;
            font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
        }
        .terminal-card {
            max-width: 680px;
            margin: 4vh auto;
        }
        #lectorQR {
            letter-spacing: 2px;
        }
        #lectorQR:focus {
            box-shadow: 0 0 0 0.25rem rgba(13, 110, 253, 0.25);
            border-color: #0d6efd;
        }
        .form-check-input {
            width: 4em !important;
            height: 2em !important;
            cursor: pointer;
        }
        .modo-activo {
            color: #0d6efd !important;
            font-weight: 800 !important;
        }
        .modo-inactivo {
            color: #adb5bd !important;
            font-weight: 500 !important;
        }
    </style>
</head>
<body class="d-flex flex-column justify-content-center py-3 px-3">

    <div class="container terminal-card">
        <div class="card border-0 shadow-lg rounded-4 overflow-hidden">

            <div class="card-header bg-dark text-white py-4 px-4 position-relative text-center">
                <a href="<%= rutaVolver %>" class="btn btn-outline-light btn-sm position-absolute top-0 start-0 m-3 opacity-75" title="Salir del modo tótem">
                    <i class="bi bi-arrow-left me-1"></i>Panel
                </a>
                <span class="badge rounded-pill bg-info bg-opacity-25 text-info border border-info border-opacity-50 mb-2 px-3 py-1">
                    <i class="bi bi-moon-stars-fill me-1"></i>Guardia Nocturna · Autoservicio 24 hs
                </span>
                <h3 class="mb-1 fw-bold"><i class="bi bi-upc-scan me-2"></i>Control de Accesos</h3>
                <span class="text-white-50 small d-block">Escaneá tu Pase QR (Reserva o Mensualista) o ingresá tu Patente · Cobro digital con Mercado Pago</span>
                <% if (cocheraTerminal != null) { %>
                    <div class="mt-2 d-flex justify-content-center align-items-center gap-2 flex-wrap">
                        <span class="badge bg-primary bg-opacity-75 px-3 py-1">
                            <i class="bi bi-building me-1"></i>Sede activa: <%= HtmlEscapeUtil.escapeHtml(cocheraTerminal.getNombre()) %>
                        </span>
                        <% if (cocherasAutorizadas != null && cocherasAutorizadas.size() > 1) { %>
                            <form action="<%= request.getContextPath() %>/terminal-barrera" method="GET" class="m-0">
                                <select name="idCochera" class="form-select form-select-sm bg-dark text-white border-secondary" onchange="this.form.submit()">
                                    <% for (Cochera c : cocherasAutorizadas) { %>
                                        <option value="<%= c.getCodigo() %>" <%= c.getCodigo().equals(cocheraTerminal.getCodigo()) ? "selected" : "" %>>
                                            Cambiar sede: <%= HtmlEscapeUtil.escapeHtml(c.getNombre()) %>
                                        </option>
                                    <% } %>
                                </select>
                            </form>
                        <% } %>
                    </div>
                <% } %>
            </div>

            <div class="card-body p-4 p-md-5 text-center bg-white">

                <!-- SELECTOR DE MODO: ENTRADA / SALIDA -->
                <div class="d-flex justify-content-center align-items-center mb-4 bg-light py-3 rounded-4 border">
                    <span class="fs-5 modo-activo me-3" id="labelEntrada">
                        <i class="bi bi-box-arrow-in-right me-1"></i>INGRESO
                    </span>

                    <div class="form-check form-switch m-0 p-0 d-flex align-items-center">
                        <input class="form-check-input mx-3 mt-0" type="checkbox" role="switch" id="switchModo">
                    </div>

                    <span class="fs-5 modo-inactivo ms-3" id="labelSalida">
                        <i class="bi bi-box-arrow-right me-1"></i>SALIDA
                    </span>
                </div>

                <!-- Switch Secundario - Solo visible en Salida -->
                <div class="d-flex justify-content-center mb-4 d-none" id="contenedorSalidaTemporal">
                    <div class="form-check d-flex align-items-center gap-2">
                        <input class="form-check-input border-secondary m-0" type="checkbox" id="checkSalidaTemporal" style="width: 1.4em !important; height: 1.4em !important;">
                        <label class="form-check-label text-secondary fw-bold" for="checkSalidaTemporal">
                            <i class="bi bi-arrow-repeat me-1"></i>Salida temporal (vuelvo más tarde - Estadías 12/24h)
                        </label>
                    </div>
                </div>

                <!-- Input del Lector QR -->
                <input type="text" id="lectorQR" class="form-control form-control-lg text-center mx-auto shadow-sm font-monospace"
                       placeholder="[ Escaneá QR o ingresá patente mensualista... ]" autofocus autocomplete="off" style="max-width: 480px;">

                <!-- Área dinámica de resultado / QR de pago -->
                <div id="resultadoEscaneo" class="mt-4 pt-2" style="min-height: 150px;">
                    <div class="text-muted opacity-50 py-3">
                        <i class="bi bi-shield-lock" style="font-size: 3rem;"></i>
                        <p class="mt-2 small mb-0">Terminal en espera. Acercá tu código QR (Reserva o Mensualista) o ingresá tu patente.</p>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <script>
        const CONTEXT_PATH = '<%= request.getContextPath() %>';
        const CSRF_TOKEN = document.querySelector('meta[name="csrf-token"]').getAttribute('content') || '';
        const switchModo = document.getElementById('switchModo');
        const contenedorSalidaTemporal = document.getElementById('contenedorSalidaTemporal');
        const labelEntrada = document.getElementById('labelEntrada');
        const labelSalida = document.getElementById('labelSalida');
        const lectorQR = document.getElementById('lectorQR');
        const resultadoDiv = document.getElementById('resultadoEscaneo');

        let intervaloPollingMP = null;
        let timeoutResetTotem = null;

        function limpiarTimers() {
            if (intervaloPollingMP) {
                clearInterval(intervaloPollingMP);
                intervaloPollingMP = null;
            }
            if (timeoutResetTotem) {
                clearTimeout(timeoutResetTotem);
                timeoutResetTotem = null;
            }
        }

        function resetearTotem() {
            limpiarTimers();
            lectorQR.disabled = false;
            lectorQR.value = '';
            switchModo.disabled = false;
            resultadoDiv.innerHTML =
                '<div class="text-muted opacity-50 py-3">' +
                    '<i class="bi bi-shield-lock" style="font-size: 3rem;"></i>' +
                    '<p class="mt-2 small mb-0">Terminal en espera. Acercá tu código QR al lector.</p>' +
                '</div>';
            lectorQR.focus();
        }

        // Cambio visual de colores al tocar el Switch
        switchModo.addEventListener('change', function () {
            if (this.checked) {
                labelSalida.classList.replace('modo-inactivo', 'modo-activo');
                labelEntrada.classList.replace('modo-activo', 'modo-inactivo');
                contenedorSalidaTemporal.classList.remove('d-none');
            } else {
                contenedorSalidaTemporal.classList.add('d-none');
                document.getElementById('checkSalidaTemporal').checked = false;
                labelEntrada.classList.replace('modo-inactivo', 'modo-activo');
                labelSalida.classList.replace('modo-activo', 'modo-inactivo');
            }
            lectorQR.focus();
        });

        // Evento de lectura del QR (Enter o pérdida de foco del lector USB)
        lectorQR.addEventListener('change', function (e) {
            const valor = e.target.value.trim();
            if (!valor) return;

            const operacionSeleccionada = switchModo.checked ? 'SALIDA' : 'INGRESO';

            // 1. Mensualista por QR estructurado (SUSC|ID_USUARIO|CODIGO_PLAN|PATENTE) o patente directa (sin '|')
            if (valor.toUpperCase().startsWith('SUSC|') || !valor.includes('|')) {
                procesarBarreraMensualista(operacionSeleccionada, valor);
            } else {
                const datosQR = valor.split('|');
                if (datosQR.length >= 4) {
                    procesarBarrera(
                        operacionSeleccionada,
                        datosQR[0].trim(),
                        datosQR[1].trim(),
                        datosQR[2].trim(),
                        datosQR[3].trim()
                    );
                } else {
                    resultadoDiv.innerHTML =
                        '<div class="alert alert-warning py-3 rounded-4">' +
                            '<i class="bi bi-exclamation-triangle-fill me-2"></i>QR inválido o incompleto.' +
                        '</div>';
                }
            }

            e.target.value = '';
            if (!lectorQR.disabled) e.target.focus();
        });

        function mostrarErrorSimple(claseAlert, iconoClase, titulo, textoMensaje) {
            resultadoDiv.innerHTML =
                '<div class="alert ' + claseAlert + ' p-4 rounded-4 shadow-sm">' +
                    '<i class="bi ' + iconoClase + ' d-block mb-2" style="font-size: 2.5rem;"></i>' +
                    '<h5 class="fw-bold mb-1" id="resTituloError"></h5>' +
                    '<p class="fw-semibold mt-2 mb-0" id="resTextoError"></p>' +
                '</div>';
            document.getElementById('resTituloError').textContent = titulo;
            document.getElementById('resTextoError').textContent = textoMensaje;
        }

        function mostrarErrorConexion(detalle) {
            resultadoDiv.innerHTML = '<div class="alert alert-dark rounded-4" id="resErrorConexion"></div>';
            document.getElementById('resErrorConexion').textContent = 'Error de conexión con la central: ' + detalle;
        }

        function procesarBarreraMensualista(operacion, codigoQRoPatente) {
            limpiarTimers();

            resultadoDiv.innerHTML =
                '<div class="py-3">' +
                    '<div class="spinner-border text-primary" role="status"></div>' +
                    '<p class="mt-2 text-primary fw-bold mb-0">Validando abono mensualista...</p>' +
                '</div>';

            fetch(CONTEXT_PATH + '/api/control-barrera', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/x-www-form-urlencoded',
                    'X-CSRF-Token': CSRF_TOKEN
                },
                body: new URLSearchParams({
                    'tipoAcceso': 'MENSUALISTA',
                    'operacion': operacion,
                    'codigoQRoPatente': codigoQRoPatente
                })
            })
            .then(function (response) {
                const status = response.status;
                return response.json().then(function (data) { return { status: status, data: data }; });
            })
            .then(function (res) {
                if (res.status === 200) {
                    mostrarAccesoConcedido(res.data.mensaje, true, res.data.enPeriodoDeGracia);
                } else {
                    lectorQR.disabled = false;
                    switchModo.disabled = false;
                    mostrarErrorSimple(
                        'alert-danger',
                        'bi-x-octagon-fill text-danger',
                        'Acceso Mensualista Denegado',
                        res.data.error || 'No se pudo validar la suscripción mensual.'
                    );
                    lectorQR.focus();
                }
            })
            .catch(function (error) {
                lectorQR.disabled = false;
                switchModo.disabled = false;
                mostrarErrorConexion(error.message);
            });
        }

        function procesarBarrera(operacion, patente, usuario, tipoEstadia, fechaDesde) {
            limpiarTimers();

            resultadoDiv.innerHTML =
                '<div class="py-3">' +
                    '<div class="spinner-border text-primary" role="status"></div>' +
                    '<p class="mt-2 text-primary fw-bold mb-0" id="resProcesandoPatente"></p>' +
                '</div>';
            document.getElementById('resProcesandoPatente').textContent = 'Procesando vehículo ' + patente + '...';

            const esTemporal = document.getElementById('checkSalidaTemporal').checked;
            const esDefinitiva = !esTemporal;

            fetch(CONTEXT_PATH + '/api/control-barrera', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/x-www-form-urlencoded',
                    'X-CSRF-Token': CSRF_TOKEN
                },
                body: new URLSearchParams({
                    'operacion': operacion,
                    'patente': patente,
                    'numeroUsuario': usuario,
                    'numeroTipoEstadia': tipoEstadia,
                    'fechaDesde': fechaDesde,
                    'esDefinitiva': esDefinitiva
                })
            })
            .then(function (response) {
                const status = response.status;
                return response.json().then(function (data) { return { status: status, data: data }; });
            })
            .then(function (res) {
                if (res.status === 200) {
                    mostrarAccesoConcedido(res.data.mensaje);
                } else if (res.status === 402) {
                    mostrarCobroMercadoPago(res.data, patente, usuario, tipoEstadia, fechaDesde);
                } else {
                    lectorQR.disabled = false;
                    switchModo.disabled = false;
                    mostrarErrorSimple(
                        'alert-warning text-dark',
                        'bi-x-circle-fill text-warning',
                        'Operación Denegada',
                        res.data.error || 'Error desconocido en la validación.'
                    );
                    lectorQR.focus();
                }
            })
            .catch(function (error) {
                lectorQR.disabled = false;
                switchModo.disabled = false;
                mostrarErrorConexion(error.message);
            });
        }

        function mostrarAccesoConcedido(mensaje, esMensualista, enPeriodoDeGracia) {
            limpiarTimers();
            lectorQR.disabled = false;
            switchModo.disabled = false;

            const badgeMensualista = esMensualista
                ? '<span class="badge rounded-pill mb-2 px-3 py-1" style="background-color:#7e22ce;">Abono Mensualista</span>'
                : '';
            const claseAlert = enPeriodoDeGracia
                ? 'alert-warning border-warning text-dark'
                : 'alert-success border-success text-success';

            resultadoDiv.innerHTML =
                '<div class="alert ' + claseAlert + ' p-4 rounded-4 shadow-sm">' +
                    badgeMensualista +
                    '<i class="bi bi-check-circle-fill d-block mb-2" style="font-size: 2.8rem;"></i>' +
                    '<h4 class="fw-bold mb-1">BARRERA ABIERTA</h4>' +
                    '<p class="mb-2" id="resMensajeOk"></p>' +
                    '<small class="text-muted">Volviendo a espera en unos segundos...</small>' +
                '</div>';
            document.getElementById('resMensajeOk').textContent = mensaje || '';

            lectorQR.focus();
            timeoutResetTotem = setTimeout(resetearTotem, 5000);
        }

        function mostrarCobroMercadoPago(data, patente, usuario, tipoEstadia, fechaDesde) {
            // Bloqueamos nuevos escaneos mientras el vehículo actual está pagando
            lectorQR.disabled = true;
            switchModo.disabled = true;

            resultadoDiv.innerHTML =
                '<div class="card border-danger border-2 rounded-4 shadow-sm overflow-hidden">' +
                    '<div class="bg-danger text-white py-2 px-3 fw-bold">' +
                        '<i class="bi bi-exclamation-octagon-fill me-2"></i>EXCEDENTE DE ESTADÍA · PAGO REQUERIDO' +
                    '</div>' +
                    '<div class="card-body p-4">' +
                        '<p class="small text-muted mb-2" id="cobroMensaje"></p>' +
                        '<div class="bg-light py-2 px-4 rounded-3 d-inline-block border mb-3">' +
                            '<span class="text-muted small d-block" id="cobroPatenteLabel"></span>' +
                            '<span class="fw-bold fs-3 text-danger" id="cobroMontoValor"></span>' +
                        '</div>' +
                        '<div class="mb-3">' +
                            '<div class="p-3 bg-white rounded-4 d-inline-block border shadow-sm">' +
                                '<canvas id="canvasQrTotemMP"></canvas>' +
                            '</div>' +
                            '<div class="small text-muted mt-2">Escaneá con tu celular para pagar con <strong>Mercado Pago</strong></div>' +
                        '</div>' +
                        '<div id="estadoPollingTotem" class="alert alert-info py-2 px-3 small fw-semibold rounded-3 mb-3">' +
                            '<span class="spinner-border spinner-border-sm me-2" role="status"></span>' +
                            'Esperando acreditación automática para levantar la barrera...' +
                        '</div>' +
                        '<div class="d-flex justify-content-between align-items-center pt-2 border-top">' +
                            '<a id="cobroLinkMP" href="#" target="_blank" rel="noopener noreferrer" class="small text-decoration-none text-muted">' +
                                '<i class="bi bi-box-arrow-up-right me-1"></i>Abrir enlace (Sandbox)' +
                            '</a>' +
                            '<button type="button" class="btn btn-outline-secondary btn-sm fw-semibold" onclick="resetearTotem()">' +
                                '<i class="bi bi-x-circle me-1"></i>Cancelar' +
                            '</button>' +
                        '</div>' +
                    '</div>' +
                '</div>';

            document.getElementById('cobroMensaje').textContent = data.mensaje || '';
            document.getElementById('cobroPatenteLabel').textContent = 'Total a abonar (' + patente + ')';
            document.getElementById('cobroMontoValor').textContent = '$ ' + data.monto;
            const linkMP = document.getElementById('cobroLinkMP');
            if (linkMP && typeof data.urlCheckout === 'string' && data.urlCheckout.startsWith('https://')) {
                linkMP.href = data.urlCheckout;
            }

            new QRious({
                element: document.getElementById('canvasQrTotemMP'),
                value: data.urlCheckout,
                size: 210,
                level: 'M'
            });

            iniciarPollingPagoTotem(data.idPago, patente, usuario, tipoEstadia, fechaDesde);
        }

        function iniciarPollingPagoTotem(idPago, patente, usuario, tipoEstadia, fechaDesde) {
            limpiarTimers();

            intervaloPollingMP = setInterval(function () {
                fetch(CONTEXT_PATH + '/api/control-barrera?accion=verificarPago&idPago=' + encodeURIComponent(idPago))
                    .then(function (r) { return r.json(); })
                    .then(function (statusData) {
                        if (statusData.estado === 'APROBADO') {
                            limpiarTimers();
                            const estadoEl = document.getElementById('estadoPollingTotem');
                            if (estadoEl) {
                                estadoEl.className = 'alert alert-success py-2 px-3 small fw-bold rounded-3 mb-3';
                                estadoEl.innerHTML = '<i class="bi bi-check-circle-fill me-2"></i>¡Pago acreditado! Levantando barrera...';
                            }
                            setTimeout(function () {
                                procesarBarrera('LIBERAR_POR_MP', patente, usuario, tipoEstadia, fechaDesde);
                            }, 800);
                        }
                    })
                    .catch(function (err) {
                        console.error('Error en polling del tótem:', err);
                    });
            }, 3000);
        }
    </script>
    <script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/js/bootstrap.bundle.min.js"></script>
</body>
</html>