package pe.indumotos.application.reportes;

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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Rotación de modelos y stock mínimo sugerido (solo lectura), de toda la empresa o de una tienda.
 *
 * <p>En las entrevistas, el área comercial decide los pedidos según la rotación de cada modelo
 * (alta, mediana o baja), su stock y la venta esperada, y los modelos de alta rotación deben estar
 * en tienda "sí o sí". El umbral exacto de cada nivel no se definió con la empresa: por ahora se usan
 * tercios entre los modelos que vendieron en la ventana elegida.</p>
 */
@Service
public class RotacionService {
    private static final String ZONA = "America/Lima";
    /** Ventanas permitidas en días. */
    public static final Set<Integer> VENTANAS = Set.of(30, 60, 90, 180);
    /** El mínimo sugerido cubre un mes de venta. */
    static final int DIAS_COBERTURA = 30;
    public static final String CRITERIO = "Criterio inicial por confirmar con la empresa: los modelos que vendieron se dividen "
        + "en tres grupos iguales (alta, media y baja rotación). El mínimo sugerido cubre un mes de venta.";

    public enum Rotacion { ALTA, MEDIA, BAJA, SIN_VENTAS }

    /**
     * Datos de un modelo antes de clasificarlo. {@code tiendasSinStock}: tiendas donde no hay ninguna
     * unidad ni una en camino; solo se avisa si el modelo resulta de alta rotación.
     */
    public record Fila(String marca, String modelo, long vendidas, long enAlmacen, long enTienda, long enCamino, long total,
        List<String> tiendasSinStock) {}

    public record ModeloRotacion(String marca, String modelo, Rotacion rotacion, long vendidas, BigDecimal ventaMensual,
        long enAlmacen, long enTienda, long enCamino, long otrasSedes, long stock, long minimoSugerido, long faltante,
        boolean sinStockEnTienda, List<String> tiendasSinStock) {}

    public record Resumen(long alta, long media, long baja, long sinVentas, long alertasTienda, long conFaltante) {}

    public record Tienda(long id, String nombre) {}

    /** {@code tienda} es null cuando el reporte es de toda la empresa. */
    public record ReporteRotacion(int dias, LocalDate desde, LocalDate hasta, Tienda tienda, List<Tienda> tiendas,
        String criterio, Resumen resumen, List<ModeloRotacion> modelos) {}

    private final JdbcTemplate jdbc;

    public RotacionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static int ventana(Integer dias) {
        int valor = dias == null ? 90 : dias;
        if (!VENTANAS.contains(valor))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ventana no válida: usa 30, 60, 90 o 180 días");
        return valor;
    }

    /** Acumula los números de un modelo: en total y por tienda. */
    private static final class Datos {
        final String marca, modelo;
        long vendidas, enAlmacen, enTienda, enCamino, total;
        final Map<Long, Long> ventasTienda = new HashMap<>(), stockTienda = new HashMap<>(), caminoTienda = new HashMap<>();
        Datos(String marca, String modelo) { this.marca = marca; this.modelo = modelo; }
    }

    public ReporteRotacion reporte(int dias) { return reporte(dias, null); }

    public ReporteRotacion reporte(int dias, Long tiendaId) {
        List<Tienda> tiendas = jdbc.query("SELECT id_ubicacion,nombre FROM ubicacion WHERE tipo='TIENDA' AND activo ORDER BY nombre",
            (rs, n) -> new Tienda(rs.getLong(1), rs.getString(2)));
        Tienda elegida = null;
        if (tiendaId != null) {
            elegida = tiendas.stream().filter(t -> t.id() == tiendaId).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige una tienda activa"));
        }
        LocalDate hasta = jdbc.queryForObject("SELECT CAST(CURRENT_TIMESTAMP AT TIME ZONE '" + ZONA + "' AS DATE)",
            LocalDate.class);
        LocalDate desde = hasta.minusDays(dias - 1L);
        Map<String, Datos> datos = new LinkedHashMap<>();

        // Ventas desde el inicio del primer día de la ventana (hora de Lima), por tienda.
        jdbc.query("SELECT m.marca,m.modelo,v.id_tienda,count(*) FROM venta_motocicleta v JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta "
            + "WHERE (v.vendida_en AT TIME ZONE '" + ZONA + "') >= CAST(? AS DATE) GROUP BY m.marca,m.modelo,v.id_tienda",
            rs -> {
                Datos d = datos(datos, rs.getString(1), rs.getString(2));
                d.vendidas += rs.getLong(4); d.ventasTienda.merge(rs.getLong(3), rs.getLong(4), Long::sum);
            }, desde);
        // Stock sin vender según la ubicación confirmada; "en camino" = envío sin recepción, hacia su destino.
        jdbc.query("SELECT m.marca,m.modelo,u.tipo,a.id_ubicacion,e.id_destino,count(*) FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL " +
            "WHERE NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta) " +
            "GROUP BY m.marca,m.modelo,u.tipo,a.id_ubicacion,e.id_destino",
            rs -> {
                Datos d = datos(datos, rs.getString(1), rs.getString(2));
                long n = rs.getLong(6), destino = rs.getLong(5);
                boolean enviada = !rs.wasNull();
                d.total += n;
                if (enviada) { d.enCamino += n; d.caminoTienda.merge(destino, n, Long::sum); }
                else if ("ALMACEN".equals(rs.getString(3))) d.enAlmacen += n;
                else if ("TIENDA".equals(rs.getString(3))) { d.enTienda += n; d.stockTienda.merge(rs.getLong(4), n, Long::sum); }
            });
        // Modelos activos del catálogo sin stock ni ventas también se muestran (sin ventas).
        jdbc.query("SELECT DISTINCT marca,modelo FROM catalogo_motocicleta WHERE activo",
            rs -> { datos(datos, rs.getString(1), rs.getString(2)); });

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
            // Taller, despacho u otra sede: lo que el total tiene y no está en almacén, tienda ni en camino.
            // En el reporte de una tienda el total es solo de esa tienda, así que queda en 0.
            long otras = Math.max(0, f.total() - f.enAlmacen() - f.enTienda() - f.enCamino());
            salida.add(new ModeloRotacion(f.marca(), f.modelo(), r, f.vendidas(), mensual, f.enAlmacen(), f.enTienda(),
                f.enCamino(), otras, f.total(), minimo, faltante, !sinStock.isEmpty(), sinStock));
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
