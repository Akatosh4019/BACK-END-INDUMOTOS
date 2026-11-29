package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class RestablecerClaveTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final RestablecerClave servicio = new RestablecerClave(jdbc, encoder);

    @SuppressWarnings("unchecked")
    private void existe(long id, String usuario) {
        when(jdbc.query(contains("FOR UPDATE"), any(RowMapper.class), eq(id))).thenReturn(List.of(usuario));
    }

    @Test
    void asignaClaveTemporalCierraSesionesYDejaConstancia() {
        existe(7L, "mramos");
        when(encoder.encode("Temporal-2026!")).thenReturn("hash");
        servicio.ejecutar("admin", 7L, "Temporal-2026!");
        verify(jdbc).update(argThat((String sql) -> sql.contains("debe_cambiar_clave=TRUE") && sql.contains("sesion_version=sesion_version+1")),
            eq("hash"), eq(7L));
        verify(jdbc).update(contains("bitacora_cambio"), eq(7L), eq("admin"));
    }

    @Test
    void rechazaClavesFueraDeRango() {
        for (String clave : new String[] {null, "corta", "x".repeat(101)}) {
            var error = assertThrows(ResponseStatusException.class, () -> servicio.ejecutar("admin", 7L, clave));
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void exigeReglasDeComposicion() {
        assertTrue(RestablecerClave.cumpleComposicion("Temporal-2026!"));
        for (String debil : new String[] {"temporal-2026!", "TEMPORAL-2026!", "Temporal-Clave!", "Temporal20261", "Temp 2026-ab!"}) {
            assertFalse(RestablecerClave.cumpleComposicion(debil), debil);
            var error = assertThrows(ResponseStatusException.class, () -> servicio.ejecutar("admin", 7L, debil), debil);
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void trabajadorInexistenteDevuelve404() {
        when(jdbc.query(contains("FOR UPDATE"), any(RowMapper.class), eq(99L))).thenReturn(List.of());
        var error = assertThrows(ResponseStatusException.class, () -> servicio.ejecutar("admin", 99L, "Temporal-2026!"));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void laPropiaClaveSeCambiaDesdeMiPerfil() {
        existe(1L, "admin");
        var error = assertThrows(ResponseStatusException.class, () -> servicio.ejecutar("admin", 1L, "Temporal-2026!"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(jdbc, never()).update(contains("clave_hash"), any(), any());
    }
}
