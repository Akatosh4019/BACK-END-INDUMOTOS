package pe.indumotos.seguridad.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.seguridad.domain.PoliticaClave;

/**
 * Recuperación de acceso cuando alguien olvidó su contraseña, con aprobación de Administración.
 *
 * - La persona envía una solicitud con su usuario y su documento desde "¿Olvidaste tu contraseña?".
 * - Administración la revisa en Trabajadores: si la aprueba, se genera una contraseña temporal que entrega
 *   en persona y que se debe cambiar al ingresar; si la rechaza, la contraseña no cambia.
 * - Nadie aprueba su propia solicitud. Si el único administrador pierde su acceso, se usa la recuperación
 *   de emergencia del servidor (ADMIN_RECUPERAR_CLAVE).
 *
 * Seguridad: respuestas iguales exista o no la cuenta, límites de solicitudes, cada cambio cierra las
 * sesiones abiertas y queda en la bitácora. No se envían correos.
 */
@Service
public class RecuperacionAcceso {
    static final Duration VIGENCIA_SOLICITUD = Duration.ofHours(24);
    static final int MAX_SOLICITUDES_POR_CUENTA = 3;
    static final int MAX_SOLICITUDES_POR_EQUIPO = 10;
    static final Duration VENTANA_SOLICITUDES = Duration.ofHours(1);

    public record Pendiente(long id, String nombreCompleto, String nombreUsuario, String rolCodigo, OffsetDateTime solicitadaEn) {}
    /** Contraseña temporal para entregar en persona. */
    public record Aprobacion(String claveTemporal) {}

    /** Demasiadas solicitudes desde esa cuenta o equipo en la última hora. */
    public static class DemasiadasSolicitudes extends RuntimeException {
        public DemasiadasSolicitudes() { super("Demasiadas solicitudes"); }
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final SecureRandom azar = new SecureRandom();
    private final Map<String, Deque<Instant>> solicitudes = new ConcurrentHashMap<>();
    private Clock reloj = Clock.systemUTC();

    public RecuperacionAcceso(JdbcTemplate jdbc, PasswordEncoder encoder) {
        this.jdbc = jdbc;
        this.encoder = encoder;
    }

    @Autowired(required = false)
    void setReloj(Clock reloj) { this.reloj = reloj; }

    // ---------------------------------------------------------------- Solicitar

