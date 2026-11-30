package pe.indumotos.catalogo.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class TiposMotoTest {
    @Test
    void normalizaNombreIconoYActivoAlCrear() {
        var datos = TiposMoto.validar(new TiposMoto.Datos("  Todo   terreno ", null, null, null), true);
        assertEquals("Todo terreno", datos.nombre());
        assertEquals("bike", datos.icono());
        assertEquals(0, datos.orden());
        assertTrue(datos.activo());
    }

    @Test
    void rechazaNombreCortoIconoInvalidoYOrdenFueraDeRango() {
        assertThrows(ReglaNegocioException.class,
            () -> TiposMoto.validar(new TiposMoto.Datos("A", "bike", 1, true), true));
        assertThrows(ReglaNegocioException.class,
            () -> TiposMoto.validar(new TiposMoto.Datos("Scooter", "<script>", 1, true), true));
        assertThrows(ReglaNegocioException.class,
            () -> TiposMoto.validar(new TiposMoto.Datos("Scooter", "bike", 1000, true), true));
    }

    @Test
    void alEditarExigeIndicarSiEstaActivo() {
        var error = assertThrows(ReglaNegocioException.class,
            () -> TiposMoto.validar(new TiposMoto.Datos("Scooter", "bike", 20, null), false));
        assertEquals(Motivo.INVALIDO, error.motivo());
    }
}
