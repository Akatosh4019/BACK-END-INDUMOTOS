package pe.indumotos.trabajadores.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HistorialClaveTest {
    @Test
    void usaElOrigenGuardadoODeduceElDeRegistrosAnteriores() {
        assertEquals("PERFIL", UsuarioController.origenClave("PERFIL", "admin", "jflores"));
        assertEquals("ADMINISTRACION", UsuarioController.origenClave(null, "admin", "jflores"));
        assertEquals("PERFIL", UsuarioController.origenClave(null, "jflores", "jflores"));
        assertEquals("RECUPERACION", UsuarioController.origenClave(null, "recuperacion-correo", "jflores"));
    }
}
