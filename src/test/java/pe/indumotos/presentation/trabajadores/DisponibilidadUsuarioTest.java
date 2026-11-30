package pe.indumotos.presentation.trabajadores;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.indumotos.application.trabajadores.SedesTrabajador;

class DisponibilidadUsuarioTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final UsuarioController controller =
        new UsuarioController(jdbc, mock(PasswordEncoder.class), mock(SedesTrabajador.class));

    @Test
    void avisaSiElUsuarioYaEstaOcupadoSinImportarMayusculas() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq("jsanchez"))).thenReturn(true);
        var respuesta = controller.disponibilidad("  JSanchez ");
        assertEquals("jsanchez", respuesta.nombreUsuario());
        assertFalse(respuesta.disponible());
    }

    @Test
    void unUsuarioNuevoEstaDisponible() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq("mlopez"))).thenReturn(false);
        assertTrue(controller.disponibilidad("mlopez").disponible());
    }
}
