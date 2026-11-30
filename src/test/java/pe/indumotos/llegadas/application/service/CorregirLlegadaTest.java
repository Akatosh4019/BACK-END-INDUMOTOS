package pe.indumotos.llegadas.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class CorregirLlegadaTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final RegistrarGuiaLlegada imagenes = mock(RegistrarGuiaLlegada.class);
    private final CorregirLlegada servicio = new CorregirLlegada(new pe.indumotos.llegadas.adapter.out.persistence.JdbcCorreccionLlegadaRepository(jdbc));

    @Test
    void exigeMotivoAntesDeRetirar() {
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.retirar(8, "duplicado", "almacen"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verifyNoInteractions(jdbc);
    }

    @Test
    void noBorraFotosCuandoElReemplazoNoTieneImagenes() {
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.reemplazarFotos(8, List.of(), "almacen"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verifyNoInteractions(jdbc, imagenes);
    }
}
