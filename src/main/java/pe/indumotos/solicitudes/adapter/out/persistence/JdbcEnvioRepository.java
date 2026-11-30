package pe.indumotos.solicitudes.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import pe.indumotos.solicitudes.application.port.in.GestionarEnviosUseCase.Envio;
import pe.indumotos.solicitudes.application.port.out.EnvioRepository;

@Repository
public class JdbcEnvioRepository implements EnvioRepository {
    private static final RowMapper<Envio> ENVIO = (rs, n) -> new Envio(rs.getLong(1), rs.getString(2), rs.getString(3),
        rs.getString(4), rs.getString(5), rs.getObject(6, OffsetDateTime.class), rs.getObject(7, OffsetDateTime.class));

    private final JdbcTemplate jdbc;

    public JdbcEnvioRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Envio> listar(long solicitudId) {
        return jdbc.query("SELECT e.id_motocicleta,m.chasis_completo,o.nombre,d.nombre," +
            "CASE WHEN e.recibido_en IS NULL THEN 'EN_TRANSITO' ELSE 'RECIBIDA' END," +
            "e.despachado_en,e.recibido_en FROM envio_solicitud_motocicleta e " +
            "JOIN motocicleta m ON m.id_motocicleta=e.id_motocicleta " +
            "JOIN ubicacion o ON o.id_ubicacion=e.id_origen " +
            "JOIN ubicacion d ON d.id_ubicacion=e.id_destino " +
            "WHERE e.id_solicitud=? ORDER BY e.id_envio", ENVIO, solicitudId);
    }

    @Override
    public Optional<Envio> activoDeMotocicleta(long motocicletaId) {
        return jdbc.query("SELECT e.id_motocicleta,m.chasis_completo,o.nombre,d.nombre," +
            "'EN_TRANSITO',e.despachado_en,e.recibido_en FROM envio_solicitud_motocicleta e " +
            "JOIN motocicleta m ON m.id_motocicleta=e.id_motocicleta " +
            "JOIN ubicacion o ON o.id_ubicacion=e.id_origen " +
            "JOIN ubicacion d ON d.id_ubicacion=e.id_destino " +
            "WHERE e.id_motocicleta=? AND e.recibido_en IS NULL", ENVIO, motocicletaId).stream().findFirst();
    }

    @Override
    public boolean existeSolicitud(long solicitudId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje " +
            "WHERE id_solicitud=?)", Boolean.class, solicitudId));
    }

    @Override
    public Optional<Long> bloquearSolicitud(long solicitudId) {
        return jdbc.query("SELECT id_destino FROM solicitud_ensamblaje WHERE id_solicitud=? FOR UPDATE",
            (rs, n) -> rs.getLong(1), solicitudId).stream().findFirst();
    }

    @Override
    public String estadoSolicitud(long solicitudId) {
        return jdbc.queryForObject("SELECT estado FROM solicitud_ensamblaje_estado_actual WHERE id_solicitud=?",
            String.class, solicitudId);
    }

    @Override
    public List<Unidad> unidadesAsignadas(long solicitudId) {
        return jdbc.query("SELECT a.id_motocicleta,m.chasis_completo," +
            "v.id_ubicacion,u.tipo FROM solicitud_ensamblaje_unidad a " +
            "JOIN solicitud_ensamblaje_detalle d ON d.id_detalle=a.id_detalle " +
            "JOIN motocicleta m ON m.id_motocicleta=a.id_motocicleta " +
            "LEFT JOIN motocicleta_ubicacion_actual v ON v.id_motocicleta=m.id_motocicleta " +
            "LEFT JOIN ubicacion u ON u.id_ubicacion=v.id_ubicacion " +
            "WHERE d.id_solicitud=? AND a.retirada_en IS NULL ORDER BY a.id_motocicleta",
            (rs, n) -> new Unidad(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getString(4)), solicitudId);
    }

    @Override
    public int unidadesSolicitadas(long solicitudId) {
        return jdbc.queryForObject("SELECT coalesce(sum(cantidad),0) FROM solicitud_ensamblaje_detalle " +
            "WHERE id_solicitud=?", Integer.class, solicitudId);
    }

    @Override
    public void despachar(long solicitudId, long motocicletaId, long origenId, long destinoId, String usuario) {
        jdbc.update("INSERT INTO envio_solicitud_motocicleta " +
            "(id_solicitud,id_motocicleta,id_origen,id_destino,despachado_por) " +
            "SELECT ?,?,?,?,id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
            solicitudId, motocicletaId, origenId, destinoId, usuario);
    }

    @Override
    public boolean puedeRecibir(String usuario, long solicitudId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje s JOIN usuario u " +
            "ON u.nombre_usuario=? AND u.estado='ACTIVO' JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE s.id_solicitud=? AND (s.id_solicitante=u.id_usuario OR r.codigo='ADMIN'))",
            Boolean.class, usuario, solicitudId));
    }

    @Override
    public List<Pendiente> bloquearPendientes(long solicitudId, long motocicletaId) {
        return jdbc.query("SELECT id_motocicleta,id_origen,id_destino FROM envio_solicitud_motocicleta " +
            "WHERE id_solicitud=? AND id_motocicleta=? AND recibido_en IS NULL FOR UPDATE",
            (rs, n) -> new Pendiente(rs.getLong(1), rs.getLong(2), rs.getLong(3)), solicitudId, motocicletaId);
    }

    @Override
    public void marcarRecibido(long solicitudId, long motocicletaId, String usuario) {
        jdbc.update("UPDATE envio_solicitud_motocicleta SET recibido_en=CURRENT_TIMESTAMP," +
            "recibido_por=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) " +
            "WHERE id_solicitud=? AND id_motocicleta=? AND recibido_en IS NULL", usuario, solicitudId, motocicletaId);
    }
}
