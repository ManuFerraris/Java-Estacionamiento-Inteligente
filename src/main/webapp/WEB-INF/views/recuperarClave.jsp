<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="estacionamiento.util.HtmlEscapeUtil" %>
<%@ page import="estacionamiento.util.CsrfTokenUtil" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Recuperar Contraseña - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
</head>
<body class="bg-light d-flex align-items-center min-vh-100">
    <%
        String error = (String) request.getAttribute("error");
        String exito = (String) session.getAttribute("exito");
        if (exito != null) session.removeAttribute("exito");
        String mailIngresado = (String) request.getAttribute("mailIngresado");
    %>
    <div class="container">
        <div class="row justify-content-center">
            <div class="col-md-5 col-lg-4">
                <div class="card border-0 shadow rounded-4">
                    <div class="card-body p-4 p-md-5">
                        <div class="text-center mb-4">
                            <i class="bi bi-envelope-lock text-primary" style="font-size: 3rem;"></i>
                            <h4 class="fw-bold mt-2 mb-1">Recuperar Contraseña</h4>
                            <p class="text-muted small mb-0">Ingresá tu correo y te enviaremos un enlace para restablecerla.</p>
                        </div>

                        <% if (error != null) { %>
                            <div class="alert alert-danger small rounded-3"><%= HtmlEscapeUtil.escapeHtml(error) %></div>
                        <% } %>
                        <% if (exito != null) { %>
                            <div class="alert alert-success small rounded-3"><%= HtmlEscapeUtil.escapeHtml(exito) %></div>
                        <% } %>

                        <form action="<%= request.getContextPath() %>/recuperar-clave" method="POST">
                            <input type="hidden" name="_csrf" value="<%= HtmlEscapeUtil.escapeHtml(CsrfTokenUtil.obtenerOCrearToken(session)) %>">
                            <div class="mb-3">
                                <label class="form-label small fw-bold text-muted">Correo electrónico</label>
                                <input type="email" name="mail" class="form-control" required autofocus
                                       placeholder="tu@correo.com"
                                       value="<%= HtmlEscapeUtil.escapeHtml(mailIngresado) %>">
                            </div>
                            <button type="submit" class="btn btn-primary w-100 fw-bold py-2">
                                <i class="bi bi-send me-1"></i>Enviar enlace
                            </button>
                        </form>

                        <div class="text-center mt-4">
                            <a href="<%= request.getContextPath() %>/login" class="small text-decoration-none text-muted">
                                <i class="bi bi-arrow-left me-1"></i>Volver al inicio de sesión
                            </a>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</body>
</html>