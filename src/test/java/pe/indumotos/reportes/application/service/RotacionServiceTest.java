package pe.indumotos.reportes.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.reportes.application.service.RotacionService.Fila;
import pe.indumotos.reportes.application.service.RotacionService.ModeloRotacion;
import pe.indumotos.reportes.application.service.RotacionService.Rotacion;

class RotacionServiceTest {

    private static Map<String, ModeloRotacion> porModelo(List<ModeloRotacion> lista) {
        return lista.stream().collect(Collectors.toMap(ModeloRotacion::modelo, Function.identity()));
    }

    private static Fila fila(String modelo, long vendidas, long enTienda, long total) {
        return new Fila("Ronco", modelo, vendidas, total - enTienda, enTienda, 0, total,
            enTienda == 0 ? List.of("Tienda Puruchuco") : List.of());
    }

    @Test
    void divideEnTerciosLosModelosQueVendieron() {
        var r = porModelo(RotacionService.clasificar(List.of(
            fila("A", 12, 1, 2), fila("B", 9, 1, 1), fila("C", 6, 1, 1),
            fila("D", 4, 1, 1), fila("E", 2, 1, 1), fila("F", 1, 1, 1), fila("G", 0, 0, 3)), 90));
        assertEquals(Rotacion.ALTA, r.get("A").rotacion());
        assertEquals(Rotacion.ALTA, r.get("B").rotacion());
        assertEquals(Rotacion.MEDIA, r.get("C").rotacion());
        assertEquals(Rotacion.MEDIA, r.get("D").rotacion());
        assertEquals(Rotacion.BAJA, r.get("E").rotacion());
        assertEquals(Rotacion.BAJA, r.get("F").rotacion());
        assertEquals(Rotacion.SIN_VENTAS, r.get("G").rotacion());
    }

    @Test
    void losEmpatesCompartenElNivelMasAlto() {
        var r = porModelo(RotacionService.clasificar(List.of(
            fila("A", 5, 1, 1), fila("B", 5, 1, 1), fila("C", 5, 1, 1), fila("D", 1, 1, 1)), 90));
        assertEquals(Rotacion.ALTA, r.get("A").rotacion());
        assertEquals(Rotacion.ALTA, r.get("C").rotacion());
        assertEquals(Rotacion.BAJA, r.get("D").rotacion());
    }

    @Test
    void unSoloModeloConVentasEsDeAltaRotacion() {
        var r = RotacionService.clasificar(List.of(fila("A", 1, 1, 1)), 30);
        assertEquals(Rotacion.ALTA, r.get(0).rotacion());
    }

    @Test
    void elMinimoCubreUnMesDeVentaYCalculaLoQueFalta() {
        // 9 motos en 90 días = 3 al mes; con 1 en stock faltan 2.
        var m = RotacionService.clasificar(List.of(fila("A", 9, 1, 1)), 90).get(0);
        assertEquals(new BigDecimal("3.0"), m.ventaMensual());
        assertEquals(3, m.minimoSugerido());
        assertEquals(2, m.faltante());
        // 1 moto en 90 días redondea hacia arriba: al menos 1 de mínimo.
        var poco = RotacionService.clasificar(List.of(fila("B", 1, 0, 0)), 90).get(0);
        assertEquals(new BigDecimal("0.3"), poco.ventaMensual());
        assertEquals(1, poco.minimoSugerido());
        assertEquals(1, poco.faltante());
    }

    @Test
    void sinVentasNoSugiereMinimoNiFaltante() {
        var m = RotacionService.clasificar(List.of(fila("A", 0, 0, 4)), 90).get(0);
        assertEquals(0, m.minimoSugerido());
        assertEquals(0, m.faltante());
        assertFalse(m.sinStockEnTienda());
    }

    @Test
    void avisaCuandoUnModeloDeAltaRotacionNoTieneStockEnTienda() {
        var r = porModelo(RotacionService.clasificar(List.of(
            fila("A", 10, 0, 3), fila("B", 8, 2, 2), fila("C", 1, 0, 0)), 90));
        assertTrue(r.get("A").sinStockEnTienda());
        assertFalse(r.get("B").sinStockEnTienda());
        assertFalse(r.get("C").sinStockEnTienda(), "solo se avisa para alta rotación");
        assertEquals(1, RotacionService.resumir(List.copyOf(r.values())).alertasTienda());
    }

    @Test
    void indicaEnQueTiendasFaltaUnModeloDeAltaRotacion() {
        var lista = RotacionService.clasificar(List.of(
            new Fila("Honda", "CB 190R", 9, 1, 2, 0, 3, List.of("Tienda norte")),
            new Fila("Bajaj", "Pulsar", 1, 2, 0, 0, 2, List.of("Tienda norte", "Tienda Puruchuco"))), 90);
        var alta = lista.get(0);
        assertEquals(Rotacion.ALTA, alta.rotacion());
        assertTrue(alta.sinStockEnTienda(), "hay stock en una tienda, pero falta en otra");
        assertEquals(List.of("Tienda norte"), alta.tiendasSinStock());
        var baja = lista.get(1);
        assertFalse(baja.sinStockEnTienda());
        assertTrue(baja.tiendasSinStock().isEmpty(), "solo se listan tiendas para alta rotación");
    }

    @Test
    void ordenaPorRotacionYLuegoPorVentas() {
        var lista = RotacionService.clasificar(List.of(
            fila("Z", 0, 0, 1), fila("Y", 1, 1, 1), fila("X", 7, 1, 1), fila("W", 3, 1, 1)), 90);
        assertEquals(List.of("X", "W", "Y", "Z"), lista.stream().map(ModeloRotacion::modelo).toList());
    }

    @Test
    void soloAceptaLasVentanasPrevistas() {
        assertEquals(90, RotacionService.ventana(null));
        assertEquals(30, RotacionService.ventana(30));
        assertEquals(180, RotacionService.ventana(180));
        assertThrows(ResponseStatusException.class, () -> RotacionService.ventana(0));
        assertThrows(ResponseStatusException.class, () -> RotacionService.ventana(365));
    }
}
