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

    @Test
    void noAceptaElUsuarioNiPartesDelNombre() {
        assertTrue(PoliticaClave.contieneDatoPersonal("Mendoza-2026!x", "cmendoza", "Carlos Mendoza Ríos"));
        assertTrue(PoliticaClave.contieneDatoPersonal("CMENDOZA#2026a", "cmendoza", "Carlos Mendoza Ríos"));
        assertTrue(PoliticaClave.contieneDatoPersonal("Rios-Clave2026", "cmendoza", "Carlos Mendoza Ríos")); // sin tilde también
        assertFalse(PoliticaClave.contieneDatoPersonal("Kx7#mPq2-Lw9z", "cmendoza", "Carlos Mendoza Ríos"));
        assertFalse(PoliticaClave.contieneDatoPersonal("Ana-2026!xyzw", "ana", "Ana Li")); // palabras de menos de 4 letras no cuentan
        var error = assertThrows(ResponseStatusException.class,
            () -> PoliticaClave.validar("Mendoza-2026!x", "cmendoza", "Carlos Mendoza Ríos"));
        assertEquals(PoliticaClave.MENSAJE_PERSONAL, error.getReason());
    }

    @Test
    void laTemporalVenceALas72Horas() {
        var vence = PoliticaClave.venceTemporal();
        assertTrue(vence.isAfter(java.time.OffsetDateTime.now().plusHours(71)));
        assertFalse(PoliticaClave.vencida(vence));
        assertTrue(PoliticaClave.vencida(java.time.OffsetDateTime.now().minusMinutes(1)));
        assertFalse(PoliticaClave.vencida(null)); // sin fecha (recuperación de emergencia) no vence
    }

    @Test
    void unaCuentaCompartidaNuncaTieneCambioPendiente() {
        assertTrue(PoliticaClave.cambioPendiente(true, "COMERCIAL"));
        assertFalse(PoliticaClave.cambioPendiente(false, "COMERCIAL"));
        assertFalse(PoliticaClave.cambioPendiente(true, "VITRINA")); // dato anterior a la regla o cambio de rol
    }
}
