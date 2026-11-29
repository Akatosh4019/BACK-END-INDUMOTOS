package pe.indumotos.application.seguridad;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PoliticaClaveTest {
    @Test
    void exigeLargoMayusculaMinusculaNumeroYSimboloSinEspacios() {
        assertTrue(PoliticaClave.cumple("Temporal-2026!"));
        assertTrue(PoliticaClave.cumple("Ñandú#2026clave"));
        for (String debil : new String[] {"temporal-2026!", "TEMPORAL-2026!", "Temporal-Clave!", "Temporal20261",
            "Temp 2026-ab!", "Te-2026!", "A1-" + "x".repeat(98), null})
            assertFalse(PoliticaClave.cumple(debil), String.valueOf(debil));
    }

    @Test
    void validarDevuelve400ConMensajeClaro() {
        var error = assertThrows(ResponseStatusException.class, () -> PoliticaClave.validar("Indumotos2026"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(PoliticaClave.MENSAJE, error.getReason());
        assertDoesNotThrow(() -> PoliticaClave.validar("Indumotos-2026"));
    }

    @Test
    void soloVitrinaEsCuentaCompartida() {
        assertTrue(PoliticaClave.esCuentaCompartida("VITRINA"));
        for (String rol : new String[] {"ADMIN", "ALMACEN", "COMERCIAL", "FACTURACION", "INVENTARIOS", "ENSAMBLAJE"})
            assertFalse(PoliticaClave.esCuentaCompartida(rol), rol);
    }
}
