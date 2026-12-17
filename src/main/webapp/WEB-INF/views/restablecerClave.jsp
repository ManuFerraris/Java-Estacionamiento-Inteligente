<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="estacionamiento.util.HtmlEscapeUtil" %>
<%@ page import="estacionamiento.util.CsrfTokenUtil" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Nueva Contraseña - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
</head>
<body class="bg-light d-flex align-items-center min-vh-100">
    <%
        Boolean tokenValido = (Boolean) request.getAttribute("tokenValido");
        String token = (String) request.getAttribute("token");
        String error = (String) request.getAttribute("error");
    %>
    <div class="container">
        <div class="row justify-content-center">
            <div class="col-md-5 col-lg-4">
                <div class="card border-0 shadow rounded-4">
                    <div class="card-body p-4 p-md-5">
                        <div class="text-center mb-4">
                            <i class="bi bi-key-fill text-primary" style="font-size: 3rem;"></i>
                            <h4 class="fw-bold mt-2 mb-1">Nueva Contraseña</h4>
                        </div>

                        <% if (error != null) { %>
                            <div class="alert alert-danger small rounded-3"><%= HtmlEscapeUtil.escapeHtml(error) %></div>
                        <% } %>

                        <% if (Boolean.TRUE.equals(tokenValido)) { %>
                            <form action="<%= request.getContextPath() %>/restablecer-clave" method="POST">
                                <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                                <input type="hidden" name="token" value="<%= HtmlEscapeUtil.escapeHtml(token) %>">

                                <div class="mb-3">
                                    <label class="form-label small fw-bold text-muted">Nueva contraseña</label>
                                    <input type="password" name="nuevaContrasenia" class="form-control" minlength="6" required autofocus>
                                    <div class="form-text small">Mínimo 6 caracteres.</div>
                                </div>

                                <div class="mb-4">
                                    <label class="form-label small fw-bold text-muted">Confirmar contraseña</label>
                                    <input type="password" name="confirmarContrasenia" class="form-control" minlength="6" required>
                                </div>

                                <button type="submit" class="btn btn-success w-100 fw-bold py-2">
                                    <i class="bi bi-check2-circle me-1"></i>Guardar nueva contraseña
                                </button>
                            </form>
                        <% } else { %>
                            <div class="text-center mt-3">
                                <a href="<%= request.getContextPath() %>/recuperar-clave" class="btn btn-primary w-100 fw-bold">
                                    Solicitar un nuevo enlace
                                </a>
                            </div>
                        <% } %>

                        <div class="text-center mt-4">
                            <a href="<%= request.getContextPath() %>/login" class="small text-decoration-none text-muted">
                                <i class="bi bi-arrow-left me-1"></i>Volver al login
                            </a>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</body>
</html>