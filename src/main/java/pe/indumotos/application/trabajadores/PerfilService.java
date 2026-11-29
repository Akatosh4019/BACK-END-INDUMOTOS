package pe.indumotos.application.trabajadores;

import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.seguridad.PoliticaClave;

@Service
public class PerfilService {
    public record Perfil(String nombreCompleto, String nombreUsuario, String rolCodigo,
        String rolNombre, String estado, String tiendaNombre, String documento, String telefono, OffsetDateTime creadoEn,
        OffsetDateTime actualizadoEn, String correo, boolean debeCambiarClave) {}
    private record Cuenta(long id, String nombreUsuario, String claveHash) {}

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    public PerfilService(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public Perfil consultar(String actor) {
        var perfiles = jdbc.query("SELECT u.nombre_completo,u.nombre_usuario,r.codigo,r.nombre,u.estado," +
            "t.nombre,u.documento,u.telefono,u.creado_en,u.actualizado_en,u.correo,u.debe_cambiar_clave FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario " +
            "LEFT JOIN ubicacion t ON t.id_ubicacion=ut.id_tienda " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            (rs, n) -> new Perfil(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6),
                rs.getString(7), rs.getString(8), rs.getObject(9, OffsetDateTime.class),
                rs.getObject(10, OffsetDateTime.class), rs.getString(11), rs.getBoolean(12)), actor);
        if (perfiles.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        return perfiles.getFirst();
    }

    /**
     * Solo Administración cambia su propio nombre de usuario desde el perfil: el nombre identifica
     * quién registró llegadas, solicitudes y ventas, así que los demás roles lo solicitan a Administración.
     */
    @Transactional
    public Perfil cambiarUsuario(String actor, String nuevoNombre, String claveActual) {
        if (!"ADMIN".equals(rolDe(actor)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Solo Administración puede cambiar el nombre de usuario. Solicítalo si lo necesitas.");
        Cuenta cuenta = verificarClave(actor, claveActual);
        jdbc.queryForObject("SELECT set_config('indumotos.actor', ?, true)", String.class, actor);
        String nombre = nuevoNombre == null ? "" : nuevoNombre.trim().toLowerCase(Locale.ROOT);
        if (!nombre.matches("[a-z0-9._-]{3,80}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usa de 3 a 80 letras, números, puntos, guiones o guiones bajos");
        if (nombre.equals(cuenta.nombreUsuario()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe un nombre de usuario distinto");
        try {
            jdbc.update("UPDATE usuario SET nombre_usuario=?, actualizado_en=CURRENT_TIMESTAMP, " +
                "sesion_version=sesion_version+1 WHERE id_usuario=?", nombre, cuenta.id());
        } catch (DuplicateKeyException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese nombre de usuario ya está ocupado");
        }
        return consultar(nombre);
    }

    /** Rol de la cuenta activa que hace la petición (404 si ya no está disponible). */
    String rolDe(String actor) {
        String rol = jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'", rs -> rs.next() ? rs.getString(1) : null, actor);
        if (rol == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        return rol;
    }

    /** Las acciones de seguridad personales (contraseña, sesiones) no aplican a la cuenta compartida de Vitrina. */
    public boolean esCuentaCompartida(String actor) {
        return PoliticaClave.esCuentaCompartida(rolDe(actor));
    }

    @Transactional
    public void confirmarClaveActual(String actor, String claveActual) {
        verificarClave(actor, claveActual);
    }

    @Transactional
    public void cambiarClave(String actor, String claveActual, String claveNueva) {
        // La cuenta compartida de Vitrina no tiene dueño: si cualquiera la cambiara, dejaría fuera a toda la tienda.
        if (PoliticaClave.esCuentaCompartida(rolDe(actor)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "La contraseña de una cuenta compartida la cambia Administración desde Trabajadores");
        Cuenta cuenta = verificarClave(actor, claveActual);
        PoliticaClave.validar(claveNueva);
        if (encoder.matches(claveNueva, cuenta.claveHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña nueva debe ser diferente");
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=false, actualizado_en=CURRENT_TIMESTAMP, " +
            "sesion_version=sesion_version+1 WHERE id_usuario=?", encoder.encode(claveNueva), cuenta.id());
    }

    /**
     * El teléfono es un dato de contacto que no otorga permisos: se actualiza con la sesión vigente,
     * sin pedir la contraseña. El cambio queda en la bitácora (trigger de V34) con su autor.
     */
    @Transactional
    public Perfil cambiarTelefono(String actor, String telefono) {
        var ids = jdbc.query("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' FOR UPDATE",
            (rs, n) -> rs.getLong(1), actor);
        if (ids.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        jdbc.queryForObject("SELECT set_config('indumotos.actor', ?, true)", String.class, actor);
        jdbc.update("UPDATE usuario SET telefono=?,actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?",
            celularPeruano(telefono), ids.getFirst());
        return consultar(actor);
    }

    /** Misma regla que Trabajadores (DatosTrabajador.telefono): celular peruano, vacío quita el teléfono. */
    static String celularPeruano(String telefono) { return DatosTrabajador.telefono(telefono); }

    private Cuenta verificarClave(String actor, String claveActual) {
        if (claveActual == null || claveActual.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe tu contraseña actual");
        var cuentas = jdbc.query("SELECT id_usuario,nombre_usuario,clave_hash FROM usuario " +
            "WHERE nombre_usuario=? AND estado='ACTIVO' FOR UPDATE",
            (rs, n) -> new Cuenta(rs.getLong(1), rs.getString(2), rs.getString(3)), actor);
        if (cuentas.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        Cuenta cuenta = cuentas.getFirst();
        if (!encoder.matches(claveActual, cuenta.claveHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no coincide");
        return cuenta;
    }
}
