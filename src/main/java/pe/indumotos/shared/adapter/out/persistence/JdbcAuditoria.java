package pe.indumotos.shared.adapter.out.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pe.indumotos.shared.application.port.out.AuditoriaPort;

/** Guarda el actor en la variable de sesión que leen los triggers de bitácora (válida solo en la transacción). */
@Component
public class JdbcAuditoria implements AuditoriaPort {
    private final JdbcTemplate jdbc;

    public JdbcAuditoria(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public void registrarActor(String actor) {
        jdbc.queryForObject("SELECT set_config('indumotos.actor', ?, true)", String.class, actor);
    }
}
