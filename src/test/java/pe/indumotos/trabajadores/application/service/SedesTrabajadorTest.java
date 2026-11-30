package pe.indumotos.trabajadores.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import pe.indumotos.shared.domain.ReglaNegocioException;

class SedesTrabajadorTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final SedesTrabajador sedes = new SedesTrabajador(new pe.indumotos.trabajadores.adapter.out.persistence.JdbcSedesRepository(jdbc));

    @SuppressWarnings("unchecked")
    private void tipos(String tipo1, String tipo2) {
        when(jdbc.query(contains("SELECT tipo FROM ubicacion"), any(ResultSetExtractor.class), eq(1L))).thenReturn(tipo1);
        when(jdbc.query(contains("SELECT tipo FROM ubicacion"), any(ResultSetExtractor.class), eq(2L))).thenReturn(tipo2);
    }

    @Test
    void unTrabajadorQueNoEsAdministradorNecesitaSuSede() {
        var e = assertThrows(ReglaNegocioException.class, () -> sedes.guardar(5, List.of(), null, "ALMACEN", "admin"));
        assertEquals("Elige la sede donde trabaja", e.getMessage());
    }

    @Test
    void administracionPuedeQuedarSinSede() {
        assertTrue(sedes.guardar(1, List.of(), null, "ADMIN", "admin").isEmpty());
        verify(jdbc).update(contains("DELETE FROM usuario_sede"), eq(1L));
    }

    @Test
    void noAdmiteDosSedes() {
        tipos("TIENDA", "TIENDA");
        var e = assertThrows(ReglaNegocioException.class, () -> sedes.guardar(5, List.of(1L, 2L), 1L, "COMERCIAL", "admin"));
        assertEquals("Cada trabajador trabaja en una sola sede", e.getMessage());
        verify(jdbc, never()).update(contains("DELETE FROM usuario_sede"), anyLong());
    }

    @Test
    void comercialSoloPuedeTenerUnaTienda() {
        tipos("ALMACEN", null);
        var e = assertThrows(ReglaNegocioException.class, () -> sedes.guardar(5, List.of(1L), null, "COMERCIAL", "admin"));
        assertEquals("Este rol solo puede trabajar en una tienda", e.getMessage());
    }

    @Test
    void rechazaSedesInactivasOInexistentes() {
        tipos(null, "TIENDA");
        assertThrows(ReglaNegocioException.class, () -> sedes.guardar(5, List.of(1L), null, "ALMACEN", "admin"));
    }

    @Test
    void laPrincipalDebeSerSuSede() {
        tipos("ALMACEN", null);
        assertThrows(ReglaNegocioException.class, () -> sedes.guardar(5, List.of(1L), 9L, "ALMACEN", "admin"));
    }

    @Test
    void comercialGuardaSuTiendaComoTiendaDeVenta() {
        tipos(null, "TIENDA");
        sedes.guardar(5, List.of(2L), null, "COMERCIAL", "admin");
        verify(jdbc).update(contains("INSERT INTO usuario_sede"), eq(5L), eq(2L), eq("admin"));
        verify(jdbc).update(contains("INSERT INTO usuario_tienda"), eq(5L), eq(2L), eq("admin"));
    }

    @Test
    void almacenNoUsaTiendaDeVenta() {
        tipos("ALMACEN", null);
        sedes.guardar(7, List.of(1L), null, "ALMACEN", "admin");
        verify(jdbc).update(contains("DELETE FROM usuario_tienda"), eq(7L));
        verify(jdbc, never()).update(contains("INSERT INTO usuario_tienda"), anyLong(), anyLong(), anyString());
    }
}
