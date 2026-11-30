package pe.indumotos.trabajadores.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.FichaTrabajador;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.UsuarioListado;
import pe.indumotos.trabajadores.application.port.out.TrabajadoresRepository;
import pe.indumotos.trabajadores.domain.ReglasTrabajador;

@Repository
public class JdbcTrabajadoresRepository implements TrabajadoresRepository {
    private static final String CONDICIONES = " FROM usuario u JOIN rol r ON r.id_rol=u.id_rol "
        + "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario "
        + "LEFT JOIN ubicacion ti ON ti.id_ubicacion=ut.id_tienda "
        + "LEFT JOIN usuario_sede sp ON sp.id_usuario=u.id_usuario AND sp.principal "
        + "LEFT JOIN ubicacion up ON up.id_ubicacion=sp.id_ubicacion "
        + "WHERE (? = '' OR strpos(lower(u.nombre_usuario), lower(?)) > 0 "
        + "OR strpos(lower(u.nombre_completo), lower(?)) > 0 "
        + "OR strpos(lower(coalesce(u.documento,'')), lower(?)) > 0 "
        + "OR strpos(lower(coalesce(u.correo,'')), lower(?)) > 0) "
        + "AND (? = '' OR r.codigo = ?) AND (? = '' OR u.estado = ?) "
        + "AND (? = 0 OR EXISTS(SELECT 1 FROM usuario_sede fs WHERE fs.id_usuario=u.id_usuario AND fs.id_ubicacion=?))";

    private final JdbcTemplate jdbc;

