package pe.indumotos.shared.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.indumotos.seguridad.application.port.out.AdministradorRepository;

@Component
@Order(0)
public class AdminBootstrap implements ApplicationRunner {
    private final AdministradorRepository administradores;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    private final boolean recuperar;
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AdminBootstrap.class);

    public AdminBootstrap(AdministradorRepository administradores, PasswordEncoder encoder,
        @Value("${ADMIN_USERNAME:}") String username,
        @Value("${ADMIN_PASSWORD:}") String password,
        @Value("${ADMIN_RECUPERAR_CLAVE:false}") boolean recuperar) {
        this.administradores = administradores;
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
        if (administradores.contarAdministradores() > 0) {
            if (recuperar) recuperarClave();
            return;
        }
        administradores.crearAdministradorInicial(username, encoder.encode(password));
    }

    /**
     * Recuperación de emergencia: solo para quien administra el servidor, cuando el administrador
     * olvidó su contraseña. Con ADMIN_RECUPERAR_CLAVE=true en el .env, al arrancar se asigna
     * ADMIN_PASSWORD a la cuenta ADMIN_USERNAME, se cierran sus sesiones y deberá cambiarla al ingresar.
     * Queda en la bitácora. Después hay que quitar la variable del .env.
     */
    void recuperarClave() {
        String usuario = username.trim().toLowerCase(java.util.Locale.ROOT);
        Long id = administradores.idAdministrador(usuario);
        if (id == null) {
            LOG.warn("Recuperación de emergencia: no existe un administrador con el usuario '{}'. No se cambió nada.", usuario);
            return;
        }
        administradores.restablecerDeEmergencia(id, encoder.encode(password));
        LOG.warn("Recuperación de emergencia: se asignó ADMIN_PASSWORD a '{}'. Deberá cambiarla al ingresar. " +
            "Quita ADMIN_RECUPERAR_CLAVE del .env y reinicia.", usuario);
    }
}
