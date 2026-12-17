<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<!DOCTYPE html>
<html lang="es">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Error del Servidor (500) - MR Estacionamiento</title>
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css" rel="stylesheet">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css">
</head>
<body class="bg-light d-flex align-items-center justify-content-center" style="min-height: 100vh;">
    <div class="card border-0 shadow-sm rounded-4 p-5 text-center" style="max-width: 480px;">
        <i class="bi bi-exclamation-octagon text-danger mb-3" style="font-size: 3.5rem;"></i>
        <h2 class="fw-bold text-dark mb-2">Ocurrió un inconveniente</h2>
        <p class="text-muted mb-4">
            No pudimos completar tu solicitud en este momento. El equipo técnico ya registró el evento.
            Por favor, intentá nuevamente en unos minutos.
        </p>
        <div class="d-flex justify-content-center gap-2">
            <a href="<%= request.getContextPath() %>/login" class="btn btn-primary fw-semibold px-4">
                <i class="bi bi-arrow-clockwise me-1"></i>Volver al Inicio
            </a>
        </div>
    </div>
</body>
</html>
