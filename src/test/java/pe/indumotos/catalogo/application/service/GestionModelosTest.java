package pe.indumotos.catalogo.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.shared.domain.ReglaNegocioException;

class GestionModelosTest {
    @Test
    void normalizaLaMuestraDeColor() {
        assertEquals("#E24B4A", GestionModelos.normalizarHex(" e24b4a "));
        assertEquals("#1A2433", GestionModelos.normalizarHex("#1a2433"));
        assertNull(GestionModelos.normalizarHex("  "));
        assertThrows(ResponseStatusException.class, () -> GestionModelos.normalizarHex("rojo"));
        assertThrows(ResponseStatusException.class, () -> GestionModelos.normalizarHex("#12345"));
    }

    @Test
    void rechazaFotosInvalidasAntesDeTocarLaBase() {
        var fotos = new FotosModelo(mock(JdbcTemplate.class));
        var error = assertThrows(ReglaNegocioException.class,
            () -> fotos.agregar(1L, null, "application/pdf", new byte[]{1, 2, 3}, "admin"));
        assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
    }

    @Test
    void reordenarExigeEnviarCadaFotoUnaSolaVez() {
        var fotos = new FotosModelo(mock(JdbcTemplate.class));
        var error = assertThrows(ResponseStatusException.class, () -> fotos.reordenar(1L, List.of(5L, 5L)));
        assertEquals(400, error.getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> fotos.reordenar(1L, null));
    }
}
