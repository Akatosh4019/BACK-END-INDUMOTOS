package pe.indumotos.trabajadores.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

class ConsultaDniControllerTest {
    private final ConsultaDni consulta = mock(ConsultaDni.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ConsultaDniController controller = new ConsultaDniController(
        new pe.indumotos.trabajadores.application.service.ConsultarDni(consulta,
            new pe.indumotos.trabajadores.adapter.out.persistence.JdbcRegistroUsuarios(jdbc)));

    @Test
    void rechazaUnDniQueNoTieneOchoDigitos() {
        var r = controller.consultar("1234");
        assertEquals(400, r.getStatusCode().value());
        verify(consulta, never()).buscar(anyString());
    }

    @Test
    void sinTokenAvisaQueSeCompleteAMano() {
        when(consulta.configurada()).thenReturn(false);
        var r = controller.consultar("12345678");
        assertEquals(503, r.getStatusCode().value());
        assertTrue(((Map<?, ?>) r.getBody()).get("error").toString().contains("a mano"));
    }

    @Test
    void dniInexistenteResponde404() {
        when(consulta.configurada()).thenReturn(true);
        when(consulta.buscar("12345678")).thenReturn(Optional.empty());
        assertEquals(404, controller.consultar("12345678").getStatusCode().value());
    }

    @Test
    void proveedorCaidoResponde503() {
        when(consulta.configurada()).thenReturn(true);
        when(consulta.buscar("12345678")).thenThrow(new ConsultaDni.ProveedorNoDisponible("caído"));
        assertEquals(503, controller.consultar("12345678").getStatusCode().value());
    }

    @Test
    void devuelveNombresYUnUsuarioLibre() {
        when(consulta.configurada()).thenReturn(true);
        when(consulta.buscar("27427864")).thenReturn(Optional.of(
            new ConsultaDni.PersonaDni("27427864", "José Pedro", "Castillo", "Terrones")));
        when(jdbc.queryForObject(contains("documento"), eq(Boolean.class), eq("27427864"))).thenReturn(false);
        when(jdbc.queryForObject(contains("nombre_usuario"), eq(Boolean.class), eq("jcastillo"))).thenReturn(true);
        when(jdbc.queryForObject(contains("nombre_usuario"), eq(Boolean.class), eq("jcastillo2"))).thenReturn(false);

        var r = controller.consultar("27427864");
        assertEquals(200, r.getStatusCode().value());
        var body = (pe.indumotos.trabajadores.application.port.in.ConsultarDniUseCase.Respuesta) r.getBody();
        assertEquals("José Pedro Castillo Terrones", body.nombreCompleto());
        assertEquals("jcastillo2", body.usuarioSugerido());
        assertEquals(false, body.yaRegistrado());
    }

    @Test
    void elUsuarioBaseQuitaTildesYEspacios() {
        assertEquals("aperezdelaguila", pe.indumotos.trabajadores.application.service.ConsultarDni.usuarioBase("Ángela", "Pérez del Águila"));
        assertEquals("nnunez", pe.indumotos.trabajadores.application.service.ConsultarDni.usuarioBase("Ñuflo", "Núñez"));
    }
}
