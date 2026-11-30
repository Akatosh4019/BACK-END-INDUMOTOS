package pe.indumotos.ventas.adapter.out.persistence;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.out.VentaRepository;
import pe.indumotos.ventas.domain.MotoEnTienda;
import pe.indumotos.ventas.domain.TiendaResumen;
import pe.indumotos.ventas.domain.VentaRegistrada;

/** Adaptador de salida: ventas, stock por tienda y tienda de cada cuenta en PostgreSQL. */
@Repository
public class JdbcVentaRepository implements VentaRepository {
    /** Moto ofrecible: no vendida, no en tránsito, no bloqueada y sin diferencia de datos pendiente (misma regla que Inventario). */
    private static final String OFRECIBLE =
        "NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=%1$s) " +
        "AND NOT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta e WHERE e.id_motocicleta=%1$s AND e.recibido_en IS NULL) " +
        "AND coalesce((SELECT d.estado FROM disponibilidad_evento d WHERE d.id_motocicleta=%1$s " +
        "ORDER BY d.id_evento DESC LIMIT 1),'HABILITADA') <> 'BLOQUEADA' " +
        "AND NOT EXISTS(SELECT 1 FROM diferencia_datos f WHERE f.id_motocicleta=%1$s AND f.estado='PENDIENTE')";
    private static final String STOCK = " FROM motocicleta m JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
        "WHERE a.id_ubicacion=? AND " + OFRECIBLE.formatted("m.id_motocicleta");

    private final JdbcTemplate jdbc;

