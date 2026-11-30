package pe.indumotos.trabajadores.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class PerfilServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PerfilService servicio = new PerfilService(new pe.indumotos.trabajadores.adapter.out.persistence.JdbcPerfilRepository(jdbc),
        new pe.indumotos.shared.adapter.out.persistence.JdbcAuditoria(jdbc),
        mock(pe.indumotos.seguridad.application.port.in.SesionesUseCase.class), encoder);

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
            var error = assertThrows(ReglaNegocioException.class, () -> PerfilService.celularPeruano(invalido), invalido);
            assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void laCuentaCompartidaDeVitrinaNoCambiaSuPropiaClave() {
        when(jdbc.query(contains("r.codigo"), any(ResultSetExtractor.class), eq("vitrina.puruchuco"))).thenReturn("VITRINA");
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.cambiarClave("vitrina.puruchuco", "Actual-2026!x", "Nueva-Clave-2026"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
        verify(jdbc, never()).update(contains("clave_hash"), any(), any());
        assertTrue(servicio.esCuentaCompartida("vitrina.puruchuco"));
    }
}
