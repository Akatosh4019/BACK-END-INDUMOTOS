package pe.indumotos.catalogo.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class GestionModelosTest {
    @Test
    void normalizaLaMuestraDeColor() {
        assertEquals("#E24B4A", GestionModelos.normalizarHex(" e24b4a "));
        assertEquals("#1A2433", GestionModelos.normalizarHex("#1a2433"));
        assertNull(GestionModelos.normalizarHex("  "));
        assertThrows(ReglaNegocioException.class, () -> GestionModelos.normalizarHex("rojo"));
        assertThrows(ReglaNegocioException.class, () -> GestionModelos.normalizarHex("#12345"));
    }

    @Test
    void rechazaFotosInvalidasAntesDeTocarLaBase() {
        var fotos = new FotosModelo(new pe.indumotos.catalogo.adapter.out.persistence.JdbcFotosModeloRepository(mock(JdbcTemplate.class)));
        var error = assertThrows(ReglaNegocioException.class,
            () -> fotos.agregar(1L, null, "application/pdf", new byte[]{1, 2, 3}, "admin"));
        assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
    }

    @Test
    void reordenarExigeEnviarCadaFotoUnaSolaVez() {
        var fotos = new FotosModelo(new pe.indumotos.catalogo.adapter.out.persistence.JdbcFotosModeloRepository(mock(JdbcTemplate.class)));
        var error = assertThrows(ReglaNegocioException.class, () -> fotos.reordenar(1L, List.of(5L, 5L)));
        assertEquals(Motivo.INVALIDO, error.motivo());
        assertThrows(ReglaNegocioException.class, () -> fotos.reordenar(1L, null));
    }
}