    public JdbcVentaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<TiendaResumen> compania() {
        return jdbc.query("SELECT t.id_ubicacion,t.nombre," +
            "(SELECT count(*) FROM motocicleta_ubicacion_actual a WHERE a.id_ubicacion=t.id_ubicacion AND " +
            OFRECIBLE.formatted("a.id_motocicleta") + ")," +
            "(SELECT count(*) FROM venta_motocicleta v WHERE v.id_tienda=t.id_ubicacion) " +
            "FROM ubicacion t WHERE t.tipo='TIENDA' AND t.activo ORDER BY t.nombre",
            (rs, n) -> new TiendaResumen(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
    }

    @Override
    public Optional<CuentaTienda> cuentaTienda(String usuario) {
        return jdbc.query("SELECT r.codigo,ut.id_tienda FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            (rs, n) -> new CuentaTienda(rs.getString(1), rs.getObject(2, Long.class)), usuario).stream().findFirst();
    }

    @Override
    public boolean tieneSede(String usuario, long tiendaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM usuario_sede s JOIN usuario u " +
            "ON u.id_usuario=s.id_usuario WHERE u.nombre_usuario=? AND s.id_ubicacion=?)", Boolean.class, usuario, tiendaId));
    }

    @Override
    public boolean tiendaActiva(long tiendaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM ubicacion " +
            "WHERE id_ubicacion=? AND tipo='TIENDA' AND activo)", Boolean.class, tiendaId));
    }

    @Override
    public String rolBloqueado(long usuarioId) {
        return jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.id_usuario=? AND u.estado='ACTIVO' FOR UPDATE OF u", rs -> rs.next() ? rs.getString(1) : null, usuarioId);
    }

    @Override
    public boolean asignarTienda(long usuarioId, long tiendaId, String actor) {
        int n = jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) " +
            "SELECT ?,?,a.id_usuario FROM usuario a WHERE a.nombre_usuario=? AND a.estado='ACTIVO' " +
            "ON CONFLICT(id_usuario) DO UPDATE SET id_tienda=EXCLUDED.id_tienda," +
            "id_asignador=EXCLUDED.id_asignador,asignada_en=CURRENT_TIMESTAMP", usuarioId, tiendaId, actor);
        if (n == 0) return false;
        // Cada trabajador tiene una sola sede (PoliticaSedes): la tienda nueva reemplaza a la anterior.
        jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=? AND id_ubicacion<>?", usuarioId, tiendaId);
        jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) " +
            "SELECT ?,?,true,id_usuario FROM usuario WHERE nombre_usuario=? " +
            "ON CONFLICT(id_usuario,id_ubicacion) DO UPDATE SET principal=true", usuarioId, tiendaId, actor);
        return true;
    }

    @Override
    public long contarStock(long tiendaId) {
        Long total = jdbc.queryForObject("SELECT count(*)" + STOCK, Long.class, tiendaId);
        return total == null ? 0 : total;
    }

    @Override
    public List<MotoEnTienda> stock(long tiendaId, int limite, long desde) {
        return jdbc.query("SELECT m.id_motocicleta,m.chasis_completo,m.marca,m.modelo,m.color" + STOCK +
            " ORDER BY m.marca,m.modelo,m.chasis_completo LIMIT ? OFFSET ?",
            (rs, n) -> new MotoEnTienda(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)),
            tiendaId, limite, desde);
    }

    @Override
    public long contarVentas(long tiendaId) {
        Long total = jdbc.queryForObject("SELECT count(*) FROM venta_motocicleta WHERE id_tienda=?", Long.class, tiendaId);
        return total == null ? 0 : total;
    }

    @Override
    public List<VentaRegistrada> ventas(long tiendaId, int limite, long desde) {
        return jdbc.query("SELECT v.id_venta,m.chasis_completo,v.referencia_pago,v.referencia_comprobante,v.importe," +
            "u.nombre_usuario,v.vendida_en FROM venta_motocicleta v JOIN motocicleta m ON m.id_motocicleta=v.id_motocicleta " +
            "JOIN usuario u ON u.id_usuario=v.id_registrador WHERE v.id_tienda=? " +
            "ORDER BY v.vendida_en DESC,v.id_venta DESC LIMIT ? OFFSET ?",
            (rs, n) -> new VentaRegistrada(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBigDecimal(5),
                rs.getString(6), rs.getObject(7, OffsetDateTime.class)), tiendaId, limite, desde);
    }

    @Override
    public boolean bloquearMoto(long motoId) {
        return !jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
            (rs, n) -> rs.getLong(1), motoId).isEmpty();
    }

    @Override
    public boolean diferenciaPendiente(long motoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM diferencia_datos " +
            "WHERE id_motocicleta=? AND estado='PENDIENTE')", Boolean.class, motoId));
    }

    @Override
    public boolean disponibleEn(long motoId, long tiendaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM motocicleta_ubicacion_actual a " +
            "JOIN ubicacion origen ON origen.id_ubicacion=a.id_ubicacion " +
            "WHERE a.id_motocicleta=? AND origen.activo AND (a.id_ubicacion=? OR origen.tipo='ALMACEN') AND " + OFRECIBLE.formatted("a.id_motocicleta") + ")",
            Boolean.class, motoId, tiendaId));
    }

    @Override
    public void insertarVenta(long motoId, long tiendaId, String referenciaPago, String referencia, BigDecimal importe, String usuario) {
        try {
            jdbc.update("INSERT INTO venta_motocicleta(id_motocicleta,id_tienda,id_registrador,referencia_pago,referencia_comprobante,importe) " +
                "SELECT ?,?,id_usuario,?,?,? FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
                motoId, tiendaId, referenciaPago, referencia, importe, usuario);
        } catch (DuplicateKeyException ex) {
            throw ReglaNegocioException.conflicto("Moto o comprobante ya registrado");
        }
    }

    @Override
    public void cerrarSolicitudes(long motoId, Long solicitudVendida, String usuario) {
        jdbc.update("INSERT INTO solicitud_venta_evento(id_solicitud,estado,motivo,id_actor) " +
            "SELECT s.id_solicitud,CASE WHEN s.id_solicitud=? THEN 'VENDIDA' ELSE 'RECHAZADA' END," +
            "CASE WHEN s.id_solicitud=? THEN 'Venta registrada con pago y comprobante externos' " +
            "ELSE 'La unidad fue vendida; esta solicitud no se concretó' END,u.id_usuario FROM solicitud_venta s " +
            "JOIN usuario u ON u.nombre_usuario=? WHERE s.id_motocicleta=? AND s.estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA')",
            solicitudVendida, solicitudVendida, usuario, motoId);
        jdbc.update("UPDATE solicitud_venta SET estado=CASE WHEN id_solicitud=? THEN 'VENDIDA' ELSE 'RECHAZADA' END," +
            "actualizada_en=CURRENT_TIMESTAMP WHERE id_motocicleta=? AND estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA')",
            solicitudVendida, motoId);
    }
}
