package pe.indumotos.ventas.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FlujoSolicitudVentaTest {
    @Test
    void elVendedorCancelaUnaPendienteOPideCancelarUnaEnAtencion() {
        assertEquals("CANCELADA", FlujoSolicitudVenta.alCancelar("PENDIENTE"));
        assertEquals("CANCELACION_SOLICITADA", FlujoSolicitudVenta.alCancelar("EN_ATENCION"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alCancelar("VENDIDA"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alCancelar("CANCELACION_SOLICITADA"));
    }

    @Test
    void elEquipoAtiendeRechazaYResuelveCancelaciones() {
        assertEquals("EN_ATENCION", FlujoSolicitudVenta.alAtender("ATENDER", "PENDIENTE"));
        assertEquals("RECHAZADA", FlujoSolicitudVenta.alAtender("RECHAZAR", "EN_ATENCION"));
        assertEquals("CANCELADA", FlujoSolicitudVenta.alAtender("ACEPTAR_CANCELACION", "CANCELACION_SOLICITADA"));
        assertEquals("EN_ATENCION", FlujoSolicitudVenta.alAtender("CONTINUAR", "CANCELACION_SOLICITADA"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alAtender("ATENDER", "EN_ATENCION"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alAtender("RECHAZAR", "VENDIDA"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alAtender("CONTINUAR", "PENDIENTE"));
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.alAtender("BORRAR", "PENDIENTE"));
    }

    @Test
    void ventaSoloEnAtencionYEdicionSoloPendiente() {
        FlujoSolicitudVenta.exigirEnAtencion("EN_ATENCION");
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.exigirEnAtencion("CANCELACION_SOLICITADA"));
        FlujoSolicitudVenta.exigirEditable("PENDIENTE");
        assertThrows(ReglaNegocioException.class, () -> FlujoSolicitudVenta.exigirEditable("EN_ATENCION"));
        assertTrue(FlujoSolicitudVenta.activo("PENDIENTE"));
        assertFalse(FlujoSolicitudVenta.activo("RECHAZADA"));
    }
}
