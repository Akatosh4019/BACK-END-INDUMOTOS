package pe.indumotos.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.sql.PreparedStatement;
import java.io.IOException;

/** Loads predictable sample data only for the local Docker demo profile. */
@Component
@Profile("demo")
@Order(1)
public class DemoDataBootstrap implements ApplicationRunner {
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
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            // Pass the configured username as data; never concatenate it into SQL.
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT set_config('indumotos.demo_admin', ?, false)")) {
                statement.setString(1, adminUsername);
                statement.execute();
            }
            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/demo/datos_prueba_visual.sql"));
            return null;
        });
        cargarFoto("GUIA-DEMO-001", 1, "GUIA-DEMO-001.png");
        cargarFoto("GUIA-DEMO-002", 1, "GUIA-DEMO-002.png");
        cargarCuentasPorRol();
    }

    /**
     * Una cuenta ficticia por rol para probar el sistema con cada perfil. Solo se crea si
     * DEMO_USUARIOS_CLAVE está definida en .env (mínimo 12 caracteres); la contraseña nunca
     * se escribe en el código y se guarda cifrada. Si la cuenta ya existe, no se modifica.
     */
    private void cargarCuentasPorRol() {
        if (claveCuentasDemo == null || claveCuentasDemo.isBlank()) return;
        if (!pe.indumotos.application.seguridad.PoliticaClave.cumple(claveCuentasDemo))
            throw new IllegalStateException("DEMO_USUARIOS_CLAVE no cumple la política: "
                + pe.indumotos.application.seguridad.PoliticaClave.MENSAJE);
        String hash = encoder.encode(claveCuentasDemo);
        for (CuentaDemo c : CUENTAS_DEMO) {
            int creada = jdbc.update("INSERT INTO usuario (id_rol,nombre_completo,nombre_usuario,clave_hash,tipo_documento,documento,telefono) " +
                "SELECT r.id_rol,?,?,?,?,?,? FROM rol r WHERE r.codigo=? AND r.estado='ACTIVO' " +
                "ON CONFLICT (nombre_usuario) DO NOTHING",
                c.nombre(), c.usuario(), hash, c.documento() == null ? null : "DNI", c.documento(), c.telefono(), c.rol());
            // Solo los roles que trabajan por tienda (PoliticaSedes) usan la tienda de venta.
            if (creada == 1 && c.sede() != null && pe.indumotos.application.trabajadores.PoliticaSedes.requiereTienda(c.rol()))
                jdbc.update("INSERT INTO usuario_tienda (id_usuario,id_tienda,id_asignador) " +
                    "SELECT u.id_usuario,t.id_ubicacion,a.id_usuario FROM usuario u, ubicacion t, usuario a " +
                    "WHERE u.nombre_usuario=? AND t.codigo=? AND t.activo AND a.nombre_usuario=? " +
                    "ON CONFLICT (id_usuario) DO NOTHING", c.usuario(), c.sede(), adminUsername);
            // Cada trabajador tiene una sola sede (PoliticaSedes). También se asigna a una cuenta demo ya creada
            // que aún no la tenga (anterior a la regla), sin tocar las que ya tienen una.
            if (c.sede() != null)
                jdbc.update("INSERT INTO usuario_sede (id_usuario,id_ubicacion,principal,id_asignador) " +
                    "SELECT u.id_usuario,t.id_ubicacion,true,a.id_usuario FROM usuario u, ubicacion t, usuario a " +
                    "WHERE u.nombre_usuario=? AND t.codigo=? AND t.activo AND a.nombre_usuario=? " +
                    "AND NOT EXISTS (SELECT 1 FROM usuario_sede s WHERE s.id_usuario=u.id_usuario) " +
                    "ON CONFLICT DO NOTHING", c.usuario(), c.sede(), adminUsername);
        }
    }

    /** {@code sede}: código de la ubicación donde trabaja; null para los roles que ven todas las sedes. */
    private record CuentaDemo(String rol, String nombre, String usuario, String documento, String telefono, String sede) {}

    /** Datos ficticios coherentes con el trabajo de cada rol. */
    private static final java.util.List<CuentaDemo> CUENTAS_DEMO = java.util.List.of(
        new CuentaDemo("ALMACEN", "Carlos Mendoza Ríos", "cmendoza", "46218357", "912 345 678", "PURUCHUCO_ALM"),
        new CuentaDemo("INVENTARIOS", "Rosa Huamán Torres", "rhuaman", "47302915", "923 456 781", null),
        new CuentaDemo("COMERCIAL", "María Ramos Quispe", "mramos", "45871236", null, "PURUCHUCO_TIENDA"),
        new CuentaDemo("FACTURACION", "Lucía Castro Vega", "lcastro", "48029374", "934 567 812", "PURUCHUCO_TIENDA"),
        new CuentaDemo("ENSAMBLAJE", "Jorge Flores Díaz", "jflores", "44190528", "945 678 123", "PURUCHUCO_ALM"),
        new CuentaDemo("VITRINA", "Mostrador Puruchuco", "vitrina.puruchuco", null, null, "PURUCHUCO_TIENDA"));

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
