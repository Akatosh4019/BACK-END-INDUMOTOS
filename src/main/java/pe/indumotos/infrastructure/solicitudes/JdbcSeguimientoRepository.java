package pe.indumotos.infrastructure.solicitudes;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.application.solicitudes.SeguimientoRepository;

@Repository
public class JdbcSeguimientoRepository implements SeguimientoRepository {
    private final JdbcTemplate jdbc;
    public JdbcSeguimientoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public boolean bloquearSolicitud(long id) {
        return !jdbc.query("SELECT id_solicitud FROM solicitud_ensamblaje WHERE id_solicitud=? FOR UPDATE",
            (rs,n) -> rs.getLong(1), id).isEmpty();
    }

    @Override
    public boolean existeSolicitud(long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje WHERE id_solicitud=?)",Boolean.class,id));
    }

    @Override
    public Evento estado(long id) {
        return jdbc.query("SELECT e.id_evento,e.estado,u.nombre_usuario,e.registrado_en,e.motivo " +
            "FROM solicitud_ensamblaje_estado_actual e JOIN usuario u ON u.id_usuario=e.id_registrador " +
            "WHERE e.id_solicitud=?",this::mapear,id).stream().findFirst().orElse(null);
    }

    @Override
    public boolean unidadesCompletas(long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT NOT EXISTS (SELECT 1 FROM solicitud_ensamblaje_detalle d " +
            "WHERE d.id_solicitud=? AND d.cantidad > (SELECT count(*) " +
            "FROM solicitud_ensamblaje_unidad a WHERE a.id_detalle=d.id_detalle AND a.retirada_en IS NULL))",
            Boolean.class, id));
    }

    @Override
    public Evento agregar(long id, String nuevoEstado, String motivo, String usuario) {
        if (java.util.Set.of("EN_PREPARACION","ATENDIDA").contains(nuevoEstado) && !Boolean.TRUE.equals(jdbc.queryForObject("SELECT enviada_almacen_en IS NOT NULL FROM solicitud_ensamblaje WHERE id_solicitud=?",Boolean.class,id)))
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Facturación debe enviar primero esta reposición a Almacén.");
        Long evento = jdbc.queryForObject("INSERT INTO solicitud_ensamblaje_evento(id_solicitud,estado,id_registrador,motivo) " +
            "SELECT ?, ?, id_usuario, ? FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' RETURNING id_evento",
            Long.class,id,nuevoEstado,motivo,usuario);
        jdbc.update("UPDATE solicitud_ensamblaje SET version=version+1 WHERE id_solicitud=?",id);
        return jdbc.queryForObject("SELECT e.id_evento,e.estado,u.nombre_usuario,e.registrado_en,e.motivo " +
            "FROM solicitud_ensamblaje_evento e JOIN usuario u ON u.id_usuario=e.id_registrador WHERE e.id_evento=?",
            this::mapear,evento);
    }

    @Override
    public void liberarUnidades(long id, String motivo, String usuario) {
        jdbc.update("UPDATE solicitud_ensamblaje_unidad a SET retirada_en=CURRENT_TIMESTAMP," +
            "id_retirador=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?), motivo_retiro=? " +
            "FROM solicitud_ensamblaje_detalle d WHERE d.id_detalle=a.id_detalle " +
            "AND d.id_solicitud=? AND a.retirada_en IS NULL", usuario,
            ("Solicitud rechazada: " + motivo).substring(0, Math.min(1000, 21 + motivo.length())), id);
    }

    @Override
    public List<Long> unidadesAsignadas(long id) {
        return jdbc.query("SELECT a.id_motocicleta FROM solicitud_ensamblaje_unidad a " +
            "JOIN solicitud_ensamblaje_detalle d ON d.id_detalle=a.id_detalle " +
            "WHERE d.id_solicitud=? AND a.retirada_en IS NULL ORDER BY a.id_motocicleta",
            (rs, row) -> rs.getLong(1), id);
    }

    @Override
    public List<Evento> historial(long id) {
        return jdbc.query("SELECT e.id_evento,e.estado,u.nombre_usuario,e.registrado_en,e.motivo " +
            "FROM solicitud_ensamblaje_evento e JOIN usuario u ON u.id_usuario=e.id_registrador " +
            "WHERE e.id_solicitud=? ORDER BY e.id_evento",this::mapear,id);
    }

    private Evento mapear(ResultSet rs,int row) throws SQLException {
        return new Evento(rs.getLong("id_evento"),rs.getString("estado"),rs.getString("nombre_usuario"),
            rs.getObject("registrado_en",OffsetDateTime.class),rs.getString("motivo"));
    }
}
