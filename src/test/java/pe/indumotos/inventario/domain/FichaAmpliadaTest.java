package pe.indumotos.inventario.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FichaAmpliadaTest {
    private static final int MAXIMO = 2027;
    private static final ReferenciaCatalogo CB190 = ReferenciaCatalogo.de("COMBUSTION", 184, "Mecánica de 5 velocidades");
    private static final ReferenciaCatalogo E_URBAN = ReferenciaCatalogo.de("ELECTRICA", null, "Automática");

    private static FichaAmpliada ficha(Integer anio, Integer cc, String transmision, String combustible) {
        return new FichaAmpliada(anio, cc, transmision, combustible, null, 0);
    }

    @Test
    void limpiaTextosYUsaLaEscrituraOficialDeLasOpciones() {
        var ficha = new FichaAmpliada(2026, 150, " automática ", "GASOLINA", "  Unidad de exhibición  ", 3).normalizada(MAXIMO);
        assertEquals("Automática", ficha.transmision());
        assertEquals("Gasolina", ficha.combustible());
        assertEquals("Unidad de exhibición", ficha.descripcion());
        assertEquals(3, ficha.version());
    }

    @Test
    void todosLosDatosSonOpcionalesYLosVaciosQuedanComoNull() {
        assertEquals(FichaAmpliada.vacia(), new FichaAmpliada(null, null, "", "  ", "   ", 0).normalizada(MAXIMO));
    }

    @Test
    void rechazaValoresFueraDeRango() {
        for (var invalida : new FichaAmpliada[] {
            ficha(1899, null, null, null), ficha(2028, null, null, null),
            ficha(null, 0, null, null), ficha(null, 5001, null, null),
            ficha(null, null, "Secuencial", null), ficha(null, null, null, "Diésel"),
            new FichaAmpliada(null, null, null, null, "x".repeat(2001), 0),
            new FichaAmpliada(null, null, null, null, null, -1)}) {
            var error = assertThrows(ReglaNegocioException.class, () -> invalida.normalizada(MAXIMO));
            assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
        }
    }

    @Test
    void elAnioLlegaHastaElSiguienteAlActual() {
        assertDoesNotThrow(() -> ficha(1900, 1, null, null).normalizada(MAXIMO));
        assertDoesNotThrow(() -> ficha(2027, 5000, "Semiautomática", "Híbrida").normalizada(MAXIMO));
        var error = assertThrows(ReglaNegocioException.class, () -> ficha(2028, null, null, null).normalizada(MAXIMO));
        assertTrue(error.getMessage().contains("2027"));
    }

    @Test
    void unaMotoElectricaNoTieneCilindrada() {
        var error = assertThrows(ReglaNegocioException.class, () -> ficha(null, 150, null, "eléctrica").normalizada(MAXIMO));
        assertTrue(error.getMessage().contains("eléctrica"));
    }

    @Test
    void deduceElTipoDeTransmisionDelTextoDelCatalogo() {
        assertEquals("Manual", CB190.transmisionTipo());
        assertEquals("Semiautomática", ReferenciaCatalogo.de("COMBUSTION", 109, "Semiautomática de 4 velocidades").transmisionTipo());
        assertEquals("Automática", E_URBAN.transmisionTipo());
        assertNull(ReferenciaCatalogo.de(null, null, "CVT").transmisionTipo());
        assertNull(ReferenciaCatalogo.vacia().transmisionTipo());
    }

    @Test
    void loQueDefineElCatalogoNoSePuedeContradecir() {
        assertTrue(ficha(2026, 184, "Manual", "Gasolina").contradiccionCon(CB190).isEmpty());
        assertTrue(ficha(2026, null, null, null).contradiccionCon(CB190).isEmpty());
        assertTrue(ficha(null, 150, null, null).contradiccionCon(CB190).orElseThrow().contains("184 cc"));
        assertTrue(ficha(null, null, "Automática", null).contradiccionCon(CB190).orElseThrow().contains("Mecánica de 5 velocidades"));
        assertTrue(ficha(null, null, null, "Eléctrica").contradiccionCon(CB190).orElseThrow().contains("combustión"));
        assertTrue(ficha(null, null, null, "Gasolina").contradiccionCon(E_URBAN).orElseThrow().contains("eléctrico"));
        assertTrue(ficha(null, 100, null, null).contradiccionCon(E_URBAN).orElseThrow().contains("eléctrico"));
        assertTrue(ficha(null, null, "Automática", "Eléctrica").contradiccionCon(E_URBAN).isEmpty());
        // Un modelo sin ficha técnica no impone nada.
        assertTrue(ficha(2026, 90, "Automática", "Híbrida").contradiccionCon(ReferenciaCatalogo.vacia()).isEmpty());
    }
}
