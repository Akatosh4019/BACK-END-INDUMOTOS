package pe.indumotos.ventas.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class ReglasRegistroVentaTest {
    private static DatosRegistroVenta datos(String comprobante, String precio, String fecha, String entrega) {
        return new DatosRegistroVenta(" GAR-1 ", "", comprobante, "", fecha, "Cliente", new BigDecimal(precio), "Yape", "",
            "987 654 321", "SIXTO", entrega, "", "PENDIENTE");
    }

    @Test
    void validaYRecortaLosCampos() {
        var d = ReglasRegistroVenta.validar(datos("EN_PROCESO", "4800.50", "2026-11-30", "AGENDADO"));
        assertEquals("GAR-1", d.gar());
        assertEquals("GAR-1", ReglasRegistroVenta.comprobante(d)); // sin comprobante actual se usa el GAR
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.validar(datos("CERRADO", "1", "2026-11-30", "AGENDADO")));
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.validar(datos("EN_PROCESO", "1.005", "2026-11-30", "AGENDADO")));
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.validar(datos("EN_PROCESO", "1", "30/11/2026", "AGENDADO")));
    }

    @Test
    void confirmarExigePagoVerificadoYFechaNoFutura() {
        var hoy = LocalDate.parse("2026-11-30");
        var d = ReglasRegistroVenta.validar(datos("FINALIZADO", "100", "2026-11-30", "AGENDADO"));
        ReglasRegistroVenta.exigirConfirmable(d, true, hoy);
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.exigirConfirmable(d, false, hoy));
        var futura = ReglasRegistroVenta.validar(datos("FINALIZADO", "100", "2026-12-01", "AGENDADO"));
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.exigirConfirmable(futura, true, hoy));
    }

    @Test
    void unaVentaConfirmadaConservaPrecioYSoloSaleConVenta() {
        var previo = ReglasRegistroVenta.validar(datos("FINALIZADO", "100", "2026-11-30", "AGENDADO"));
        ReglasRegistroVenta.exigirVentaIntacta(previo, ReglasRegistroVenta.validar(datos("FINALIZADO", "100.00", "2026-11-30", "ENTREGADO")));
        assertEquals(Motivo.CONFLICTO, assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.exigirVentaIntacta(previo,
            ReglasRegistroVenta.validar(datos("FINALIZADO", "101", "2026-11-30", "AGENDADO")))).motivo());
        assertThrows(ReglaNegocioException.class, () -> ReglasRegistroVenta.exigirEntregaCoherente(
            ReglasRegistroVenta.validar(datos("EN_PROCESO", "1", "2026-11-30", "ENVIADO")), false));
    }
}
