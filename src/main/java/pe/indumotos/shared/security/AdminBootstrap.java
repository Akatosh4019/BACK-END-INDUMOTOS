package pe.indumotos.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(0)
public class AdminBootstrap implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    private final boolean recuperar;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AdminBootstrap.class);

    public AdminBootstrap(JdbcTemplate jdbc, PasswordEncoder encoder,
        @Value("${ADMIN_USERNAME:}") String username,
        @Value("${ADMIN_PASSWORD:}") String password,
        @Value("${ADMIN_RECUPERAR_CLAVE:false}") boolean recuperar) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
        this.recuperar = recuperar;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.length() < 12)
            throw new IllegalStateException("Configurar ADMIN_USERNAME y ADMIN_PASSWORD (mínimo 12 caracteres)");
        // No recrear al administrador inicial si luego cambia su nombre de usuario.
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE r.codigo='ADMIN'", Integer.class);
        if (count != null && count > 0) {
            if (recuperar) recuperarClave();
            return;
        }
        jdbc.update("INSERT INTO usuario (id_rol, nombre_completo, nombre_usuario, clave_hash) " +
            "SELECT id_rol, 'Administrador inicial', ?, ? FROM rol WHERE codigo = 'ADMIN'",
            username, encoder.encode(password));
    }

    /**
     * Recuperación de emergencia: solo para quien administra el servidor, cuando el administrador
     * olvidó su contraseña. Con ADMIN_RECUPERAR_CLAVE=true en el .env, al arrancar se asigna
     * ADMIN_PASSWORD a la cuenta ADMIN_USERNAME, se cierran sus sesiones y deberá cambiarla al ingresar.
     * Queda en la bitácora. Después hay que quitar la variable del .env.
     */
    void recuperarClave() {
        String usuario = username.trim().toLowerCase(java.util.Locale.ROOT);
        Long id = jdbc.query("SELECT u.id_usuario FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.nombre_usuario=? AND r.codigo='ADMIN'", rs -> rs.next() ? rs.getLong(1) : null, usuario);
        if (id == null) {
            LOG.warn("Recuperación de emergencia: no existe un administrador con el usuario '{}'. No se cambió nada.", usuario);
            return;
        }
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=true, sesion_version=sesion_version+1, " +
            "actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", encoder.encode(password), id);
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', 'recuperacion-emergencia')", id);
        LOG.warn("Recuperación de emergencia: se asignó ADMIN_PASSWORD a '{}'. Deberá cambiarla al ingresar. " +
            "Quita ADMIN_RECUPERAR_CLAVE del .env y reinicia.", usuario);
    }
}
