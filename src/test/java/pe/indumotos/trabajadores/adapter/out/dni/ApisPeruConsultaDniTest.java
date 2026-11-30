package pe.indumotos.trabajadores.adapter.out.dni;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

/** Prueba la llamada real por HTTP contra un servidor local que imita a APIsPERU. */
class ApisPeruConsultaDniTest {
    private HttpServer servidor;
    private final AtomicReference<String> ultimaRuta = new AtomicReference<>();

    private String levantar(int estado, String json) throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/v1/dni", intercambio -> {
            ultimaRuta.set(intercambio.getRequestURI().toString());
            byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, cuerpo.length);
            intercambio.getResponseBody().write(cuerpo);
            intercambio.close();
        });
        servidor.start();
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/api/v1/dni";
    }

    @AfterEach
    void detener() { if (servidor != null) servidor.stop(0); }

    @Test
    void consultaConElTokenEnLaUrlYLeeLosNombres() throws Exception {
        String url = levantar(200, """
            {"dni":"27427864","nombres":"JOSE PEDRO","apellidoPaterno":"CASTILLO","apellidoMaterno":"TERRONES","codVerifica":7}""");
        var persona = new ApisPeruConsultaDni(url, "token-de-prueba").buscar("27427864").orElseThrow();
        assertEquals("/api/v1/dni/27427864?token=token-de-prueba", ultimaRuta.get());
        assertEquals("Jose Pedro Castillo Terrones", persona.nombreCompleto());
    }

    @Test
    void sinResultadosDevuelveVacio() throws Exception {
        String url = levantar(200, "{\"success\":false,\"message\":\"No se encontraron resultados.\"}");
        assertTrue(new ApisPeruConsultaDni(url, "t").buscar("11111111").isEmpty());
    }

    @Test
    void un404EsDniSinResultados() throws Exception {
        String url = levantar(404, "{\"success\":false,\"message\":\"No se encontraron resultados.\"}");
        assertTrue(new ApisPeruConsultaDni(url, "t").buscar("11111111").isEmpty());
    }

    @Test
    void tokenInvalidoOLimiteAgotadoEsProveedorNoDisponible() throws Exception {
        String url = levantar(401, "{\"message\":\"Token invalido\"}");
        assertThrows(ConsultaDni.ProveedorNoDisponible.class, () -> new ApisPeruConsultaDni(url, "t").buscar("27427864"));
    }

    @Test
    void servidorInalcanzableEsProveedorNoDisponible() {
        assertThrows(ConsultaDni.ProveedorNoDisponible.class,
            () -> new ApisPeruConsultaDni("http://127.0.0.1:9/api/v1/dni", "t").buscar("27427864"));
    }

    @Test
    void sinTokenNoEstaConfigurada() {
        assertFalse(new ApisPeruConsultaDni("http://127.0.0.1:9", "").configurada());
    }

    @Test
    void elProveedorSeEligeDesdeElEnv() {
        var config = new ConsultaDniConfig();
        assertInstanceOf(ApisPeruConsultaDni.class, config.consultaDni("apisperu", "t", ""));
        assertInstanceOf(ApisPeruConsultaDni.class, config.consultaDni("", "t", ""));
        assertInstanceOf(JsonPeConsultaDni.class, config.consultaDni("jsonpe", "t", ""));
        assertThrows(IllegalStateException.class, () -> config.consultaDni("otro", "t", ""));
    }
}
