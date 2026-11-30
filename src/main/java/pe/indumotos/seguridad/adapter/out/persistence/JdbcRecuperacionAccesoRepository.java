package pe.indumotos.seguridad.adapter.out.persistence;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.seguridad.application.port.in.RecuperacionAccesoUseCase.Pendiente;
import pe.indumotos.seguridad.application.port.out.RecuperacionAccesoRepository;

@Repository
public class JdbcRecuperacionAccesoRepository implements RecuperacionAccesoRepository {
    private final JdbcTemplate jdbc;

    public JdbcRecuperacionAccesoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<CuentaActiva> cuentaActiva(String nombreUsuario) {
        var cuenta = jdbc.query("SELECT u.id_usuario, u.documento FROM usuario u WHERE u.estado='ACTIVO' AND u.nombre_usuario=?",
            rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getString(2)} : null, nombreUsuario);
        return cuenta == null ? Optional.empty() : Optional.of(new CuentaActiva((Long) cuenta[0], (String) cuenta[1]));
    }

    @Override
    public void descartarVencidas(long idUsuario, Instant limite) {
        jdbc.update("DELETE FROM solicitud_acceso WHERE id_usuario=? AND estado='PENDIENTE' AND solicitada_en < ?",
            idUsuario, Timestamp.from(limite));
    }

    @Override
    public void crearSolicitud(long idUsuario) {
        jdbc.update("INSERT INTO solicitud_acceso(id_usuario) VALUES (?) ON CONFLICT DO NOTHING", idUsuario);
    }

    @Override
    public List<Pendiente> pendientes(Instant desde) {
        return jdbc.query("SELECT s.id_solicitud, u.nombre_completo, u.nombre_usuario, r.codigo, s.solicitada_en " +
            "FROM solicitud_acceso s JOIN usuario u ON u.id_usuario=s.id_usuario JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE s.estado='PENDIENTE' AND u.estado='ACTIVO' AND s.solicitada_en >= ? ORDER BY s.solicitada_en",
            (rs, n) -> new Pendiente(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class)),
            Timestamp.from(desde));
    }

    @Override
    public Optional<SolicitudBloqueada> bloquearPendiente(long idSolicitud) {
        var s = jdbc.query("SELECT u.id_usuario, s.solicitada_en FROM solicitud_acceso s " +
            "JOIN usuario u ON u.id_usuario=s.id_usuario WHERE s.id_solicitud=? AND s.estado='PENDIENTE' AND u.estado='ACTIVO' " +
            "FOR UPDATE OF s", rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getObject(2, OffsetDateTime.class)} : null,
            idSolicitud);
        return s == null ? Optional.empty() : Optional.of(new SolicitudBloqueada((Long) s[0], (OffsetDateTime) s[1]));
    }

    @Override
    public String rolDe(long idUsuario) {
        return jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.id_usuario=?",
            rs -> rs.next() ? rs.getString(1) : null, idUsuario);
    }

    @Override
    public void cambiarClave(long idUsuario, String claveHash, boolean debeCambiar, OffsetDateTime vence) {
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=?, clave_temporal_vence=?, " +
            "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", claveHash,
            debeCambiar, vence, idUsuario);
    }

    @Override
    public void registrarCambioDeClave(long idUsuario, String actor) {
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, actor) VALUES ('usuario', ?, 'CLAVE', ?)",
            idUsuario, actor);
    }

    @Override
    public void aprobar(long idSolicitud, Long idActor) {
        jdbc.update("UPDATE solicitud_acceso SET estado='APROBADA', metodo='TEMPORAL', id_atendio=?, atendida_en=CURRENT_TIMESTAMP " +
            "WHERE id_solicitud=?", idActor, idSolicitud);
    }

    @Override
    public void rechazar(long idSolicitud, String motivo, Long idActor) {
        jdbc.update("UPDATE solicitud_acceso SET estado='RECHAZADA', motivo_rechazo=?, id_atendio=?, atendida_en=CURRENT_TIMESTAMP " +
            "WHERE id_solicitud=?", motivo, idActor, idSolicitud);
    }

    @Override
    public Long idUsuario(String nombreUsuario) {
        return jdbc.query("SELECT id_usuario FROM usuario WHERE nombre_usuario=?",
            rs -> rs.next() ? rs.getLong(1) : null, nombreUsuario);
    }
}
