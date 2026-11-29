package pe.indumotos.application.ventas.solicitudes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class FlujoSolicitudVentaTest {
    @Test
    void elVendedorCancelaUnaPendienteOPideCancelarUnaEnAtencion() {
        assertEquals("CANCELADA", FlujoSolicitudVenta.alCancelar("PENDIENTE"));
        assertEquals("CANCELACION_SOLICITADA", FlujoSolicitudVenta.alCancelar("EN_ATENCION"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alCancelar("VENDIDA"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alCancelar("CANCELACION_SOLICITADA"));
    }

    @Test
    void elEquipoAtiendeRechazaYResuelveCancelaciones() {
        assertEquals("EN_ATENCION", FlujoSolicitudVenta.alAtender("ATENDER", "PENDIENTE"));
        assertEquals("RECHAZADA", FlujoSolicitudVenta.alAtender("RECHAZAR", "EN_ATENCION"));
        assertEquals("CANCELADA", FlujoSolicitudVenta.alAtender("ACEPTAR_CANCELACION", "CANCELACION_SOLICITADA"));
        assertEquals("EN_ATENCION", FlujoSolicitudVenta.alAtender("CONTINUAR", "CANCELACION_SOLICITADA"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alAtender("ATENDER", "EN_ATENCION"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alAtender("RECHAZAR", "VENDIDA"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alAtender("CONTINUAR", "PENDIENTE"));
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.alAtender("BORRAR", "PENDIENTE"));
    }

    @Test
    void preparacionYVentaSoloEnAtencion() {
        FlujoSolicitudVenta.exigirEnAtencion("EN_ATENCION");
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.exigirEnAtencion("CANCELACION_SOLICITADA"));
        FlujoSolicitudVenta.validarPreparacion("ARMADA");
        assertThrows(ResponseStatusException.class, () -> FlujoSolicitudVenta.validarPreparacion("LISTA"));
        assertTrue(FlujoSolicitudVenta.activo("PENDIENTE"));
        assertFalse(FlujoSolicitudVenta.activo("RECHAZADA"));
    }
}
