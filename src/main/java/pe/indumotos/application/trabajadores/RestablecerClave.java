package pe.indumotos.application.trabajadores;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Administración asigna una contraseña temporal a un trabajador que olvidó la suya.
 * Se cierran sus sesiones y, al ingresar, debe reemplazarla por una propia antes de usar el sistema.
 * La contraseña nunca se guarda en la bitácora: solo queda registrado quién la restableció.
 */
@Service
public class RestablecerClave {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;

    public RestablecerClave(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Transactional
    public void ejecutar(String actor, long usuarioId, String claveTemporal) {
        if (claveTemporal == null || claveTemporal.length() < 12 || claveTemporal.length() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña temporal debe tener entre 12 y 100 caracteres");
        if (!cumpleComposicion(claveTemporal))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "La contraseña temporal debe tener mayúscula, minúscula, número y símbolo, sin espacios");
        var usuarios = jdbc.query("SELECT nombre_usuario FROM usuario WHERE id_usuario=? FOR UPDATE",
            (rs, n) -> rs.getString(1), usuarioId);
        if (usuarios.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabajador no encontrado");
        if (usuarios.getFirst().equals(actor))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Para cambiar tu propia contraseña usa Mi perfil");
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=TRUE, actualizado_en=CURRENT_TIMESTAMP, " +
            "sesion_version=sesion_version+1 WHERE id_usuario=?", encoder.encode(claveTemporal), usuarioId);
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_despues, actor) " +
            "VALUES ('usuario', ?, 'CLAVE', '{\"claveTemporal\": true}'::jsonb, ?)", usuarioId, actor);
    }

    /** Mayúscula, minúscula, número y símbolo, sin espacios (las mismas reglas que muestra la web). */
    static boolean cumpleComposicion(String clave) {
        return clave.codePoints().anyMatch(Character::isUpperCase)
            && clave.codePoints().anyMatch(Character::isLowerCase)
            && clave.codePoints().anyMatch(Character::isDigit)
            && clave.codePoints().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))
            && clave.codePoints().noneMatch(Character::isWhitespace);
    }
}
