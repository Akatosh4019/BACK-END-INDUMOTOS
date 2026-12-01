package pe.indumotos.inventario.adapter.out.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.out.PreparacionRepository;

@Repository
public class JdbcPreparacionRepository implements PreparacionRepository {
    private final JdbcTemplate jdbc;

    public JdbcPreparacionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public void registrar(long motoId, String etapa, String motivo, long actorId) {
        jdbc.update(
                "INSERT INTO preparacion_motocicleta_evento(id_motocicleta, estado, motivo, " +
                "id_actor) VALUES (?,?,?,?)",
                motoId, etapa, motivo, actorId);
    }

    @Override
    public int registrarSiCambia(long motoId, String etapa, String motivo, String usuario) {
        return jdbc.update(
                "INSERT INTO preparacion_motocicleta_evento(id_motocicleta, estado, motivo, " +
                "id_actor) " +
                "SELECT ?, ?, ?, u.id_usuario FROM usuario u WHERE u.nombre_usuario=? " +
                "AND coalesce((SELECT p.estado FROM preparacion_motocicleta_evento p " +
                "WHERE p.id_motocicleta=? " +
                "ORDER BY p.id_evento DESC LIMIT 1), '') <> ?",
                motoId, etapa, motivo, usuario, motoId, etapa);
    }
}
