package pe.indumotos.inventario.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.in.DiferenciasUseCase.Caso;
import pe.indumotos.inventario.application.port.out.DiferenciasRepository;

@Repository
public class JdbcDiferenciasRepository implements DiferenciasRepository {
    private static final String CONDICION =
            " FROM diferencia_datos d " +
            "JOIN motocicleta m ON m.id_motocicleta=d.id_motocicleta " +
            "JOIN usuario r ON r.id_usuario=d.id_reportante " +
            "LEFT JOIN usuario x ON x.id_usuario=d.id_resolutor " +
            "WHERE (?='TODAS' OR d.estado=?) AND (? OR r.nombre_usuario=?)";

    private final JdbcTemplate jdbc;

    public JdbcDiferenciasRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public long contar(String estado, boolean todos, String actor) {
        return jdbc.queryForObject(
                "SELECT count(*)" + CONDICION,
                Long.class,
                estado, estado, todos, actor);
    }

    @Override
    public List<Caso> listar(String estado, boolean todos, String actor, int limite, long desde) {
        return jdbc.query(
                "SELECT d.id_diferencia,d.id_motocicleta,m.chasis_completo,d.campo," +
                "d.valor_observado,d.descripcion,d.estado,r.nombre_usuario,d.reportada_en," +
                "d.valor_anterior,d.valor_corregido,d.fuente,d.resolucion,x.nombre_usuario," +
                "d.resuelta_en" +
                CONDICION +
                " ORDER BY d.reportada_en DESC,d.id_diferencia DESC LIMIT " + limite +
                " OFFSET ?",
                (rs, n) -> new Caso(
                        rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                        rs.getObject(9, OffsetDateTime.class), rs.getString(10), rs.getString(11),
                        rs.getString(12), rs.getString(13), rs.getString(14),
                        rs.getObject(15, OffsetDateTime.class)),
                estado, estado, todos, actor, desde);
    }

    @Override
    public boolean existeMoto(long motoId) {
        return !jdbc.query(
                "SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=?",
                (rs, n) -> rs.getLong(1),
                motoId).isEmpty();
    }

    @Override
    public void reportar(long motoId, String campo, String observado, String descripcion,
            String actor) {
        jdbc.update(
                "INSERT INTO diferencia_datos(id_motocicleta,campo,valor_observado," +
                "descripcion,id_reportante) " +
                "SELECT ?,?,?,?,id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
                motoId, campo, observado, descripcion, actor);
    }

    @Override
    public Optional<CasoPendiente> bloquearPendiente(long casoId) {
        return jdbc.query(
                "SELECT id_motocicleta,campo FROM diferencia_datos " +
                "WHERE id_diferencia=? AND estado='PENDIENTE' FOR UPDATE",
                (rs, n) -> new CasoPendiente(rs.getLong(1), rs.getString(2)),
                casoId).stream().findFirst();
    }

    @Override
    public void bloquearMoto(long motoId) {
        jdbc.query(
                "SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
                (rs, n) -> rs.getLong(1),
                motoId);
    }

    @Override
    public void resolver(long casoId, String anterior, String corregido, String fuente,
            String resolucion, String actor) {
        jdbc.update(
                "UPDATE diferencia_datos SET estado='RESUELTA',valor_anterior=?," +
                "valor_corregido=?,fuente=?,resolucion=?,id_resolutor=" +
                "(SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO')," +
                "resuelta_en=CURRENT_TIMESTAMP WHERE id_diferencia=?",
                anterior, corregido, fuente, resolucion, actor, casoId);
    }

    @Override
    public String rolDe(String usuario) {
        return jdbc.queryForObject(
                "SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
                "WHERE u.nombre_usuario=?",
                String.class,
                usuario);
    }
}