    /**
     * "¿Olvidaste tu contraseña?". No revela si la cuenta existe: siempre termina igual.
     * Si el usuario y el documento coinciden, queda una solicitud pendiente para Administración.
     */
    @Transactional
    public void solicitar(String usuario, String documento, String ip) {
        String dato = usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
        limitar("u:" + dato, MAX_SOLICITUDES_POR_CUENTA);
        if (ip != null) limitar("ip:" + ip, MAX_SOLICITUDES_POR_EQUIPO);
        if (dato.isEmpty() || dato.length() > 160) return;

        var cuenta = jdbc.query("SELECT u.id_usuario, u.documento FROM usuario u WHERE u.estado='ACTIVO' AND u.nombre_usuario=?",
            rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getString(2)} : null, dato);
        if (cuenta == null) return;
        long id = (Long) cuenta[0];
        String doc = (String) cuenta[1];
        String docIngresado = documento == null ? "" : documento.trim().toUpperCase(Locale.ROOT);
        if (doc == null || docIngresado.isEmpty() || !MessageDigest.isEqual(
            doc.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8), docIngresado.getBytes(StandardCharsets.UTF_8))) return;
        // Una solicitud vencida (más de 24 h) se reemplaza por una nueva.
        jdbc.update("DELETE FROM solicitud_acceso WHERE id_usuario=? AND estado='PENDIENTE' AND solicitada_en < ?",
            id, Timestamp.from(reloj.instant().minus(VIGENCIA_SOLICITUD)));
        jdbc.update("INSERT INTO solicitud_acceso(id_usuario) VALUES (?) ON CONFLICT DO NOTHING", id);
    }

    // ---------------------------------------------------------------- Administración

    public List<Pendiente> pendientes() {
        return jdbc.query("SELECT s.id_solicitud, u.nombre_completo, u.nombre_usuario, r.codigo, s.solicitada_en " +
            "FROM solicitud_acceso s JOIN usuario u ON u.id_usuario=s.id_usuario JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE s.estado='PENDIENTE' AND u.estado='ACTIVO' AND s.solicitada_en >= ? ORDER BY s.solicitada_en",
            (rs, n) -> new Pendiente(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class)),
            Timestamp.from(reloj.instant().minus(VIGENCIA_SOLICITUD)));
    }

    /** Administración autoriza: genera una contraseña temporal para entregar en persona. */
    @Transactional
    public Aprobacion aprobar(long idSolicitud, String actor) {
        long idUsuario = bloquearPendiente(idSolicitud);
        Long idActor = idActor(actor);
        if (idActor != null && idActor == idUsuario)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes aprobar tu propia solicitud.");
        String temporal = claveTemporal();
        // La cuenta compartida de Vitrina no tiene dueño que pueda reemplazarla: no se obliga a cambiarla.
        String rol = jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.id_usuario=?",
            rs -> rs.next() ? rs.getString(1) : null, idUsuario);
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(rol);
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=?, clave_temporal_vence=?, " +
            "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", encoder.encode(temporal),
            debeCambiar, debeCambiar ? PoliticaClave.venceTemporal() : null, idUsuario);
        bitacora(idUsuario, actor);
        jdbc.update("UPDATE solicitud_acceso SET estado='APROBADA', metodo='TEMPORAL', id_atendio=?, atendida_en=CURRENT_TIMESTAMP " +
            "WHERE id_solicitud=?", idActor, idSolicitud);
        return new Aprobacion(temporal);
    }

    @Transactional
    public void rechazar(long idSolicitud, String actor, String motivo) {
        bloquearPendiente(idSolicitud);
        String razon = motivo == null ? null : motivo.trim();
        if (razon != null && razon.length() > 300) razon = razon.substring(0, 300);
        jdbc.update("UPDATE solicitud_acceso SET estado='RECHAZADA', motivo_rechazo=?, id_atendio=?, atendida_en=CURRENT_TIMESTAMP " +
            "WHERE id_solicitud=?", razon == null || razon.isEmpty() ? null : razon, idActor(actor), idSolicitud);
    }

    // ---------------------------------------------------------------- Apoyo

    /** Bloquea la solicitud pendiente y devuelve el id del usuario que la pidió. */
    private long bloquearPendiente(long idSolicitud) {
        var s = jdbc.query("SELECT u.id_usuario, s.solicitada_en FROM solicitud_acceso s " +
            "JOIN usuario u ON u.id_usuario=s.id_usuario WHERE s.id_solicitud=? AND s.estado='PENDIENTE' AND u.estado='ACTIVO' " +
            "FOR UPDATE OF s", rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getObject(2, OffsetDateTime.class)} : null,
            idSolicitud);
        if (s == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud ya fue atendida o no existe.");
        if (((OffsetDateTime) s[1]).toInstant().isBefore(reloj.instant().minus(VIGENCIA_SOLICITUD)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud venció. Pide al trabajador que la envíe de nuevo.");
        return (Long) s[0];
    }

    private void bitacora(long idUsuario, String actor) {
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, actor) VALUES ('usuario', ?, 'CLAVE', ?)",
            idUsuario, actor);
    }

    private Long idActor(String actor) {
        return actor == null ? null : jdbc.query("SELECT id_usuario FROM usuario WHERE nombre_usuario=?",
            rs -> rs.next() ? rs.getLong(1) : null, actor);
    }

    private void limitar(String clave, int maximo) {
        Instant ahora = reloj.instant();
        boolean[] excedido = {false};
        solicitudes.compute(clave, (k, v) -> {
            Deque<Instant> lista = v == null ? new ArrayDeque<>() : v;
            while (!lista.isEmpty() && lista.peekFirst().isBefore(ahora.minus(VENTANA_SOLICITUDES))) lista.pollFirst();
            if (lista.size() >= maximo) excedido[0] = true; else lista.addLast(ahora);
            return lista;
        });
        if (solicitudes.size() > 10_000) solicitudes.entrySet().removeIf(e -> e.getValue().isEmpty()
            || e.getValue().peekLast().isBefore(ahora.minus(VENTANA_SOLICITUDES)));
        if (excedido[0]) throw new DemasiadasSolicitudes();
    }

    /** Contraseña temporal de 14 caracteres sin letras confusas. */
    String claveTemporal() {
        String[] grupos = {"ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnopqrstuvwxyz", "23456789", "#$%&*+-=?@"};
        String todos = String.join("", grupos);
        var letras = new java.util.ArrayList<Character>();
        for (String g : grupos) letras.add(g.charAt(azar.nextInt(g.length())));
        while (letras.size() < 14) letras.add(todos.charAt(azar.nextInt(todos.length())));
        java.util.Collections.shuffle(letras, azar);
        var sb = new StringBuilder();
        letras.forEach(sb::append);
        return sb.toString();
    }
}
