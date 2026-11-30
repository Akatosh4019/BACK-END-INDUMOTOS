package pe.indumotos.trabajadores.adapter.out.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.trabajadores.application.port.out.RegistroUsuariosPort;

@Repository
public class JdbcRegistroUsuarios implements RegistroUsuariosPort {
    private final JdbcTemplate jdbc;

    public JdbcRegistroUsuarios(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public boolean existeDocumento(String documento) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM usuario WHERE upper(documento)=upper(?))", Boolean.class, documento));
    }

    @Override
    public boolean existeUsuario(String nombreUsuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM usuario WHERE nombre_usuario=?)", Boolean.class, nombreUsuario));
    }
}
