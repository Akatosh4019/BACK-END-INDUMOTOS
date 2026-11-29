package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ComposicionClaveTest {
    @Test
    void exigeMayusculaMinusculaNumeroYSimboloSinEspacios() {
        assertTrue(ComposicionClave.cumple("Temporal-2026!"));
        assertTrue(ComposicionClave.cumple("Ñandú#2026clave"));
        for (String debil : new String[] {"temporal-2026!", "TEMPORAL-2026!", "Temporal-Clave!", "Temporal20261", "Temp 2026-ab!", null})
            assertFalse(ComposicionClave.cumple(debil), String.valueOf(debil));
    }
}
