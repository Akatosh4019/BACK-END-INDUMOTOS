package pe.indumotos.seguridad.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthIpClienteTest {
    @Test
    void detrasDelProxyInternoUsaLaIpRealDelUsuario() {
        var req = new MockHttpServletRequest();
        req.setRemoteAddr("172.18.0.5");
        req.addHeader("X-Real-IP", "190.40.10.7");
        assertEquals("190.40.10.7", AuthController.ipCliente(req));
    }

    @Test
    void desdeAfueraNoSeConfiaEnElEncabezado() {
        var req = new MockHttpServletRequest();
        req.setRemoteAddr("200.10.10.10");
        req.addHeader("X-Real-IP", "1.2.3.4");
        assertEquals("200.10.10.10", AuthController.ipCliente(req));
        assertNull(AuthController.ipCliente(null));
    }
}
