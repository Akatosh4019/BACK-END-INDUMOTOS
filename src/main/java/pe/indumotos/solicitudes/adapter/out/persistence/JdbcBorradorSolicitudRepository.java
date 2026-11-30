package pe.indumotos.solicitudes.adapter.out.persistence;

import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.solicitudes.application.port.out.BorradorSolicitudRepository;

@Repository
public class JdbcBorradorSolicitudRepository implements BorradorSolicitudRepository {
    private final JdbcTemplate jdbc;

    public JdbcBorradorSolicitudRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<String> buscar(String usuario) {
        return jdbc.query("SELECT contenido::text FROM borrador_solicitud WHERE usuario=?",
            (rs, n) -> rs.getString(1), usuario).stream().findFirst();
    }

    @Override
    public void guardar(String usuario, String contenidoJson) {
        jdbc.update("INSERT INTO borrador_solicitud(usuario,contenido) VALUES (?,?::jsonb) " +
            "ON CONFLICT(usuario) DO UPDATE SET contenido=EXCLUDED.contenido,actualizado_en=CURRENT_TIMESTAMP",
            usuario, contenidoJson);
    }

    @Override
    public void eliminar(String usuario) {
        jdbc.update("DELETE FROM borrador_solicitud WHERE usuario=?", usuario);
    }
}
