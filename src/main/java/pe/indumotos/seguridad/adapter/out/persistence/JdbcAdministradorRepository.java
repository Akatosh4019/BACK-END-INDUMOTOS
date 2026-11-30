package pe.indumotos.seguridad.adapter.out.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.seguridad.application.port.out.AdministradorRepository;

@Repository
public class JdbcAdministradorRepository implements AdministradorRepository {
    private final JdbcTemplate jdbc;

    public JdbcAdministradorRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public int contarAdministradores() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE r.codigo='ADMIN'", Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public void crearAdministradorInicial(String nombreUsuario, String claveHash) {
        jdbc.update("INSERT INTO usuario (id_rol, nombre_completo, nombre_usuario, clave_hash) " +
            "SELECT id_rol, 'Administrador inicial', ?, ? FROM rol WHERE codigo = 'ADMIN'", nombreUsuario, claveHash);
    }

    @Override
    public Long idAdministrador(String nombreUsuario) {
        return jdbc.query("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.nombre_usuario=? AND r.codigo='ADMIN'", rs -> rs.next() ? rs.getLong(1) : null, nombreUsuario);
    }

    @Override
    public void restablecerDeEmergencia(long id, String claveHash) {
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=true, sesion_version=sesion_version+1, " +
            "actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", claveHash, id);
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', 'recuperacion-emergencia')", id);
    }
}
