package pe.indumotos.inventario.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FichaAmpliadaTest {

    @Test
    void limpiaTextosYUsaLaEscrituraOficialDeLasOpciones() {
        var ficha = new FichaAmpliada(2026, 150, " automática ", "GASOLINA", "  Unidad de exhibición  ", 3).normalizada();
        assertEquals("Automática", ficha.transmision());
        assertEquals("Gasolina", ficha.combustible());
        assertEquals("Unidad de exhibición", ficha.descripcion());
        assertEquals(3, ficha.version());
    }

    @Test
    void todosLosDatosSonOpcionalesYLosVaciosQuedanComoNull() {
        var ficha = new FichaAmpliada(null, null, "", "  ", "   ", 0).normalizada();
        assertNull(ficha.transmision());
        assertNull(ficha.combustible());
        assertNull(ficha.descripcion());
        assertEquals(FichaAmpliada.vacia(), ficha);
    }

    @Test
    void rechazaValoresFueraDeRango() {
        for (var invalida : new FichaAmpliada[] {
            new FichaAmpliada(1899, null, null, null, null, 0),
            new FichaAmpliada(2101, null, null, null, null, 0),
            new FichaAmpliada(null, 0, null, null, null, 0),
            new FichaAmpliada(null, 5001, null, null, null, 0),
            new FichaAmpliada(null, null, "Secuencial", null, null, 0),
            new FichaAmpliada(null, null, null, "Diésel", null, 0),
            new FichaAmpliada(null, null, null, null, "x".repeat(2001), 0),
            new FichaAmpliada(null, null, null, null, null, -1)}) {
            var error = assertThrows(ReglaNegocioException.class, invalida::normalizada);
            assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
        }
    }

    @Test
    void aceptaLosLimitesDeLosRangos() {
        assertDoesNotThrow(() -> new FichaAmpliada(1900, 1, null, null, "x".repeat(2000), 0).normalizada());
        assertDoesNotThrow(() -> new FichaAmpliada(2100, 5000, "Semiautomática", "Híbrida", null, 0).normalizada());
    }
}
