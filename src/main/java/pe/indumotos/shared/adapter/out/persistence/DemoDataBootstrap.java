package pe.indumotos.shared.adapter.out.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import pe.indumotos.seguridad.domain.PoliticaClave;

/**
 * Carga los datos de demostración (solo perfil {@code demo}): sedes, trabajadores de cada rol, catálogo con fichas,
 * guías, motos en distintas etapas, traslados, solicitudes, ventas y casos de prueba. Todo es ficticio.
 *
 * <p>Los datos están en {@code db/demo/datos_demo.sql} (versionado en git para todo el equipo). Se cargan una sola
 * vez en una base nueva. La contraseña común de los trabajadores demo viene de {@code DEMO_USUARIOS_CLAVE} y se guarda
 * cifrada; el administrador conserva la suya ({@code ADMIN_PASSWORD}).</p>
 */
@Component
@Profile("demo")
@Order(1)
public class DemoDataBootstrap implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(DemoDataBootstrap.class);

    private final JdbcTemplate jdbc;
    private final String adminUsername;
    private final PasswordEncoder encoder;
    private final String claveCuentasDemo;

    public DemoDataBootstrap(JdbcTemplate jdbc, @Value("${ADMIN_USERNAME}") String adminUsername,
                             PasswordEncoder encoder, @Value("${DEMO_USUARIOS_CLAVE:}") String claveCuentasDemo) {
        this.jdbc = jdbc;
        this.adminUsername = adminUsername;
        this.encoder = encoder;
        this.claveCuentasDemo = claveCuentasDemo;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (claveCuentasDemo == null || claveCuentasDemo.isBlank()) {
            LOG.warn("Datos demo omitidos: define DEMO_USUARIOS_CLAVE en .env para crear los trabajadores y la simulación.");
            return;
        }
        if (!PoliticaClave.cumple(claveCuentasDemo))
            LOG.warn("DEMO_USUARIOS_CLAVE no cumple la política de contraseñas: úsala solo en este entorno local de prueba.");
        String hash = encoder.encode(claveCuentasDemo);
        String sql;
        try (var archivo = new ClassPathResource("db/demo/datos_demo.sql").getInputStream()) {
            sql = new String(archivo.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer db/demo/datos_demo.sql", ex);
        }
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            // Los valores se pasan como datos (nunca concatenados al SQL).
            try (PreparedStatement config = connection.prepareStatement(
                    "SELECT set_config('indumotos.demo_admin', ?, false), set_config('indumotos.demo_clave_hash', ?, false)")) {
                config.setString(1, adminUsername);
                config.setString(2, hash);
                config.execute();
            }
            // El archivo es un bloque DO (no se divide por ';').
            try (Statement carga = connection.createStatement()) {
                carga.execute(sql);
            }
            // No dejar el hash en la sesión de la conexión que vuelve al pool.
            try (Statement limpiar = connection.createStatement()) {
                limpiar.execute("SELECT set_config('indumotos.demo_clave_hash', '', false)");
            }
            return null;
        });
        cargarFoto("GUIA-DEMO-001", 1, "GUIA-DEMO-001.png");
        cargarFoto("GUIA-DEMO-002", 1, "GUIA-DEMO-002.png");
    }

    private void cargarFoto(String numeroGuia, int orden, String nombre) {
        try (var archivo = new ClassPathResource("db/demo/guias/" + nombre).getInputStream()) {
            byte[] contenido = archivo.readAllBytes();
            jdbc.update("INSERT INTO llegada_guia_imagen " +
                "(id_llegada,orden,nombre_archivo,tipo_mime,tamano,contenido) " +
                "SELECT l.id_llegada,?::smallint,?,'image/png',?,? FROM llegada l " +
                "WHERE l.id_llegada=(SELECT min(id_llegada) FROM llegada WHERE numero_guia=?) " +
                "ON CONFLICT (id_llegada,orden) DO NOTHING",
                orden, nombre, contenido.length, contenido, numeroGuia);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar la imagen de demostración de " + numeroGuia, ex);
        }
    }
}
