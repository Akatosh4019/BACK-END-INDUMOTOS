package pe.indumotos.reportes.application.service;

import pe.indumotos.reportes.application.port.in.RotacionUseCase;
import pe.indumotos.reportes.application.port.out.ReportesRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Rotación de modelos y stock mínimo sugerido (solo lectura), de toda la empresa o de una tienda.
 *
 * <p>En las entrevistas, el área comercial decide los pedidos según la rotación de cada modelo
 * (alta, mediana o baja), su stock y la venta esperada, y los modelos de alta rotación deben estar
 * en tienda "sí o sí". El umbral exacto de cada nivel no se definió con la empresa: por ahora se usan
 * tercios entre los modelos que vendieron en la ventana elegida.</p>
 */
@Service
public class RotacionService implements RotacionUseCase {
    /** Ventanas permitidas en días. */
    public static final Set<Integer> VENTANAS = Set.of(30, 60, 90, 180);
    /** El mínimo sugerido cubre un mes de venta. */
    static final int DIAS_COBERTURA = 30;
    public static final String CRITERIO = "Criterio inicial por confirmar con la empresa: los modelos que vendieron se dividen "
        + "en tres grupos iguales (alta, media y baja rotación). El mínimo sugerido cubre un mes de venta.";

    private final ReportesRepository reportes;

    public RotacionService(ReportesRepository reportes) { this.reportes = reportes; }

    public static int ventana(Integer dias) {
        int valor = dias == null ? 90 : dias;
        if (!VENTANAS.contains(valor))
            throw ReglaNegocioException.invalido("Ventana no válida: usa 30, 60, 90 o 180 días");
        return valor;
    }

    /** Acumula los números de un modelo: en total y por tienda. */
    private static final class Datos {
        final String marca, modelo;
        long vendidas, enAlmacen, enTienda, enCamino, total;
        final Map<Long, Long> ventasTienda = new HashMap<>(), stockTienda = new HashMap<>(), caminoTienda = new HashMap<>();
        Datos(String marca, String modelo) { this.marca = marca; this.modelo = modelo; }
    }

    @Override
    public ReporteRotacion reporte(Integer dias, Long tiendaId) {
        return reporte(ventana(dias), tiendaId);
    }

    public ReporteRotacion reporte(int dias) { return reporte(dias, null); }

    public ReporteRotacion reporte(int dias, Long tiendaId) {
        List<Tienda> tiendas = reportes.tiendasActivas();
        Tienda elegida = null;
        if (tiendaId != null) {
            elegida = tiendas.stream().filter(t -> t.id() == tiendaId).findFirst()
                .orElseThrow(() -> ReglaNegocioException.invalido("Elige una tienda activa"));
        }
        LocalDate hasta = reportes.hoy();
        LocalDate desde = hasta.minusDays(dias - 1L);
        Map<String, Datos> datos = new LinkedHashMap<>();

        for (var v : reportes.ventasDesde(desde)) {
            Datos d = datos(datos, v.marca(), v.modelo());
            d.vendidas += v.cantidad(); d.ventasTienda.merge(v.tiendaId(), v.cantidad(), Long::sum);
        }
        for (var st : reportes.stockSinVender()) {
            Datos d = datos(datos, st.marca(), st.modelo());
            long n = st.cantidad();
            d.total += n;
            if (st.destinoEnvio() != null) { d.enCamino += n; d.caminoTienda.merge(st.destinoEnvio(), n, Long::sum); }
            else if ("ALMACEN".equals(st.tipoUbicacion())) d.enAlmacen += n;
            else if ("TIENDA".equals(st.tipoUbicacion())) { d.enTienda += n; d.stockTienda.merge(st.ubicacionId(), n, Long::sum); }
        }
        // Modelos activos del catálogo sin stock ni ventas también se muestran (sin ventas).
        for (var m : reportes.modelosActivos()) datos(datos, m.marca(), m.modelo());

        List<Fila> filas = new ArrayList<>();
        for (Datos d : datos.values()) filas.add(elegida == null ? filaEmpresa(d, tiendas) : filaTienda(d, elegida));
        List<ModeloRotacion> modelos = clasificar(filas, dias);
        return new ReporteRotacion(dias, desde, hasta, elegida, tiendas, CRITERIO, resumir(modelos), modelos);
    }

