package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import org.springframework.web.server.ResponseStatusException;

class SedesTrabajadorTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final SedesTrabajador sedes = new SedesTrabajador(jdbc);

    @SuppressWarnings("unchecked")
    private void tipos(String tipo1, String tipo2) {
        when(jdbc.query(contains("SELECT tipo FROM ubicacion"), any(ResultSetExtractor.class), eq(1L))).thenReturn(tipo1);
        when(jdbc.query(contains("SELECT tipo FROM ubicacion"), any(ResultSetExtractor.class), eq(2L))).thenReturn(tipo2);
    }

    @Test
    void unTrabajadorQueNoEsAdministradorNecesitaAlMenosUnaSede() {
        var e = assertThrows(ResponseStatusException.class, () -> sedes.guardar(5, List.of(), null, "ALMACEN", "admin"));
        assertTrue(e.getReason().contains("al menos una sede"));
    }

    @Test
    void administracionPuedeQuedarSinSede() {
        assertTrue(sedes.guardar(1, List.of(), null, "ADMIN", "admin").isEmpty());
    }

    @Test
    void laPrincipalDebeSerUnaDeSusSedes() {
        assertThrows(ResponseStatusException.class, () -> sedes.guardar(5, List.of(1L, 2L), 9L, "ALMACEN", "admin"));
    }

    @Test
    void comercialSoloPuedeTenerTiendas() {
        tipos("TIENDA", "ALMACEN");
        var e = assertThrows(ResponseStatusException.class, () -> sedes.guardar(5, List.of(1L, 2L), 1L, "COMERCIAL", "admin"));
        assertTrue(e.getReason().contains("solo puede trabajar en tiendas"));
    }

    @Test
    void rechazaSedesInactivasOInexistentes() {
        tipos(null, "TIENDA");
        assertThrows(ResponseStatusException.class, () -> sedes.guardar(5, List.of(1L), null, "ALMACEN", "admin"));
    }

    @Test
    void comercialConDosTiendasGuardaAmbasYLaPrincipalComoTienda() {
        tipos("TIENDA", "TIENDA");
        sedes.guardar(5, List.of(1L, 2L), 2L, "COMERCIAL", "admin");
        verify(jdbc).update(contains("INSERT INTO usuario_sede"), eq(5L), eq(1L), eq(false), eq("admin"));
        verify(jdbc).update(contains("INSERT INTO usuario_sede"), eq(5L), eq(2L), eq(true), eq("admin"));
        verify(jdbc).update(contains("INSERT INTO usuario_tienda"), eq(5L), eq(2L), eq("admin"));
    }

    @Test
    void almacenConVariasSedesNoUsaTiendaPrincipal() {
        tipos("ALMACEN", "TIENDA");
        sedes.guardar(7, List.of(1L, 2L), null, "ALMACEN", "admin");
        verify(jdbc).update(contains("DELETE FROM usuario_tienda"), eq(7L));
        verify(jdbc, never()).update(contains("INSERT INTO usuario_tienda"), anyLong(), anyLong(), anyString());
    }
}
