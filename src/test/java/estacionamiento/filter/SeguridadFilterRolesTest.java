package estacionamiento.filter;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;

import estacionamiento.domain.RolesUsuario;
import estacionamiento.domain.Usuario;
import estacionamiento.util.JwtUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class SeguridadFilterRolesTest {

    private final SeguridadFilter filtro = new SeguridadFilter();

    private static final String[][] RUTAS_OFICINA = {
        { "GET", "/app/api/v1/oficina/usuarios" },
        { "POST", "/app/api/v1/oficina/usuarios" },
        { "PUT", "/app/api/v1/oficina/usuarios/12" },
        { "POST", "/app/api/v1/oficina/usuarios/12/baja" },
        { "POST", "/app/api/v1/oficina/usuarios/asignaciones" },
        { "GET", "/app/api/v1/oficina/cocheras" },
        { "POST", "/app/api/v1/oficina/cocheras" },
        { "PUT", "/app/api/v1/oficina/cocheras/3" },
        { "POST", "/app/api/v1/oficina/cocheras/3/baja" },
        { "GET", "/app/api/v1/oficina/lugares" },
        { "POST", "/app/api/v1/oficina/lugares" },
        { "PUT", "/app/api/v1/oficina/lugares/8" },
        { "POST", "/app/api/v1/oficina/lugares/8/alta" },
        { "GET", "/app/api/v1/oficina/tipos-estadia" },
        { "DELETE", "/app/api/v1/oficina/tipos-estadia/2" },
        { "GET", "/app/api/v1/oficina/tipos-vehiculo" },
        { "PUT", "/app/api/v1/oficina/tipos-vehiculo/1" },
        { "GET", "/app/api/v1/oficina/tipos-plan" },
        { "POST", "/app/api/v1/oficina/tipos-plan/4/baja" },
        { "GET", "/app/api/v1/oficina/beneficios" },
        { "PUT", "/app/api/v1/oficina/beneficios/4/1" },
        { "GET", "/app/api/v1/oficina/precios-historicos" },
        { "POST", "/app/api/v1/oficina/precios-historicos/planes" },
        { "POST", "/app/api/v1/oficina/precios-historicos/vehiculos" },
        { "GET", "/app/api/v1/oficina/suscripciones" },
        { "POST", "/app/api/v1/oficina/suscripciones" },
        { "POST", "/app/api/v1/oficina/suscripciones/cancelar" },
        { "GET", "/app/api/v1/oficina/pagos-suscripciones" },
        { "POST", "/app/api/v1/oficina/pagos-suscripciones/55/cobrar" }
    };

    private static final String[][] RUTAS_ENCARGADO = {
        { "GET", "/app/api/v1/encargado/panel" },
        { "POST", "/app/api/v1/encargado/cupos" },
        { "POST", "/app/api/v1/encargado/mensualistas" },
        { "POST", "/app/api/v1/encargado/lugares" },
        { "PUT", "/app/api/v1/encargado/lugares/10" },
        { "POST", "/app/api/v1/encargado/lugares/10/baja" },
        { "POST", "/app/api/v1/encargado/reservas/ingreso" },
        { "POST", "/app/api/v1/encargado/reservas/salida" },
        { "POST", "/app/api/v1/encargado/reservas/cobrar-manual" },
        { "POST", "/app/api/v1/encargado/reservas/qr-mp" },
        { "POST", "/app/api/v1/encargado/reservas/liberar-mp" },
        { "GET", "/app/api/v1/encargado/pagos/99/estado" },
        { "POST", "/app/api/v1/encargado/barrera" },
        { "GET", "/app/api/v1/encargado/barrera/verificar-pago" }
    };

    private static final String[][] RUTAS_ADMIN = {
        { "GET", "/app/api/v1/admin/reportes" },
        { "GET", "/app/api/v1/admin/reportes/demanda" },
        { "GET", "/app/api/v1/admin/reportes/financiero" },
        { "GET", "/app/api/v1/admin/padron-morosidad" }
    };

    private String tokenParaRol(RolesUsuario rol) {
        Usuario u = new Usuario();
        u.setNumero(100 + rol.ordinal());
        u.setNombreUsuario("user_" + rol.name().toLowerCase());
        u.setRol(rol);
        return JwtUtil.generarToken(u);
    }

    private void verificarPermitido(String metodo, String uri, String token) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn(uri);
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn(metodo);
        when(req.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(req.getHeader("Authorization")).thenReturn("Bearer " + token);

        filtro.doFilter(req, res, chain);
        verify(chain).doFilter(req, res);
    }

    private void verificarBloqueado(String metodo, String uri, String token, int statusEsperado) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn(uri);
        when(req.getContextPath()).thenReturn("/app");
        when(req.getMethod()).thenReturn(metodo);
        when(req.getHeader("X-Forwarded-Proto")).thenReturn(null);
        when(req.getHeader("Authorization")).thenReturn(token != null ? "Bearer " + token : null);
        when(res.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        filtro.doFilter(req, res, chain);
        verify(res).setStatus(statusEsperado);
        verify(chain, never()).doFilter(req, res);
    }

    @Test
    void sinToken_devuelve401EnOficinaEncargadoYAdmin() throws Exception {
        for (String[] r : RUTAS_OFICINA) {
            verificarBloqueado(r[0], r[1], null, HttpServletResponse.SC_UNAUTHORIZED);
        }
        for (String[] r : RUTAS_ENCARGADO) {
            verificarBloqueado(r[0], r[1], null, HttpServletResponse.SC_UNAUTHORIZED);
        }
        for (String[] r : RUTAS_ADMIN) {
            verificarBloqueado(r[0], r[1], null, HttpServletResponse.SC_UNAUTHORIZED);
        }
    }

    @Test
    void cliente_recibe403EnOficinaEncargadoYAdmin() throws Exception {
        String tokenCliente = tokenParaRol(RolesUsuario.CLIENTE);
        for (String[] r : RUTAS_OFICINA) {
            verificarBloqueado(r[0], r[1], tokenCliente, HttpServletResponse.SC_FORBIDDEN);
        }
        for (String[] r : RUTAS_ENCARGADO) {
            verificarBloqueado(r[0], r[1], tokenCliente, HttpServletResponse.SC_FORBIDDEN);
        }
        for (String[] r : RUTAS_ADMIN) {
            verificarBloqueado(r[0], r[1], tokenCliente, HttpServletResponse.SC_FORBIDDEN);
        }
    }

    @Test
    void trabajador_permitidoEnOficinaY403EnEncargadoYAdmin() throws Exception {
        String tokenTrabajador = tokenParaRol(RolesUsuario.TRABAJADOR);
        for (String[] r : RUTAS_OFICINA) {
            verificarPermitido(r[0], r[1], tokenTrabajador);
        }
        for (String[] r : RUTAS_ENCARGADO) {
            verificarBloqueado(r[0], r[1], tokenTrabajador, HttpServletResponse.SC_FORBIDDEN);
        }
        for (String[] r : RUTAS_ADMIN) {
            verificarBloqueado(r[0], r[1], tokenTrabajador, HttpServletResponse.SC_FORBIDDEN);
        }
    }

    @Test
    void encargado_permitidoEnEncargadoY403EnOficinaYAdmin() throws Exception {
        String tokenEncargado = tokenParaRol(RolesUsuario.ENCARGADO);
        for (String[] r : RUTAS_ENCARGADO) {
            verificarPermitido(r[0], r[1], tokenEncargado);
        }
        for (String[] r : RUTAS_OFICINA) {
            verificarBloqueado(r[0], r[1], tokenEncargado, HttpServletResponse.SC_FORBIDDEN);
        }
        for (String[] r : RUTAS_ADMIN) {
            verificarBloqueado(r[0], r[1], tokenEncargado, HttpServletResponse.SC_FORBIDDEN);
        }
    }

    @Test
    void admin_permitidoEnLosTresPrefijosYFailClosedEnRutasNoRegistradas() throws Exception {
        String tokenAdmin = tokenParaRol(RolesUsuario.ADMIN);
        for (String[] r : RUTAS_OFICINA) {
            verificarPermitido(r[0], r[1], tokenAdmin);
        }
        for (String[] r : RUTAS_ENCARGADO) {
            verificarPermitido(r[0], r[1], tokenAdmin);
        }
        for (String[] r : RUTAS_ADMIN) {
            verificarPermitido(r[0], r[1], tokenAdmin);
        }
        // Fail-closed: ruta no registrada explícitamente queda denegada incluso para ADMIN
        verificarBloqueado("GET", "/app/api/v1/admin/ruta-inexistente", tokenAdmin, HttpServletResponse.SC_FORBIDDEN);
        verificarBloqueado("DELETE", "/app/api/v1/admin/reportes", tokenAdmin, HttpServletResponse.SC_FORBIDDEN);
    }
}