    /** Toda la empresa: avisa en qué tiendas falta el modelo (sin unidades ni envíos en camino). */
    private static Fila filaEmpresa(Datos d, List<Tienda> tiendas) {
        List<String> sinStock = tiendas.stream()
            .filter(t -> d.stockTienda.getOrDefault(t.id(), 0L) == 0 && d.caminoTienda.getOrDefault(t.id(), 0L) == 0)
            .map(Tienda::nombre).toList();
        return new Fila(d.marca, d.modelo, d.vendidas, d.enAlmacen, d.enTienda, d.enCamino, d.total, sinStock);
    }

    /**
     * Una tienda: ventas y stock de esa tienda; "en camino" son los envíos hacia ella. El almacén se muestra
     * como referencia para reponer, pero el faltante se calcula con lo que la tienda tiene o va a recibir.
     */
    private static Fila filaTienda(Datos d, Tienda t) {
        long enTienda = d.stockTienda.getOrDefault(t.id(), 0L), enCamino = d.caminoTienda.getOrDefault(t.id(), 0L);
        return new Fila(d.marca, d.modelo, d.ventasTienda.getOrDefault(t.id(), 0L), d.enAlmacen, enTienda, enCamino,
            enTienda + enCamino, enTienda + enCamino == 0 ? List.of(t.nombre()) : List.of());
    }

    private static Datos datos(Map<String, Datos> datos, String marca, String modelo) {
        String m = marca == null ? "" : marca.trim(), mo = modelo == null ? "" : modelo.trim();
        return datos.computeIfAbsent(m.toLowerCase(Locale.ROOT) + "|" + mo.toLowerCase(Locale.ROOT), k -> new Datos(m, mo));
    }

    /**
     * Clasifica por tercios entre los modelos que vendieron. Los empates comparten el nivel más alto:
     * la posición de un modelo es cuántos modelos vendieron estrictamente más que él.
     */
    public static List<ModeloRotacion> clasificar(List<Fila> filas, int dias) {
        List<Long> ventas = filas.stream().map(Fila::vendidas).filter(v -> v > 0).toList();
        int conVentas = ventas.size();
        int corteAlta = (int) Math.ceil(conVentas / 3.0), corteMedia = (int) Math.ceil(conVentas * 2 / 3.0);
        List<ModeloRotacion> salida = new ArrayList<>();
        for (Fila f : filas) {
            Rotacion r;
            if (f.vendidas() <= 0) r = Rotacion.SIN_VENTAS;
            else {
                long posicion = ventas.stream().filter(v -> v > f.vendidas()).count();
                r = posicion < corteAlta ? Rotacion.ALTA : posicion < corteMedia ? Rotacion.MEDIA : Rotacion.BAJA;
            }
            BigDecimal mensual = BigDecimal.valueOf(f.vendidas() * (long) DIAS_COBERTURA)
                .divide(BigDecimal.valueOf(dias), 1, RoundingMode.HALF_UP);
            long minimo = f.vendidas() <= 0 ? 0 : (f.vendidas() * DIAS_COBERTURA + dias - 1) / dias;
            long faltante = Math.max(0, minimo - f.total());
            List<String> sinStock = r == Rotacion.ALTA && f.tiendasSinStock() != null ? f.tiendasSinStock() : List.of();
            salida.add(new ModeloRotacion(f.marca(), f.modelo(), r, f.vendidas(), mensual, f.enAlmacen(), f.enTienda(),
                f.enCamino(), Math.max(0, f.total() - f.enAlmacen() - f.enTienda() - f.enCamino()), f.total(), minimo, faltante, !sinStock.isEmpty(), sinStock));
        }
        salida.sort(Comparator.comparing(ModeloRotacion::rotacion)
            .thenComparing(ModeloRotacion::vendidas, Comparator.reverseOrder())
            .thenComparing(m -> m.marca().toLowerCase(Locale.ROOT))
            .thenComparing(m -> m.modelo().toLowerCase(Locale.ROOT)));
        return salida;
    }

    static Resumen resumir(List<ModeloRotacion> modelos) {
        return new Resumen(
            modelos.stream().filter(m -> m.rotacion() == Rotacion.ALTA).count(),
            modelos.stream().filter(m -> m.rotacion() == Rotacion.MEDIA).count(),
            modelos.stream().filter(m -> m.rotacion() == Rotacion.BAJA).count(),
            modelos.stream().filter(m -> m.rotacion() == Rotacion.SIN_VENTAS).count(),
            modelos.stream().filter(ModeloRotacion::sinStockEnTienda).count(),
            modelos.stream().filter(m -> m.faltante() > 0).count());
    }
}
