package pe.indumotos.seguridad.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository;

@Repository
public class JdbcCuentaAccesoRepository implements CuentaAccesoRepository {
    private final JdbcTemplate jdbc;

    public JdbcCuentaAccesoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<Credenciales> credenciales(String nombreUsuario) {
        return Optional.ofNullable(jdbc.query(
            "SELECT u.nombre_usuario, u.clave_hash, u.estado, r.codigo, r.estado " +
            "FROM usuario u JOIN rol r ON r.id_rol = u.id_rol WHERE u.nombre_usuario = ?",
            rs -> rs.next() ? new Credenciales(rs.getString(1), rs.getString(2),
                "ACTIVO".equals(rs.getString(3)) && "ACTIVO".equals(rs.getString(5)), rs.getString(4)) : null,
            nombreUsuario));
    }

    @Override
    public boolean debeCambiarClave(String nombreUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT debe_cambiar_clave FROM usuario WHERE nombre_usuario=?",
            Boolean.class, nombreUsuario));
    }

    @Override
    public Optional<EstadoClave> estadoClave(String nombreUsuario) {
        return Optional.ofNullable(jdbc.query("SELECT u.debe_cambiar_clave, u.clave_temporal_vence, r.codigo FROM usuario u " +
            "JOIN rol r ON r.id_rol=u.id_rol WHERE u.nombre_usuario=?",
            rs -> rs.next() ? new EstadoClave(rs.getBoolean(1), rs.getObject(2, OffsetDateTime.class), rs.getString(3)) : null,
            nombreUsuario));
    }

    @Override
    public Long versionSesion(String nombreUsuario) {
        return jdbc.queryForObject("SELECT sesion_version FROM usuario WHERE nombre_usuario=?", Long.class, nombreUsuario);
    }
}
