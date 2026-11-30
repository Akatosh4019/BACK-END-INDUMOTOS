package pe.indumotos.trabajadores.adapter.out.dni;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

class JsonPeConsultaDniTest {

    @Test
    void leeLaRespuestaDeJsonPeYNormalizaLosNombres() {
        var respuesta = Map.<String, Object>of("success", true, "message", "exito", "data", Map.of(
            "numero", "27427864", "nombres", "JOSE PEDRO", "apellido_paterno", "CASTILLO",
            "apellido_materno", "TERRONES", "nombre_completo", "CASTILLO TERRONES, JOSE PEDRO", "codigo_verificacion", 7));
        var persona = JsonPeConsultaDni.desdeRespuesta("27427864", respuesta).orElseThrow();
        assertEquals("Jose Pedro", persona.nombres());
        assertEquals("Castillo", persona.apellidoPaterno());
        assertEquals("Terrones", persona.apellidoMaterno());
        assertEquals("Jose Pedro Castillo Terrones", persona.nombreCompleto());
    }

    @Test
    void sinDatosOConSuccessFalseNoDevuelvePersona() {
        assertTrue(JsonPeConsultaDni.desdeRespuesta("1", Map.of("success", false, "message", "No se encontró DNI")).isEmpty());
        assertTrue(JsonPeConsultaDni.desdeRespuesta("1", null).isEmpty());
        assertTrue(JsonPeConsultaDni.desdeRespuesta("1", Map.of("success", true, "data", Map.of())).isEmpty());
    }

    @Test
    void sinTokenNoEstaConfiguradaYNoConsulta() {
        var consulta = new JsonPeConsultaDni("http://127.0.0.1:9/dni", "  ");
        assertFalse(consulta.configurada());
        assertThrows(ConsultaDni.NoConfigurada.class, () -> consulta.buscar("12345678"));
    }

    @Test
    void capitalizaConPartículasYTildes() {
        assertEquals("María de la Cruz", ConsultaDni.capitalizar("MARÍA DE LA CRUZ"));
        assertEquals("Ñahui", ConsultaDni.capitalizar("ñahui"));
        assertEquals("", ConsultaDni.capitalizar(null));
    }

    @Test
    void validaQueElDniTengaOchoDigitos() {
        assertTrue(ConsultaDni.dniValido("01234567"));
        assertFalse(ConsultaDni.dniValido("1234567"));
        assertFalse(ConsultaDni.dniValido("1234567A"));
        assertFalse(ConsultaDni.dniValido(null));
    }
}
