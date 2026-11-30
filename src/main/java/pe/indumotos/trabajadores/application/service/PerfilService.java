package pe.indumotos.trabajadores.application.service;

import java.time.OffsetDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.seguridad.domain.PoliticaClave;
import pe.indumotos.shared.security.IntentosLogin;
import pe.indumotos.trabajadores.domain.DatosTrabajador;

/**
 * "Mi perfil": datos de la propia cuenta, teléfono y contraseña.
 * Los datos de identidad (nombre, documento, correo, usuario, rol y tienda) los gestiona Administración
 * desde Trabajadores; aquí la persona solo actualiza su teléfono y su contraseña.
 */
@Service
public class PerfilService {
    /**
     * @param claveActualizadaEn último cambio o restablecimiento de la contraseña (bitácora); null si nunca cambió.
     * @param claveTemporalVence vencimiento de la contraseña entregada por Administración, si está pendiente de cambio.
     */
    public record Perfil(String nombreCompleto, String nombreUsuario, String rolCodigo,
        String rolNombre, String estado, String tiendaNombre, String documento, String telefono, OffsetDateTime creadoEn,
        OffsetDateTime actualizadoEn, String correo, boolean debeCambiarClave,
        OffsetDateTime claveActualizadaEn, OffsetDateTime claveTemporalVence) {}
    private record Cuenta(long id, String nombreUsuario, String nombreCompleto, String claveHash,
        boolean debeCambiarClave, OffsetDateTime claveTemporalVence) {}

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    /** Mismo límite de intentos que el inicio de sesión: protege la contraseña actual aunque haya una sesión abierta. */
    private IntentosLogin intentos = new IntentosLogin();

    public PerfilService(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Autowired(required = false)
    void setIntentos(IntentosLogin intentos) { this.intentos = intentos; }

    @Transactional(readOnly = true)
    public Perfil consultar(String actor) {
        var perfiles = jdbc.query("SELECT u.nombre_completo,u.nombre_usuario,r.codigo,r.nombre,u.estado," +
            "t.nombre,u.documento,u.telefono,u.creado_en,u.actualizado_en,u.correo,u.debe_cambiar_clave," +
            "(SELECT max(b.registrado_en) FROM bitacora_cambio b WHERE b.entidad='usuario' AND b.entidad_id=u.id_usuario " +
            "AND b.accion='CLAVE'),u.clave_temporal_vence FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "LEFT JOIN usuario_tienda ut ON ut.id_usuario=u.id_usuario " +
            "LEFT JOIN ubicacion t ON t.id_ubicacion=ut.id_tienda " +
            "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            (rs, n) -> new Perfil(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6),
                rs.getString(7), rs.getString(8), rs.getObject(9, OffsetDateTime.class),
                rs.getObject(10, OffsetDateTime.class), rs.getString(11), rs.getBoolean(12),
                rs.getObject(13, OffsetDateTime.class), rs.getObject(14, OffsetDateTime.class)), actor);
        if (perfiles.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        return perfiles.getFirst();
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

    /**
     * Cambia la propia contraseña (también reemplaza la temporal o inicial que entregó Administración).
     * Exige la política única, que no contenga el nombre ni el usuario y que sea distinta de la actual.
     * Queda en la bitácora sin guardar la contraseña y cierra las sesiones abiertas.
     */
    @Transactional
    public void cambiarClave(String actor, String claveActual, String claveNueva) {
        // La cuenta compartida de Vitrina no tiene dueño: si cualquiera la cambiara, dejaría fuera a toda la tienda.
        if (PoliticaClave.esCuentaCompartida(rolDe(actor)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "La contraseña de una cuenta compartida la cambia Administración desde Trabajadores");
        Cuenta cuenta = verificarClave(actor, claveActual);
        if (cuenta.debeCambiarClave() && PoliticaClave.vencida(cuenta.claveTemporalVence()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, PoliticaClave.MENSAJE_VENCIDA);
        PoliticaClave.validar(claveNueva, cuenta.nombreUsuario(), cuenta.nombreCompleto());
        if (encoder.matches(claveNueva, cuenta.claveHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña nueva debe ser distinta de la actual");
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=false, clave_temporal_vence=NULL, " +
            "actualizado_en=CURRENT_TIMESTAMP, sesion_version=sesion_version+1 WHERE id_usuario=?",
            encoder.encode(claveNueva), cuenta.id());
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_despues, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', '{\"origen\": \"PERFIL\"}'::jsonb, ?)", cuenta.id(), actor);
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
        intentos.comprobar(actor, null);
        var cuentas = jdbc.query("SELECT id_usuario,nombre_usuario,nombre_completo,clave_hash,debe_cambiar_clave," +
            "clave_temporal_vence FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' FOR UPDATE",
            (rs, n) -> new Cuenta(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getBoolean(5), rs.getObject(6, OffsetDateTime.class)), actor);
        if (cuentas.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no disponible");
        Cuenta cuenta = cuentas.getFirst();
        if (!encoder.matches(claveActual, cuenta.claveHash())) {
            intentos.registrarFallo(actor, null);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no coincide");
        }
        intentos.registrarExito(actor);
        return cuenta;
    }
}
