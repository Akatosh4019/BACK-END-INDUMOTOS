package pe.indumotos.seguridad.adapter.out.persistence;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase.Rol;
import pe.indumotos.seguridad.application.port.out.RolRepository;

@Repository
public class JdbcRolRepository implements RolRepository {
    private final JdbcTemplate jdbc;

    public JdbcRolRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Rol> listar(Set<String> rolesBase) {
        return jdbc.query("SELECT r.id_rol,r.codigo,r.nombre,r.descripcion,r.estado," +
            "(SELECT count(*) FROM usuario u WHERE u.id_rol=r.id_rol)," +
            "(SELECT count(*) FROM rol_permiso rp WHERE rp.id_rol=r.id_rol) FROM rol r ORDER BY r.id_rol",
            (rs,n) -> new Rol(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),
                rs.getString(5),rs.getInt(6),rs.getInt(7),rolesBase.contains(rs.getString(2))));
    }

    @Override
    public boolean esAdministradorActivo(String usuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO' AND r.codigo='ADMIN' AND r.estado='ACTIVO')",
            Boolean.class, usuario));
    }

    @Override
    public boolean crear(String codigo, String nombre, String descripcion) {
        try {
            jdbc.update("INSERT INTO rol(codigo,nombre,descripcion) VALUES (?,?,?)", codigo, nombre, descripcion);
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    @Override
    public void editar(long id, String nombre, String descripcion, String estado) {
        jdbc.update("UPDATE rol SET nombre=?,descripcion=?,estado=? WHERE id_rol=?", nombre, descripcion, estado, id);
    }

    @Override
    public void quitarPermisos(long id) {
        jdbc.update("DELETE FROM rol_permiso WHERE id_rol=?", id);
    }

    @Override
    public boolean eliminar(long id) {
        try {
            jdbc.update("DELETE FROM rol WHERE id_rol=?", id);
            return true;
        } catch (DataIntegrityViolationException ex) {
            return false;
        }
    }

    @Override
    public List<PermisoDelRol> permisos(long id) {
        return jdbc.query("SELECT p.codigo,p.nombre,p.descripcion," +
            "EXISTS(SELECT 1 FROM rol_permiso rp WHERE rp.id_rol=? AND rp.id_permiso=p.id_permiso) " +
            "FROM permiso p ORDER BY p.codigo", (rs,n) -> new PermisoDelRol(rs.getString(1),
            rs.getString(2), rs.getString(3), rs.getBoolean(4)), id);
    }

    @Override
    public Set<String> codigosDePermiso() {
        return new HashSet<>(jdbc.query("SELECT codigo FROM permiso", (rs,n) -> rs.getString(1)));
    }

    @Override
    public void quitarPermiso(long id, String permiso) {
        jdbc.update("DELETE FROM rol_permiso WHERE id_rol=? AND id_permiso=" +
            "(SELECT id_permiso FROM permiso WHERE codigo=?)", id, permiso);
    }

    @Override
    public void asignarPermiso(long id, String permiso) {
        jdbc.update("INSERT INTO rol_permiso(id_rol,id_permiso) " +
            "SELECT ?,id_permiso FROM permiso WHERE codigo=? ON CONFLICT DO NOTHING", id, permiso);
    }
}
