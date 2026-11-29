package pe.indumotos.application.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class RecuperacionAccesoTest {
    /** Correo de prueba: guarda lo enviado en lugar de enviarlo. */
    static class CorreoFalso implements Correo {
        final List<String[]> enviados = new ArrayList<>();
        boolean configurado = true;
        @Override public boolean configurado() { return configurado; }
        @Override public void enviar(String para, String asunto, String texto) { enviados.add(new String[]{para, asunto, texto}); }
    }

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final CorreoFalso correo = new CorreoFalso();
    private final RecuperacionAcceso servicio = new RecuperacionAcceso(jdbc, encoder, correo);

    @SuppressWarnings("unchecked")
    private void cuenta(String dato, Object[] fila) {
        when(jdbc.query(contains("u.nombre_usuario=? OR lower(u.correo)=?"), any(ResultSetExtractor.class), eq(dato), eq(dato)))
            .thenReturn(fila);
    }

    @Test
    void elAdministradorConCorreoRecibeUnCodigoDeSeisDigitos() {
        cuenta("admin", new Object[]{1L, "ADMIN", "jefa@correo.pe", null, "Ana Jefa"});
        servicio.solicitar("Admin", null, "10.0.0.1");
        assertEquals(1, correo.enviados.size());
        assertEquals("jefa@correo.pe", correo.enviados.get(0)[0]);
        assertTrue(correo.enviados.get(0)[2].matches("(?s).*\\b\\d{3} \\d{3}\\b.*"), "el correo trae el código");
        var hash = ArgumentCaptor.forClass(String.class);
        verify(jdbc).update(contains("INSERT INTO codigo_recuperacion"), eq(1L), hash.capture(), any());
        assertEquals(64, hash.getValue().length(), "se guarda solo el hash SHA-256");
    }

    @Test
    void sinCorreoConfiguradoElAdministradorNoRecibeNada() {
        correo.configurado = false;
        cuenta("admin", new Object[]{1L, "ADMIN", "jefa@correo.pe", null, "Ana Jefa"});
        servicio.solicitar("admin", null, "10.0.0.1");
        assertTrue(correo.enviados.isEmpty());
    }

    @Test
    void elTrabajadorConDocumentoCorrectoCreaUnaSolicitudPendiente() {
        cuenta("miguel", new Object[]{7L, "INVENTARIOS", null, "75711318", "Miguel Rojas"});
        servicio.solicitar("miguel", " 75711318 ", "10.0.0.2");
        verify(jdbc).update(contains("INSERT INTO solicitud_acceso"), eq(7L));
        assertTrue(correo.enviados.isEmpty(), "el trabajador no recibe nada hasta que Administración apruebe");
    }

    @Test
    void conDocumentoIncorrectoNoSeHaceNadaPeroNoSeRevela() {
        cuenta("miguel", new Object[]{7L, "INVENTARIOS", null, "75711318", "Miguel Rojas"});
        servicio.solicitar("miguel", "11111111", "10.0.0.2");
        verify(jdbc, never()).update(contains("INSERT INTO solicitud_acceso"), anyLong());
    }

    @Test
    void masDeTresSolicitudesPorHoraDeLaMismaCuentaSeLimitan() {
        for (int i = 0; i < 3; i++) servicio.solicitar("nadie", null, "10.0.0." + i);
        assertThrows(RecuperacionAcceso.DemasiadasSolicitudes.class, () -> servicio.solicitar("nadie", null, "10.0.0.9"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unCodigoIncorrectoSumaIntentoYResponde400SinCambiarLaClave() {
        when(jdbc.query(contains("FROM usuario WHERE estado='ACTIVO'"), any(ResultSetExtractor.class), eq("ana"), eq("ana")))
            .thenReturn(new Object[]{3L, "ana@correo.pe", "Ana", "ana"});
        when(jdbc.query(contains("FROM codigo_recuperacion"), any(ResultSetExtractor.class), eq(3L), any(), eq(5)))
            .thenReturn(new Object[]{50L, RecuperacionAcceso.hash(3L, "123456")});
        assertThrows(ResponseStatusException.class, () -> servicio.confirmar("ana", "654321", "NuevaClave-Segura1"));
        verify(jdbc).update(contains("intentos=intentos+1"), eq(50L));
        verify(jdbc, never()).update(contains("UPDATE usuario SET clave_hash"), anyString(), anyLong());
    }

    @Test
    @SuppressWarnings("unchecked")
    void elCodigoCorrectoCambiaLaClaveCierraSesionesYAvisaPorCorreo() {
        when(encoder.encode("NuevaClave-Segura1")).thenReturn("hash-bcrypt");
        when(jdbc.query(contains("FROM usuario WHERE estado='ACTIVO'"), any(ResultSetExtractor.class), eq("ana"), eq("ana")))
            .thenReturn(new Object[]{3L, "ana@correo.pe", "Ana", "ana"});
        when(jdbc.query(contains("FROM codigo_recuperacion"), any(ResultSetExtractor.class), eq(3L), any(), eq(5)))
            .thenReturn(new Object[]{50L, RecuperacionAcceso.hash(3L, "123456")});
        servicio.confirmar("ana", "123 456", "NuevaClave-Segura1");
        verify(jdbc).update(contains("sesion_version=sesion_version+1"), eq("hash-bcrypt"), eq(3L));
        verify(jdbc).update(contains("INSERT INTO bitacora_cambio"), eq(3L), eq("recuperacion-correo"));
        assertEquals("Tu contraseña de Indumotos fue cambiada", correo.enviados.get(0)[1]);
    }

    @Test
    void laClaveNuevaCortaSeRechazaAntesDeRevisarElCodigo() {
        var e = assertThrows(ResponseStatusException.class, () -> servicio.confirmar("ana", "123456", "corta"));
        assertTrue(e.getReason().contains("12"));
    }

    @Test
    void elHashDependeDelUsuarioYLaClaveTemporalEsFuerte() {
        assertNotEquals(RecuperacionAcceso.hash(1L, "123456"), RecuperacionAcceso.hash(2L, "123456"));
        String clave = servicio.claveTemporal();
        assertEquals(14, clave.length());
        assertTrue(clave.matches(".*[A-Z].*") && clave.matches(".*[a-z].*") && clave.matches(".*[0-9].*"));
    }

    @Test
    void elCorreoSeMuestraEnmascarado() {
        assertEquals("lu•••••@gmail.com", Correo.enmascarar("luciana@gmail.com"));
        assertEquals("", Correo.enmascarar(null));
    }
}
