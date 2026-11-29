package pe.indumotos.application.reportes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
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
 * Rotación de modelos y stock mínimo sugerido (solo lectura).
 *
 * <p>En las entrevistas, el área comercial decide los pedidos según la rotación de cada modelo
 * (alta, mediana o baja), su stock y la venta esperada, y los modelos de alta rotación deben estar
 * en tienda. El umbral exacto de cada nivel no se definió con la empresa: por ahora se usan tercios
 * entre los modelos que vendieron en la ventana elegida.</p>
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

    /** Datos de un modelo antes de clasificarlo. */
    public record Fila(String marca, String modelo, long vendidas, long enAlmacen, long enTienda, long enCamino, long total) {}

    public record ModeloRotacion(String marca, String modelo, Rotacion rotacion, long vendidas, BigDecimal ventaMensual,
        long enAlmacen, long enTienda, long enCamino, long stock, long minimoSugerido, long faltante,
        boolean sinStockEnTienda) {}

    public record Resumen(long alta, long media, long baja, long sinVentas, long alertasTienda, long conFaltante) {}

    public record ReporteRotacion(int dias, LocalDate desde, LocalDate hasta, String criterio, Resumen resumen,
        List<ModeloRotacion> modelos) {}

    private final JdbcTemplate jdbc;

    public RotacionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static int ventana(Integer dias) {
        int valor = dias == null ? 90 : dias;
        if (!VENTANAS.contains(valor))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ventana no válida: usa 30, 60, 90 o 180 días");
        return valor;
    }

    public ReporteRotacion reporte(int dias) {
        LocalDate hasta = jdbc.queryForObject("SELECT CAST(CURRENT_TIMESTAMP AT TIME ZONE '" + ZONA + "' AS DATE)",
            LocalDate.class);
        LocalDate desde = hasta.minusDays(dias - 1L);
        Map<String, long[]> datos = new LinkedHashMap<>();
        Map<String, String[]> nombres = new LinkedHashMap<>();

        // Ventas desde el inicio del primer día de la ventana (hora de Lima).
        jdbc.query("SELECT m.marca,m.modelo,count(*) FROM venta_motocicleta v JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta "
            + "WHERE (v.vendida_en AT TIME ZONE '" + ZONA + "') >= CAST(? AS DATE) GROUP BY m.marca,m.modelo",
            rs -> { fila(datos, nombres, rs.getString(1), rs.getString(2))[0] += rs.getLong(3); }, desde);
        // Stock sin vender según ubicación confirmada; "en camino" = envío sin recepción.
        jdbc.query("SELECT m.marca,m.modelo," +
            "count(*) FILTER (WHERE u.tipo='ALMACEN' AND e.id_envio IS NULL)," +
            "count(*) FILTER (WHERE u.tipo='TIENDA' AND e.id_envio IS NULL)," +
            "count(e.id_envio),count(*) FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL " +
            "WHERE NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta) " +
            "GROUP BY m.marca,m.modelo",
            rs -> {
                long[] f = fila(datos, nombres, rs.getString(1), rs.getString(2));
                f[1] += rs.getLong(3); f[2] += rs.getLong(4); f[3] += rs.getLong(5); f[4] += rs.getLong(6);
            });
        // Modelos activos del catálogo sin stock ni ventas también se muestran (sin ventas).
        jdbc.query("SELECT DISTINCT marca,modelo FROM catalogo_motocicleta WHERE activo",
            rs -> { fila(datos, nombres, rs.getString(1), rs.getString(2)); });

        List<Fila> filas = new ArrayList<>();
        datos.forEach((clave, f) -> filas.add(new Fila(nombres.get(clave)[0], nombres.get(clave)[1], f[0], f[1], f[2], f[3], f[4])));
        List<ModeloRotacion> modelos = clasificar(filas, dias);
        return new ReporteRotacion(dias, desde, hasta, CRITERIO, resumir(modelos), modelos);
    }

    private static long[] fila(Map<String, long[]> datos, Map<String, String[]> nombres, String marca, String modelo) {
        String m = marca == null ? "" : marca.trim(), mo = modelo == null ? "" : modelo.trim();
        String clave = m.toLowerCase(Locale.ROOT) + "|" + mo.toLowerCase(Locale.ROOT);
        nombres.putIfAbsent(clave, new String[]{m, mo});
        return datos.computeIfAbsent(clave, k -> new long[5]);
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
            salida.add(new ModeloRotacion(f.marca(), f.modelo(), r, f.vendidas(), mensual, f.enAlmacen(), f.enTienda(),
                f.enCamino(), f.total(), minimo, faltante, r == Rotacion.ALTA && f.enTienda() == 0));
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
