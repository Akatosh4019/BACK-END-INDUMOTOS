package pe.indumotos.seguridad.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Recuperación de acceso con aprobación de Administración y contraseña temporal (sin correo). */
class RecuperacionAccesoTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final RecuperacionAcceso servicio = new RecuperacionAcceso(
        new pe.indumotos.seguridad.adapter.out.persistence.JdbcRecuperacionAccesoRepository(jdbc), encoder);

    @SuppressWarnings("unchecked")
    private void cuenta(String usuario, Object[] datos) {
        when(jdbc.query(contains("u.nombre_usuario=?"), any(ResultSetExtractor.class), eq(usuario))).thenReturn(datos);
    }

    @SuppressWarnings("unchecked")
    private void pendiente(long idSolicitud, long idUsuario, OffsetDateTime cuando) {
        when(jdbc.query(contains("FROM solicitud_acceso s"), any(ResultSetExtractor.class), eq(idSolicitud)))
            .thenReturn(new Object[]{idUsuario, cuando});
    }

    @SuppressWarnings("unchecked")
    private void actor(String usuario, long id) {
        when(jdbc.query(contains("SELECT id_usuario FROM usuario WHERE nombre_usuario=?"), any(ResultSetExtractor.class), eq(usuario)))
            .thenReturn(id);
    }

    @Test
    void conUsuarioYDocumentoCorrectosQuedaUnaSolicitudPendiente() {
        cuenta("miguel", new Object[]{7L, "75711318"});
        servicio.solicitar("Miguel", " 75711318 ", "10.0.0.1");
        verify(jdbc).update(contains("INSERT INTO solicitud_acceso"), eq(7L));
    }

    @Test
    void conDocumentoIncorrectoOCuentaInexistenteNoHaceNadaYNoLoRevela() {
        cuenta("miguel", new Object[]{7L, "75711318"});
        servicio.solicitar("miguel", "00000000", "10.0.0.1");
        servicio.solicitar("noexiste", "75711318", "10.0.0.1");
        verify(jdbc, never()).update(contains("INSERT INTO solicitud_acceso"), anyLong());
    }

    @Test
    void elAdministradorTambienPideAprobacionYNoSeEnviaNingunCorreo() {
        cuenta("admin", new Object[]{1L, "40000001"});
        servicio.solicitar("admin", "40000001", null);
        verify(jdbc).update(contains("INSERT INTO solicitud_acceso"), eq(1L));
    }

    @Test
    void limitaLasSolicitudesPorCuentaYPorEquipo() {
        for (int i = 0; i < 3; i++) servicio.solicitar("ana", "1", "10.0.0.9");
        assertThrows(RecuperacionAcceso.DemasiadasSolicitudes.class, () -> servicio.solicitar("ana", "1", "10.0.0.9"));
        for (int i = 0; i < 10; i++) servicio.solicitar("u" + i, "1", "10.0.0.8");
        assertThrows(RecuperacionAcceso.DemasiadasSolicitudes.class, () -> servicio.solicitar("otra", "1", "10.0.0.8"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aprobarGeneraUnaContrasenaTemporalQueVenceYCierraLasSesiones() {
        pendiente(4L, 7L, OffsetDateTime.now());
        actor("admin", 1L);
        when(jdbc.query(contains("SELECT r.codigo FROM usuario u"), any(ResultSetExtractor.class), eq(7L))).thenReturn("INVENTARIOS");
        when(encoder.encode(anyString())).thenReturn("hash-bcrypt");

        var resultado = servicio.aprobar(4L, "admin");

        assertEquals(14, resultado.claveTemporal().length());
        verify(jdbc).update(contains("sesion_version=sesion_version+1"), eq("hash-bcrypt"), eq(true), any(), eq(7L));
        verify(jdbc).update(contains("INSERT INTO bitacora_cambio"), eq(7L), eq("admin"));
        verify(jdbc).update(contains("metodo='TEMPORAL'"), eq(1L), eq(4L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void laCuentaDeVitrinaNoQuedaObligadaACambiarla() {
        pendiente(5L, 9L, OffsetDateTime.now());
        actor("admin", 1L);
        when(jdbc.query(contains("SELECT r.codigo FROM usuario u"), any(ResultSetExtractor.class), eq(9L))).thenReturn("VITRINA");
        when(encoder.encode(anyString())).thenReturn("hash");
        servicio.aprobar(5L, "admin");
        verify(jdbc).update(contains("sesion_version=sesion_version+1"), eq("hash"), eq(false), isNull(), eq(9L));
    }

    @Test
    void nadieApruebaSuPropiaSolicitud() {
        pendiente(6L, 1L, OffsetDateTime.now());
        actor("admin", 1L);
        var e = assertThrows(ReglaNegocioException.class, () -> servicio.aprobar(6L, "admin"));
        assertTrue(e.getMessage().contains("propia"));
    }

    @Test
    void unaSolicitudVencidaNoSePuedeAprobar() {
        pendiente(8L, 7L, OffsetDateTime.now().minusHours(25));
        var e = assertThrows(ReglaNegocioException.class, () -> servicio.aprobar(8L, "admin"));
        assertTrue(e.getMessage().contains("venció"));
    }

    @Test
    void rechazarGuardaElMotivoRecortado() {
        pendiente(3L, 7L, OffsetDateTime.now());
        actor("admin", 1L);
        servicio.rechazar(3L, "admin", "x".repeat(400));
        ArgumentCaptor<Object> motivo = ArgumentCaptor.forClass(Object.class);
        verify(jdbc).update(contains("estado='RECHAZADA'"), motivo.capture(), eq(1L), eq(3L));
        assertEquals(300, ((String) motivo.getValue()).length());
    }

    @Test
    void laContrasenaTemporalTieneTodosLosTiposYCambiaCadaVez() {
        String a = servicio.claveTemporal(), b = servicio.claveTemporal();
        assertTrue(a.matches(".*[A-Z].*") && a.matches(".*[a-z].*") && a.matches(".*[0-9].*") && a.matches(".*[#$%&*+\\-=?@].*"));
        assertNotEquals(a, b);
    }
}
