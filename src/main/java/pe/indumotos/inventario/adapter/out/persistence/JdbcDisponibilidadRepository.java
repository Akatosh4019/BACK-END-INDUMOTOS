package pe.indumotos.inventario.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase.Evento;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase.Hechos;
import pe.indumotos.inventario.application.port.out.DisponibilidadRepository;

@Repository
public class JdbcDisponibilidadRepository implements DisponibilidadRepository {
    private final JdbcTemplate jdbc;

    public JdbcDisponibilidadRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public long contarPorChasis(String patron) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM motocicleta WHERE upper(chasis_completo) LIKE ?",
                Long.class,
                patron);
    }

    @Override
    public List<Long> idsPorChasis(String patron, int limite, long desde) {
        return jdbc.query(
                "SELECT id_motocicleta FROM motocicleta WHERE upper(chasis_completo) LIKE ? " +
                "ORDER BY chasis_completo LIMIT " + limite + " OFFSET ?",
                (rs, n) -> rs.getLong(1),
                patron, desde);
    }

    /** Hechos que deciden el estado de la moto (una fila por moto). */
    private static final String HECHOS =
            "SELECT m.id_motocicleta,m.chasis_completo,m.marca,m.modelo,m.color,u.nombre," +
            "a.ocurrido_en,ua.nombre_usuario," +
            "v.vendida_en,uv.nombre_usuario," +
            "e.despachado_en,ue.nombre_usuario," +
            "d.estado,d.motivo,d.registrado_en,ud.nombre_usuario," +
            "f.campo,f.reportada_en,uf.nombre_usuario," +
            "s.asociada_en,us.nombre_usuario " +
            "FROM motocicleta m " +
            "LEFT JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion " +
            "LEFT JOIN movimiento_motocicleta mm ON mm.id_movimiento=a.id_movimiento " +
            "LEFT JOIN usuario ua ON ua.id_usuario=mm.id_registrador " +
            "LEFT JOIN venta_motocicleta v ON v.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN usuario uv ON uv.id_usuario=v.id_registrador " +
            "LEFT JOIN envio_solicitud_motocicleta e ON e.id_motocicleta=m.id_motocicleta " +
            "AND e.recibido_en IS NULL " +
            "LEFT JOIN usuario ue ON ue.id_usuario=e.despachado_por " +
            "LEFT JOIN LATERAL (SELECT estado,motivo,registrado_en,id_registrador " +
            "FROM disponibilidad_evento " +
            "WHERE id_motocicleta=m.id_motocicleta ORDER BY id_evento DESC LIMIT 1) d ON true " +
            "LEFT JOIN usuario ud ON ud.id_usuario=d.id_registrador " +
            "LEFT JOIN LATERAL (SELECT campo,reportada_en,id_reportante FROM diferencia_datos " +
            "WHERE id_motocicleta=m.id_motocicleta AND estado='PENDIENTE' " +
            "ORDER BY id_diferencia DESC LIMIT 1) f ON true " +
            "LEFT JOIN usuario uf ON uf.id_usuario=f.id_reportante " +
            "LEFT JOIN LATERAL (SELECT x.asociada_en,x.id_asignador " +
            "FROM solicitud_ensamblaje_unidad x " +
            "WHERE x.id_motocicleta=m.id_motocicleta AND x.retirada_en IS NULL " +
            "AND NOT EXISTS(SELECT 1 FROM envio_solicitud_motocicleta z " +
            "WHERE z.id_motocicleta=x.id_motocicleta " +
            "AND z.recibido_en IS NOT NULL) LIMIT 1) s ON true " +
            "LEFT JOIN usuario us ON us.id_usuario=s.id_asignador ";

    private static Hechos fila(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Hechos(
                rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5),
                rs.getString(6), rs.getObject(7, OffsetDateTime.class), rs.getString(8),
                rs.getObject(9, OffsetDateTime.class), rs.getString(10),
                rs.getObject(11, OffsetDateTime.class), rs.getString(12),
                rs.getString(13), rs.getString(14), rs.getObject(15, OffsetDateTime.class),
                rs.getString(16),
                rs.getString(17), rs.getObject(18, OffsetDateTime.class), rs.getString(19),
                rs.getObject(20, OffsetDateTime.class), rs.getString(21));
    }

    @Override
    public Optional<Hechos> hechos(long id) {
        return jdbc.query(HECHOS + "WHERE m.id_motocicleta=?", (rs, n) -> fila(rs), id)
                .stream()
                .findFirst();
    }

    @Override
    public List<Hechos> hechosVarios(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        return jdbc.query(
                HECHOS + "WHERE m.id_motocicleta IN ("
                        + String.join(",", java.util.Collections.nCopies(ids.size(), "?")) + ")",
                (rs, n) -> fila(rs),
                ids.toArray());
    }

    @Override
    public List<Evento> historial(long id) {
        return jdbc.query(
                "SELECT d.estado,d.motivo,u.nombre_usuario,d.registrado_en " +
                "FROM disponibilidad_evento d JOIN usuario u ON u.id_usuario=d.id_registrador " +
                "WHERE d.id_motocicleta=? ORDER BY d.id_evento DESC",
                (rs, n) -> new Evento(
                        rs.getString(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, OffsetDateTime.class)),
                id);
    }

    @Override
    public boolean bloquearMoto(long id) {
        return !jdbc.query(
                "SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
                (rs, n) -> rs.getLong(1),
                id).isEmpty();
    }

    @Override
    public void registrar(long id, String estado, String motivo, String actor) {
        jdbc.update(
                "INSERT INTO disponibilidad_evento(id_motocicleta,estado,motivo,id_registrador) " +
                "SELECT ?,?,?,id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
                id, estado, motivo, actor);
    }
}