    public JdbcTrabajadoresRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override
    public boolean existeUsuario(String nombreUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM usuario WHERE lower(nombre_usuario) = ?)",
            Boolean.class, nombreUsuario));
    }


    private static Object[] parametros(Filtro f, Object... extra) {
        Object[] base = {f.texto(), f.texto(), f.texto(), f.texto(), f.texto(), f.rol(), f.rol(), f.estado(), f.estado(),
            f.sede(), f.sede()};
        Object[] todos = java.util.Arrays.copyOf(base, base.length + extra.length);
        System.arraycopy(extra, 0, todos, base.length, extra.length);
        return todos;
    }

    @Override
    public List<RolActivo> rolesActivos() {
        return jdbc.query("SELECT codigo, nombre, descripcion FROM rol WHERE estado = 'ACTIVO' " +
            "ORDER BY (codigo = 'ADMIN'), id_rol", (rs, n) -> new RolActivo(rs.getString(1), rs.getString(2), rs.getString(3)));
    }

    @Override
    public Long idRolActivo(String codigo) {
        return jdbc.query("SELECT id_rol FROM rol WHERE codigo = ? AND estado = 'ACTIVO'",
            rs -> rs.next() ? rs.getLong(1) : null, codigo);
    }

    @Override
    public long contar(Filtro filtro) {
        Long total = jdbc.queryForObject("SELECT count(*)" + CONDICIONES, Long.class, parametros(filtro));
        return total == null ? 0 : total;
    }

    @Override
    public List<UsuarioListado> listar(Filtro filtro, int limite, long desde) {
        return jdbc.query(
            "SELECT u.id_usuario,u.nombre_completo,u.nombre_usuario,r.codigo,u.estado,ut.id_tienda,ti.nombre,u.documento," +
            "up.nombre,(SELECT count(*) FROM usuario_sede x WHERE x.id_usuario=u.id_usuario)," +
            "(SELECT string_agg(xu.tipo, ',') FROM usuario_sede x JOIN ubicacion xu ON xu.id_ubicacion=x.id_ubicacion " +
            "WHERE x.id_usuario=u.id_usuario AND xu.activo)"
                + CONDICIONES + " ORDER BY u.nombre_usuario,u.id_usuario LIMIT ? OFFSET ?",
            (rs, row) -> new UsuarioListado(rs.getLong(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getObject(6, Long.class), rs.getString(7), rs.getString(8),
                rs.getString(9), rs.getInt(10), ReglasTrabajador.revisarSedes(rs.getString(4), rs.getString(11))),
            parametros(filtro, limite, desde));
    }

    @Override
    public long crear(Alta a) {
        try {
            Long id = jdbc.queryForObject("INSERT INTO usuario (id_rol, nombre_completo, nombre_usuario, clave_hash, " +
                "tipo_documento, documento, telefono, correo, id_creador, debe_cambiar_clave, clave_temporal_vence) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, (SELECT id_usuario FROM usuario WHERE nombre_usuario=?), ?, ?) " +
                "RETURNING id_usuario", Long.class, a.rolId(), a.nombreCompleto(), a.nombreUsuario(), a.claveHash(),
                a.tipoDocumento(), a.documento(), a.telefono(), a.correo(), a.creador(), a.debeCambiarClave(),
                a.claveTemporalVence());
            return id;
        } catch (DuplicateKeyException ex) {
            throw ReglaNegocioException.conflicto("El usuario o documento ya está registrado");
        }
    }

    @Override
    public CuentaClave bloquearParaClave(long id) {
        return jdbc.query("SELECT u.nombre_usuario, r.codigo, u.nombre_completo FROM usuario u " +
            "JOIN rol r ON r.id_rol=u.id_rol WHERE u.id_usuario=? FOR UPDATE OF u",
            rs -> rs.next() ? new CuentaClave(rs.getString(1), rs.getString(2), rs.getString(3)) : null, id);
    }

    @Override
    public void asignarClaveTemporal(long id, String claveHash, boolean debeCambiar, OffsetDateTime vence) {
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=?, clave_temporal_vence=?, " +
            "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?",
            claveHash, debeCambiar, vence, id);
    }

    @Override
    public void registrarClaveDeAdministracion(long id, String actor) {
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_despues, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', '{\"origen\": \"ADMINISTRACION\"}'::jsonb, ?)", id, actor);
    }

    @Override
    public String nombreUsuario(long id) {
        return jdbc.query("SELECT nombre_usuario FROM usuario WHERE id_usuario=?", rs -> rs.next() ? rs.getString(1) : null, id);
    }

    @Override
    public FichaTrabajador ficha(long id) {
        return jdbc.query("SELECT u.nombre_completo,u.nombre_usuario,u.tipo_documento,u.documento,u.telefono,u.correo," +
            "c.nombre_usuario,u.debe_cambiar_clave,u.clave_temporal_vence FROM usuario u LEFT JOIN usuario c ON c.id_usuario=u.id_creador " +
            "WHERE u.id_usuario=?",
            rs -> rs.next() ? new FichaTrabajador(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getString(7), rs.getBoolean(8),
                rs.getObject(9, OffsetDateTime.class)) : null, id);
    }

    @Override
    public String bloquearUsuario(long id) {
        return jdbc.query("SELECT nombre_usuario FROM usuario WHERE id_usuario=? FOR UPDATE",
            rs -> rs.next() ? rs.getString(1) : null, id);
    }

    @Override
    public void actualizarDatos(long id, String nombreCompleto, String nombreUsuario, String tipoDocumento, String documento,
                                String telefono, String correo, boolean cerrarSesiones) {
        try {
            jdbc.update("UPDATE usuario SET nombre_completo=?,nombre_usuario=?,tipo_documento=?,documento=?,telefono=?,correo=?," +
                "actualizado_en=CURRENT_TIMESTAMP,sesion_version=sesion_version+? WHERE id_usuario=?",
                nombreCompleto, nombreUsuario, tipoDocumento, documento, telefono, correo, cerrarSesiones ? 1 : 0, id);
        } catch (DuplicateKeyException ex) {
            throw ReglaNegocioException.conflicto("El usuario o documento ya está registrado");
        }
    }

    @Override
    public List<CambioClave> cambiosDeClave(long id, int limite) {
        return jdbc.query("SELECT registrado_en, actor, datos_despues->>'origen' FROM bitacora_cambio " +
            "WHERE entidad='usuario' AND entidad_id=? AND accion='CLAVE' ORDER BY id_cambio DESC LIMIT ?",
            (rs, n) -> new CambioClave(rs.getObject(1, OffsetDateTime.class), rs.getString(2), rs.getString(3)), id, limite);
    }
}
