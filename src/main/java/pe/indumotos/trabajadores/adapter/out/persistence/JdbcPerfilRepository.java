package pe.indumotos.trabajadores.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.trabajadores.application.port.in.PerfilUseCase.Perfil;
import pe.indumotos.trabajadores.application.port.out.PerfilRepository;

@Repository
public class JdbcPerfilRepository implements PerfilRepository {
    private final JdbcTemplate jdbc;

    public JdbcPerfilRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<Perfil> perfil(String nombreUsuario) {
        return jdbc.query("SELECT u.nombre_completo,u.nombre_usuario,r.codigo,r.nombre,u.estado," +
            "t.nombre,u.documento,u.telefono,u.creado_en,u.actualizado_en,u.correo,u.debe_cambiar_clave," +
            "(SELECT max(b.registrado_en) FROM bitacora_cambio b WHERE b.entidad='usuario' AND b.entidad_id=u.id_usuario " +
            "AND b.accion='CLAVE'),u.clave_temporal_vence FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario " +
            "LEFT JOIN ubicacion t ON t.id_ubicacion=ut.id_tienda " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            (rs, n) -> new Perfil(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6),
                rs.getString(7), rs.getString(8), rs.getObject(9, OffsetDateTime.class),
                rs.getObject(10, OffsetDateTime.class), rs.getString(11), rs.getBoolean(12),
                rs.getObject(13, OffsetDateTime.class), rs.getObject(14, OffsetDateTime.class)), nombreUsuario)
            .stream().findFirst();
    }

    @Override
    public String rolActivo(String nombreUsuario) {
        return jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'", rs -> rs.next() ? rs.getString(1) : null, nombreUsuario);
    }

    @Override
    public Optional<CuentaClave> bloquearParaClave(String nombreUsuario) {
        return jdbc.query("SELECT id_usuario,nombre_usuario,nombre_completo,clave_hash,debe_cambiar_clave," +
            "clave_temporal_vence FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' FOR UPDATE",
            (rs, n) -> new CuentaClave(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getBoolean(5), rs.getObject(6, OffsetDateTime.class)), nombreUsuario).stream().findFirst();
    }

    @Override
    public void guardarClave(long id, String claveHash) {
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=false, clave_temporal_vence=NULL, " +
            "actualizado_en=CURRENT_TIMESTAMP, sesion_version=sesion_version+1 WHERE id_usuario=?", claveHash, id);
    }

    @Override
    public void registrarCambioDeClave(long id, String actor) {
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_despues, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', '{\"origen\": \"PERFIL\"}'::jsonb, ?)", id, actor);
    }

    @Override
    public Optional<Long> bloquear(String nombreUsuario) {
        return jdbc.query("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' FOR UPDATE",
            (rs, n) -> rs.getLong(1), nombreUsuario).stream().findFirst();
    }

    @Override
    public void guardarTelefono(long id, String telefono) {
        jdbc.update("UPDATE usuario SET telefono=?,actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", telefono, id);
    }
}
