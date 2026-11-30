package pe.indumotos.reportes.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Modelo;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Periodo;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Punto;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.ReporteVentas;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Stock;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Sede;
import pe.indumotos.reportes.application.port.in.RotacionUseCase.Tienda;
import pe.indumotos.reportes.application.port.out.ReportesRepository;

@Repository
public class JdbcReportesRepository implements ReportesRepository {
    private static final String ZONA = "America/Lima";
    private final JdbcTemplate jdbc;

    public JdbcReportesRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public ReporteVentas ventas(Periodo p) {
        // Inicio del periodo en hora de Lima: hoy y los días/meses anteriores completos.
        String inicio = "(date_trunc('" + p.unidad() + "', CURRENT_TIMESTAMP AT TIME ZONE '" + ZONA + "') - interval '"
            + p.intervalo() + "' + interval '1 " + p.unidad() + "')";
        String enPeriodo = " (v.vendida_en AT TIME ZONE '" + ZONA + "') >= " + inicio + " ";

        var resumen = jdbc.queryForObject("SELECT count(*), coalesce(sum(importe),0) FROM venta_motocicleta v WHERE"
            + enPeriodo, (rs, n) -> new Object[]{rs.getLong(1), rs.getBigDecimal(2)});
        LocalDate desde = jdbc.queryForObject("SELECT CAST(" + inicio + " AS DATE)", LocalDate.class);
        LocalDate hasta = hoy();

        String porModelo = "SELECT m.marca,m.modelo,count(*),sum(v.importe) FROM venta_motocicleta v " +
            "JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta WHERE" + enPeriodo + "GROUP BY m.marca,m.modelo ";
        List<Modelo> mas = jdbc.query(porModelo + "ORDER BY count(*) DESC, sum(v.importe) DESC, m.marca, m.modelo LIMIT 5",
            (rs, n) -> new Modelo(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getBigDecimal(4)));
        // Los menos vendidos incluyen modelos activos del catálogo o con stock que no vendieron nada.
        List<Modelo> menos = jdbc.query("WITH ventas AS (" + porModelo + "), modelos AS (" +
            "SELECT DISTINCT marca,modelo FROM catalogo_motocicleta WHERE activo UNION " +
            "SELECT DISTINCT m.marca,m.modelo FROM motocicleta m WHERE NOT EXISTS " +
            "(SELECT 1 FROM venta_motocicleta x WHERE x.id_motocicleta=m.id_motocicleta)) " +
            "SELECT o.marca,o.modelo,coalesce(v.count,0),coalesce(v.sum,0) FROM modelos o " +
            "LEFT JOIN ventas v ON lower(v.marca)=lower(o.marca) AND lower(v.modelo)=lower(o.modelo) " +
            "ORDER BY 3, o.marca, o.modelo LIMIT 5",
            (rs, n) -> new Modelo(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getBigDecimal(4)));
        var tiendas = jdbc.query("SELECT t.nombre,count(*),sum(v.importe) FROM venta_motocicleta v " +
            "JOIN ubicacion t ON t.id_ubicacion=v.id_tienda WHERE" + enPeriodo +
            "GROUP BY t.nombre ORDER BY count(*) DESC, t.nombre",
            (rs, n) -> new pe.indumotos.reportes.application.port.in.ReportesUseCase.Tienda(rs.getString(1), rs.getLong(2),
                rs.getBigDecimal(3)));
        List<Punto> serie = jdbc.query("SELECT CAST(g AS DATE), count(v.id_venta) FROM generate_series(" + inicio +
            ", date_trunc('" + p.unidad() + "', CURRENT_TIMESTAMP AT TIME ZONE '" + ZONA + "'), interval '1 " + p.unidad() +
            "') g LEFT JOIN venta_motocicleta v ON date_trunc('" + p.unidad() + "', v.vendida_en AT TIME ZONE '" + ZONA +
            "')=g GROUP BY g ORDER BY g", (rs, n) -> new Punto(rs.getObject(1, LocalDate.class), rs.getLong(2)));
        List<Stock> stock = jdbc.query("SELECT m.marca,m.modelo,count(*)," +
            "count(*) FILTER (WHERE u.tipo='ALMACEN' AND e.id_envio IS NULL)," +
            "count(*) FILTER (WHERE u.tipo='TIENDA' AND e.id_envio IS NULL)," +
            "count(e.id_envio)," +
            "count(*) FILTER (WHERE e.id_envio IS NULL AND (u.tipo IS NULL OR u.tipo NOT IN ('ALMACEN','TIENDA'))) FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL " +
            "WHERE NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta) " +
            "GROUP BY m.marca,m.modelo ORDER BY count(*) DESC, m.marca, m.modelo",
            (rs, n) -> new Stock(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4), rs.getLong(5),
                rs.getLong(6), rs.getLong(7)));
        // Por sede: lo que está físicamente en cada una y lo que va en camino hacia ella (sin vender).
        List<Sede> porSede = jdbc.query("WITH libres AS (SELECT m.id_motocicleta,a.id_ubicacion,e.id_destino FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL " +
            "WHERE NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta)), " +
            "cuenta AS (SELECT id_ubicacion AS sede,1 AS en_sede,0 AS llegando FROM libres WHERE id_destino IS NULL " +
            "UNION ALL SELECT id_destino,0,1 FROM libres WHERE id_destino IS NOT NULL) " +
            "SELECT coalesce(u.nombre,'Sin ubicación confirmada'),coalesce(u.tipo,'-'),sum(c.en_sede),sum(c.llegando) " +
            "FROM cuenta c LEFT JOIN ubicacion u ON u.id_ubicacion=c.sede GROUP BY u.nombre,u.tipo " +
            "ORDER BY CASE WHEN u.tipo IS NULL THEN 3 WHEN u.tipo='ALMACEN' THEN 0 WHEN u.tipo='TIENDA' THEN 1 ELSE 2 END, u.nombre",
            (rs, n) -> new Sede(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
        return new ReporteVentas(p.name(), desde, hasta, (Long) resumen[0], (BigDecimal) resumen[1],
            mas, menos, tiendas, serie, stock, porSede);
    }

    @Override
    public List<Tienda> tiendasActivas() {
        return jdbc.query("SELECT id_ubicacion,nombre FROM ubicacion WHERE tipo='TIENDA' AND activo ORDER BY nombre",
            (rs, n) -> new Tienda(rs.getLong(1), rs.getString(2)));
    }

    @Override
    public LocalDate hoy() {
        return jdbc.queryForObject("SELECT CAST(CURRENT_TIMESTAMP AT TIME ZONE '" + ZONA + "' AS DATE)", LocalDate.class);
    }

    @Override
    public List<VentaModelo> ventasDesde(LocalDate desde) {
        // Ventas desde el inicio del primer día de la ventana (hora de Lima), por tienda.
        return jdbc.query("SELECT m.marca,m.modelo,v.id_tienda,count(*) FROM venta_motocicleta v JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta "
            + "WHERE (v.vendida_en AT TIME ZONE '" + ZONA + "') >= CAST(? AS DATE) GROUP BY m.marca,m.modelo,v.id_tienda",
            (rs, n) -> new VentaModelo(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)), desde);
    }

    @Override
    public List<StockModelo> stockSinVender() {
        // Stock sin vender según la ubicación confirmada; "en camino" = envío sin recepción, hacia su destino.
        return jdbc.query("SELECT m.marca,m.modelo,u.tipo,a.id_ubicacion,e.id_destino,count(*) FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta AND e.recibido_en IS NULL " +
            "WHERE NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta) " +
            "GROUP BY m.marca,m.modelo,u.tipo,a.id_ubicacion,e.id_destino",
            (rs, n) -> new StockModelo(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                rs.getObject(5, Long.class), rs.getLong(6)));
    }

    @Override
    public List<MarcaModelo> modelosActivos() {
        return jdbc.query("SELECT DISTINCT marca,modelo FROM catalogo_motocicleta WHERE activo",
            (rs, n) -> new MarcaModelo(rs.getString(1), rs.getString(2)));
    }
}
