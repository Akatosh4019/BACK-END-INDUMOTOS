package pe.indumotos.application.catalogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class FichaTecnicaTest {
    private static FichaTecnica combustion(Integer cc) {
        return new FichaTecnica(" combustion ", 2L, cc, new BigDecimal("120"), new BigDecimal("18.5"),
            null, null, null, null, " Mecánica 5 cambios ", " Disco ", "  ", "1 año o 12 000 km", true, 10);
    }

    @Test
    void normalizaMotorizacionYTextosDeUnaMotoACombustion() {
        var ficha = combustion(250).normalizada();
        assertEquals("COMBUSTION", ficha.motorizacion());
        assertEquals("Mecánica 5 cambios", ficha.transmision());
        assertEquals("Disco", ficha.frenoDelantero());
        assertNull(ficha.frenoTrasero());
        assertTrue(ficha.destacado());
    }

    @Test
    void rechazaDatosDeBateriaEnUnaMotoACombustion() {
        var ficha = new FichaTecnica("COMBUSTION", null, 150, null, null, 500, null, null, null,
            null, null, null, null, false, 0);
        var error = assertThrows(ResponseStatusException.class, ficha::normalizada);
        assertEquals(400, error.getStatusCode().value());
        assertTrue(error.getReason().contains("combustión"));
    }

    @Test
    void rechazaCilindradaEnUnaMotoElectrica() {
        var ficha = new FichaTecnica("ELECTRICA", null, 110, null, null, 1500, 60, "Litio 60V 20Ah",
            new BigDecimal("6"), null, null, null, null, false, 0);
        var error = assertThrows(ResponseStatusException.class, ficha::normalizada);
        assertTrue(error.getReason().contains("eléctrica"));
    }

    @Test
    void aceptaUnaMotoElectricaCompleta() {
        var ficha = new FichaTecnica("electrica", 1L, null, null, null, 1500, 60, " Litio 60V 20Ah ",
            new BigDecimal("6.5"), "Automática", "Disco", "Tambor", "1 año", false, 0).normalizada();
        assertEquals("ELECTRICA", ficha.motorizacion());
        assertEquals("Litio 60V 20Ah", ficha.bateria());
    }

    @Test
    void validaRangosYMotorizacionDesconocida() {
        assertThrows(ResponseStatusException.class, () -> combustion(10).normalizada());
        assertThrows(ResponseStatusException.class, () -> combustion(2500).normalizada());
        assertThrows(ResponseStatusException.class, () -> new FichaTecnica("DIESEL", null, null, null, null,
            null, null, null, null, null, null, null, null, false, 0).normalizada());
        assertThrows(ResponseStatusException.class, () -> new FichaTecnica(null, null, null, BigDecimal.ZERO,
            null, null, null, null, null, null, null, null, null, false, 0).normalizada());
        assertThrows(ResponseStatusException.class, () -> new FichaTecnica(null, null, null, null, null,
            null, null, null, null, null, null, null, null, false, 1000).normalizada());
    }

    @Test
    void permiteDejarLaFichaSinMotorizacionMientrasSeCompleta() {
        var ficha = new FichaTecnica(null, null, null, null, null, null, null, null, null,
            null, null, null, null, false, 0).normalizada();
        assertNull(ficha.motorizacion());
    }
}
