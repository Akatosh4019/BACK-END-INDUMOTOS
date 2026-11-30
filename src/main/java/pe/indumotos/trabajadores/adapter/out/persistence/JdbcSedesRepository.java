package pe.indumotos.trabajadores.adapter.out.persistence;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase.Sede;
import pe.indumotos.trabajadores.application.port.out.SedesRepository;

@Repository
public class JdbcSedesRepository implements SedesRepository {
    private final JdbcTemplate jdbc;

    public JdbcSedesRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Sede> sedes(long usuarioId) {
        return jdbc.query("SELECT u.id_ubicacion,u.codigo,u.nombre,u.tipo,s.principal FROM usuario_sede s " +
            "JOIN ubicacion u ON u.id_ubicacion=s.id_ubicacion WHERE s.id_usuario=? " +
            "ORDER BY s.principal DESC, u.nombre",
            (rs, n) -> new Sede(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5)),
            usuarioId);
    }

    @Override
    public boolean existeUsuario(long usuarioId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM usuario WHERE id_usuario=?)",
            Boolean.class, usuarioId));
    }

    @Override
    public String bloquearRol(long usuarioId) {
        return jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.id_usuario=? AND u.estado='ACTIVO' FOR UPDATE OF u",
            rs -> rs.next() ? rs.getString(1) : null, usuarioId);
    }

    @Override
    public String tipoDeSede(long sedeId) {
        return jdbc.query("SELECT tipo FROM ubicacion WHERE id_ubicacion=? AND activo",
            rs -> rs.next() ? rs.getString(1) : null, sedeId);
    }

    @Override
    public void quitarSedes(long usuarioId) {
        jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=?", usuarioId);
    }

    @Override
    public void quitarTienda(long usuarioId) {
        jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
    }

    @Override
    public void asignarSede(long usuarioId, long sedeId, String actor) {
        jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) " +
            "VALUES (?,?,true,(SELECT id_usuario FROM usuario WHERE nombre_usuario=?))", usuarioId, sedeId, actor);
    }

    @Override
    public void asignarTienda(long usuarioId, long tiendaId, String actor) {
        jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) " +
            "SELECT ?,?,id_usuario FROM usuario WHERE nombre_usuario=? " +
            "ON CONFLICT(id_usuario) DO UPDATE SET id_tienda=EXCLUDED.id_tienda," +
            "id_asignador=EXCLUDED.id_asignador,asignada_en=CURRENT_TIMESTAMP", usuarioId, tiendaId, actor);
    }
}
