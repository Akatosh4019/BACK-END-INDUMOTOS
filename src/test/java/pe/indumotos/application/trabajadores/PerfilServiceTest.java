package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class PerfilServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PerfilService servicio = new PerfilService(jdbc, encoder);

    @Test
    void normalizaCelularesPeruanosConOSinPrefijo() {
        assertEquals("987 654 321", PerfilService.celularPeruano("987654321"));
        assertEquals("987 654 321", PerfilService.celularPeruano(" 987 654-321 "));
        assertEquals("987 654 321", PerfilService.celularPeruano("+51 987 654 321"));
        assertEquals("987 654 321", PerfilService.celularPeruano("51987654321"));
    }

    @Test
    void vacioQuitaElTelefono() {
        assertNull(PerfilService.celularPeruano(""));
        assertNull(PerfilService.celularPeruano("   "));
        assertNull(PerfilService.celularPeruano(null));
    }

    @Test
    void rechazaTelefonosQueNoSonCelularesPeruanos() {
        for (String invalido : new String[] {"98765", "887654321", "9876543210", "01 4567890", "+1 987654321", "98765432a"}) {
            var error = assertThrows(ResponseStatusException.class, () -> PerfilService.celularPeruano(invalido), invalido);
            assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void soloAdministracionCambiaSuNombreDeUsuario() {
        when(jdbc.query(contains("r.codigo"), any(ResultSetExtractor.class), eq("mramos"))).thenReturn("COMERCIAL");
        var error = assertThrows(ResponseStatusException.class,
            () -> servicio.cambiarUsuario("mramos", "maria.ramos", "clave-correcta-123"));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(jdbc, never()).update(contains("UPDATE usuario"), any(Object[].class));
        verifyNoInteractions(encoder);
    }

    @Test
    @SuppressWarnings("unchecked")
    void laCuentaCompartidaDeVitrinaNoCambiaSuPropiaClave() {
        when(jdbc.query(contains("r.codigo"), any(ResultSetExtractor.class), eq("vitrina.puruchuco"))).thenReturn("VITRINA");
        var error = assertThrows(ResponseStatusException.class,
            () -> servicio.cambiarClave("vitrina.puruchuco", "Actual-2026!x", "Nueva-Clave-2026"));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(jdbc, never()).update(contains("clave_hash"), any(), any());
        assertTrue(servicio.esCuentaCompartida("vitrina.puruchuco"));
    }
}
