package pe.indumotos.application.trabajadores;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DatosTrabajadorTest {

    @Test
    void reconoceUnDniDeOchoDigitosAunqueNoSeIndiqueElTipo() {
        var d = DatosTrabajador.documento(null, " 75711318 ");
        assertEquals("DNI", d.tipo());
        assertEquals("75711318", d.numero());
    }

    @Test
    void rechazaUnDniQueNoTieneOchoDigitos() {
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.documento("DNI", "1234567"));
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.documento("DNI", "1234567A"));
    }

    @Test
    void aceptaCarneDeExtranjeriaYPasaporte() {
        assertEquals("CE", DatosTrabajador.documento("ce", "001234567").tipo());
        assertEquals("PASAPORTE", DatosTrabajador.documento("PASAPORTE", "ab12345").tipo());
        assertEquals("AB12345", DatosTrabajador.documento("PASAPORTE", "ab12345").numero());
    }

    @Test
    void sinDocumentoQuedanAmbosVacios() {
        var d = DatosTrabajador.documento("DNI", "  ");
        assertNull(d.tipo());
        assertNull(d.numero());
    }

    @Test
    void rechazaTiposDeDocumentoDesconocidos() {
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.documento("RUC", "20123456789"));
    }

    @Test
    void normalizaYValidaElCorreo() {
        assertEquals("ana.perez@indumotos.pe", DatosTrabajador.correo(" Ana.Perez@Indumotos.PE "));
        assertNull(DatosTrabajador.correo(""));
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.correo("ana@"));
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.correo("sin arroba.pe"));
    }

    @Test
    void validaElTelefono() {
        assertEquals("+51 987 654 321", DatosTrabajador.telefono(" +51 987 654 321 "));
        assertThrows(ResponseStatusException.class, () -> DatosTrabajador.telefono("abc"));
    }

    @Test
    void soloLosRolesDeTiendaNecesitanSede() {
        assertTrue(DatosTrabajador.rolConTienda("COMERCIAL"));
        assertTrue(DatosTrabajador.rolConTienda("FACTURACION"));
        assertFalse(DatosTrabajador.rolConTienda("ALMACEN"));
        assertFalse(DatosTrabajador.rolConTienda("ADMIN"));
    }
}
