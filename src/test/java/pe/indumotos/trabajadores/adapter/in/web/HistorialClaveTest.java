package pe.indumotos.trabajadores.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HistorialClaveTest {
    @Test
    void usaElOrigenGuardadoODeduceElDeRegistrosAnteriores() {
        assertEquals("PERFIL", pe.indumotos.trabajadores.domain.ReglasTrabajador.origenClave("PERFIL", "admin", "jflores"));
        assertEquals("ADMINISTRACION", pe.indumotos.trabajadores.domain.ReglasTrabajador.origenClave(null, "admin", "jflores"));
        assertEquals("PERFIL", pe.indumotos.trabajadores.domain.ReglasTrabajador.origenClave(null, "jflores", "jflores"));
        assertEquals("RECUPERACION", pe.indumotos.trabajadores.domain.ReglasTrabajador.origenClave(null, "recuperacion-correo", "jflores"));
    }
}
