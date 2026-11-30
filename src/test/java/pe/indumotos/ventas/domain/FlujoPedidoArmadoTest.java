package pe.indumotos.ventas.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class FlujoPedidoArmadoTest {
    @Test
    void soloSePideArmarUnaMotoEnCajaSinOtroPedido() {
        FlujoPedidoArmado.exigirPedible("EN_CAJA", "DISPONIBLE", false);
        FlujoPedidoArmado.exigirPedible("EN_CAJA", "VENDIDA", false); // se vende en almacén y se arma después
        assertEquals(Motivo.CONFLICTO, assertThrows(ReglaNegocioException.class,
            () -> FlujoPedidoArmado.exigirPedible("ARMADA", "DISPONIBLE", false)).motivo());
        assertThrows(ReglaNegocioException.class, () -> FlujoPedidoArmado.exigirPedible("EN_CAJA", "EN_TRANSITO", false));
        assertThrows(ReglaNegocioException.class, () -> FlujoPedidoArmado.exigirPedible("EN_CAJA", "DISPONIBLE", true));
    }

    @Test
    void terminarExigeConfirmacionYCorregirExigeMotivo() {
        assertTrue(FlujoPedidoArmado.validarCambio("PENDIENTE", "EN_PROCESO", "", false));
        assertFalse(FlujoPedidoArmado.validarCambio("EN_PROCESO", "EN_PROCESO", "", false));
        assertEquals(Motivo.INVALIDO, assertThrows(ReglaNegocioException.class,
            () -> FlujoPedidoArmado.validarCambio("EN_PROCESO", "TERMINADO", "", false)).motivo());
        assertTrue(FlujoPedidoArmado.validarCambio("EN_PROCESO", "TERMINADO", "", true));
        assertThrows(ReglaNegocioException.class, () -> FlujoPedidoArmado.validarCambio("EN_PROCESO", "PENDIENTE", " ", false));
        assertThrows(ReglaNegocioException.class, () -> FlujoPedidoArmado.validarCambio("TERMINADO", "EN_PROCESO", "", false));
        assertTrue(FlujoPedidoArmado.validarCambio("TERMINADO", "EN_PROCESO", "Faltó el espejo", false));
        assertThrows(ReglaNegocioException.class, () -> FlujoPedidoArmado.validarCambio("PENDIENTE", "EN_ESPERA", "x", false));
    }

    @Test
    void cadaEstadoActualizaLaPreparacionDeLaMoto() {
        assertEquals("ARMADA", FlujoPedidoArmado.etapaPreparacion("TERMINADO"));
        assertEquals("EN_ENSAMBLAJE", FlujoPedidoArmado.etapaPreparacion("EN_PROCESO"));
        assertEquals("EN_ESPERA", FlujoPedidoArmado.etapaPreparacion("PENDIENTE"));
        assertEquals("JORGE FLORES", FlujoPedidoArmado.mecanico("  jorge flores "));
    }
}
