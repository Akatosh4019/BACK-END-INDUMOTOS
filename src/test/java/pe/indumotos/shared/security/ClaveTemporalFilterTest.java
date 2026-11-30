package pe.indumotos.shared.security;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class ClaveTemporalFilterTest {
    private final ClaveTemporalFilter filtro = new ClaveTemporalFilter();

    @AfterEach
    void limpiar() { SecurityContextHolder.clearContext(); }

    private MockHttpServletResponse pedir(String metodo, String ruta, String... autoridades) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("mramos", null,
            java.util.Arrays.stream(autoridades).map(SimpleGrantedAuthority::new).toList()));
        var respuesta = new MockHttpServletResponse();
        filtro.doFilter(new MockHttpServletRequest(metodo, ruta), respuesta, new MockFilterChain());
        return respuesta;
    }

    @Test
    void conClaveTemporalSoloPermiteCambiarlaYConsultarLaSesion() throws Exception {
        for (var permitida : List.of(new String[] {"GET", "/api/v1/auth/me"}, new String[] {"GET", "/api/v1/auth/perfil"},
            new String[] {"PUT", "/api/v1/auth/perfil/clave"}, new String[] {"POST", "/api/v1/auth/logout"}))
            assertEquals(200, pedir(permitida[0], permitida[1], "ROLE_COMERCIAL", ClaveTemporalFilter.AUTORIDAD).getStatus());
        var bloqueada = pedir("GET", "/api/v1/solicitudes", "ROLE_COMERCIAL", ClaveTemporalFilter.AUTORIDAD);
        assertEquals(403, bloqueada.getStatus());
        assertTrue(bloqueada.getContentAsString().contains("contraseña temporal"));
        assertEquals(403, pedir("PUT", "/api/v1/auth/perfil/telefono", ClaveTemporalFilter.AUTORIDAD).getStatus());
    }

    @Test
    void sinClaveTemporalNoInterviene() throws Exception {
        assertEquals(200, pedir("GET", "/api/v1/solicitudes", "ROLE_COMERCIAL").getStatus());
    }
}
