package pe.indumotos.application.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HexFormat;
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

/**
 * Recuperación de acceso cuando alguien olvidó su contraseña.
 *
 * - Administración con correo registrado: recibe un código de 6 dígitos (15 minutos, un solo uso, 5 intentos).
 * - Trabajadores: envían una solicitud con su usuario y documento; Administración la aprueba o rechaza.
 *   Al aprobar, si el trabajador tiene correo y hay correo configurado, recibe un código; si no,
 *   se genera una contraseña temporal que Administración le entrega y que deberá cambiar al ingresar.
 *
 * Seguridad: respuestas iguales exista o no la cuenta, límites de solicitudes, solo se guarda el hash
 * del código, cada cambio cierra las sesiones abiertas y queda en la bitácora.
 */
@Service
public class RecuperacionAcceso {
    static final Duration VIGENCIA_CODIGO = Duration.ofMinutes(15);
    static final Duration VIGENCIA_SOLICITUD = Duration.ofHours(24);
    static final int MAX_INTENTOS_CODIGO = 5;
    static final int MAX_SOLICITUDES_POR_CUENTA = 3;
    static final int MAX_SOLICITUDES_POR_EQUIPO = 10;
    static final Duration VENTANA_SOLICITUDES = Duration.ofHours(1);

    public record Pendiente(long id, String nombreCompleto, String nombreUsuario, String rolCodigo, boolean tieneCorreo,
                            OffsetDateTime solicitadaEn) {}
    public record Aprobacion(String metodo, String correoEnmascarado, String claveTemporal) {}

    /** Demasiadas solicitudes desde esa cuenta o equipo en la última hora. */
    public static class DemasiadasSolicitudes extends RuntimeException {
        public DemasiadasSolicitudes() { super("Demasiadas solicitudes"); }
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final Correo correo;
    private final SecureRandom azar = new SecureRandom();
    private final Map<String, Deque<Instant>> solicitudes = new ConcurrentHashMap<>();
    private Clock reloj = Clock.systemUTC();

    public RecuperacionAcceso(JdbcTemplate jdbc, PasswordEncoder encoder, Correo correo) {
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.correo = correo;
    }

    @Autowired(required = false)
    void setReloj(Clock reloj) { this.reloj = reloj; }

    public boolean correoDisponible() { return correo.configurado(); }

    // ---------------------------------------------------------------- Solicitar

    /**
     * "¿Olvidaste tu contraseña?". No revela si la cuenta existe: siempre termina igual.
     * Administración con correo → código por correo. Trabajador con documento correcto → solicitud pendiente.
     */
    @Transactional
    public void solicitar(String usuarioOCorreo, String documento, String ip) {
        String dato = usuarioOCorreo == null ? "" : usuarioOCorreo.trim().toLowerCase(Locale.ROOT);
        limitar("u:" + dato, MAX_SOLICITUDES_POR_CUENTA);
        if (ip != null) limitar("ip:" + ip, MAX_SOLICITUDES_POR_EQUIPO);
        if (dato.isEmpty() || dato.length() > 160) return;

        var cuenta = jdbc.query("SELECT u.id_usuario, r.codigo, u.correo, u.documento, u.nombre_completo FROM usuario u " +
            "JOIN rol r ON r.id_rol=u.id_rol WHERE u.estado='ACTIVO' AND (u.nombre_usuario=? OR lower(u.correo)=?)",
            rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)} : null,
            dato, dato);
        if (cuenta == null) return;
        long id = (Long) cuenta[0];
        String rol = (String) cuenta[1], email = (String) cuenta[2], doc = (String) cuenta[3], nombre = (String) cuenta[4];

        if ("ADMIN".equals(rol)) {
            if (email != null && correo.configurado()) enviarCodigo(id, email, nombre);
            return;
        }
        String docIngresado = documento == null ? "" : documento.trim().toUpperCase(Locale.ROOT);
        if (doc == null || docIngresado.isEmpty() || !MessageDigest.isEqual(
            doc.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8), docIngresado.getBytes(StandardCharsets.UTF_8))) return;
        // Una solicitud vencida (más de 24 h) se reemplaza por una nueva.
        jdbc.update("DELETE FROM solicitud_acceso WHERE id_usuario=? AND estado='PENDIENTE' AND solicitada_en < ?",
            id, Timestamp.from(reloj.instant().minus(VIGENCIA_SOLICITUD)));
        jdbc.update("INSERT INTO solicitud_acceso(id_usuario) VALUES (?) ON CONFLICT DO NOTHING", id);
    }

    // ---------------------------------------------------------------- Código

    /** Usa el código recibido por correo para crear una contraseña nueva. */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void confirmar(String usuarioOCorreo, String codigo, String claveNueva) {
        PoliticaClave.validar(claveNueva);
        String dato = usuarioOCorreo == null ? "" : usuarioOCorreo.trim().toLowerCase(Locale.ROOT);
        String limpio = codigo == null ? "" : codigo.replaceAll("\\s", "");
        var invalido = new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código no es válido o ya venció. Solicita uno nuevo.");
        if (dato.isEmpty() || !limpio.matches("[0-9]{6}")) throw invalido;

        var cuenta = jdbc.query("SELECT id_usuario, correo, nombre_completo, nombre_usuario FROM usuario WHERE estado='ACTIVO' " +
            "AND (nombre_usuario=? OR lower(correo)=?)",
            rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)} : null, dato, dato);
        if (cuenta == null) throw invalido;
        long id = (Long) cuenta[0];
        var vigente = jdbc.query("SELECT id_codigo, codigo_hash FROM codigo_recuperacion WHERE id_usuario=? AND usado_en IS NULL " +
            "AND expira_en > ? AND intentos < ? ORDER BY creado_en DESC LIMIT 1 FOR UPDATE",
            rs -> rs.next() ? new Object[]{rs.getLong(1), rs.getString(2)} : null,
            id, Timestamp.from(reloj.instant()), MAX_INTENTOS_CODIGO);
        if (vigente == null) throw invalido;
        long idCodigo = (Long) vigente[0];
        jdbc.update("UPDATE codigo_recuperacion SET intentos=intentos+1 WHERE id_codigo=?", idCodigo);
        if (!MessageDigest.isEqual(hash(id, limpio).getBytes(StandardCharsets.UTF_8),
            ((String) vigente[1]).getBytes(StandardCharsets.UTF_8))) throw invalido;
        // Misma política que en Mi perfil y Trabajadores: sin el nombre ni el usuario. Se revisa con el código ya
        // válido para no revelar datos de la cuenta; el código sigue vigente para reintentar.
        if (PoliticaClave.contieneDatoPersonal(claveNueva, (String) cuenta[3], (String) cuenta[2]))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, PoliticaClave.MENSAJE_PERSONAL);

        jdbc.update("UPDATE codigo_recuperacion SET usado_en=? WHERE id_usuario=? AND usado_en IS NULL",
            Timestamp.from(reloj.instant()), id);
        jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=false, clave_temporal_vence=NULL, " +
            "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", encoder.encode(claveNueva), id);
        bitacora(id, "recuperacion-correo");
        correo.enviar((String) cuenta[1], "Tu contraseña de Indumotos fue cambiada",
            "Hola " + (String) cuenta[2] + ":\n\nLa contraseña de tu cuenta del sistema de Indumotos se cambió con un código " +
            "de recuperación. Se cerraron tus sesiones abiertas.\n\nSi no fuiste tú, avisa de inmediato a Administración " +
            "o a soporte técnico.\n\n— Sistema de gestión de Indumotos");
    }

    // ---------------------------------------------------------------- Administración

    public List<Pendiente> pendientes() {
        return jdbc.query("SELECT s.id_solicitud, u.nombre_completo, u.nombre_usuario, r.codigo, u.correo IS NOT NULL, s.solicitada_en " +
            "FROM solicitud_acceso s JOIN usuario u ON u.id_usuario=s.id_usuario JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE s.estado='PENDIENTE' AND u.estado='ACTIVO' AND s.solicitada_en >= ? ORDER BY s.solicitada_en",
            (rs, n) -> new Pendiente(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5),
                rs.getObject(6, OffsetDateTime.class)),
            Timestamp.from(reloj.instant().minus(VIGENCIA_SOLICITUD)));
    }

    /** Administración autoriza: código por correo si se puede; si no, contraseña temporal para entregar en persona. */
    @Transactional
    public Aprobacion aprobar(long idSolicitud, String actor) {
        var s = bloquearPendiente(idSolicitud);
        long idUsuario = (Long) s[0];
        String email = (String) s[1], nombre = (String) s[2];
        Long idActor = idActor(actor);
        if (idActor != null && idActor == idUsuario)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes aprobar tu propia solicitud.");
        Aprobacion resultado;
        if (email != null && correo.configurado()) {
            enviarCodigo(idUsuario, email, nombre);
            resultado = new Aprobacion("CORREO", Correo.enmascarar(email), null);
        } else {
            String temporal = claveTemporal();
            // La cuenta compartida de Vitrina no tiene dueño que pueda reemplazarla: no se obliga a cambiarla.
            String rol = jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol WHERE u.id_usuario=?",
                rs -> rs.next() ? rs.getString(1) : null, idUsuario);
            boolean debeCambiar = !PoliticaClave.esCuentaCompartida(rol);
            jdbc.update("UPDATE usuario SET clave_hash=?, debe_cambiar_clave=?, clave_temporal_vence=?, " +
                "sesion_version=sesion_version+1, actualizado_en=CURRENT_TIMESTAMP WHERE id_usuario=?", encoder.encode(temporal),
                debeCambiar, debeCambiar ? PoliticaClave.venceTemporal() : null, idUsuario);
            bitacora(idUsuario, actor);
            resultado = new Aprobacion("TEMPORAL", null, temporal);
        }
        jdbc.update("UPDATE solicitud_acceso SET estado='APROBADA', metodo=?, id_atendio=?, atendida_en=CURRENT_TIMESTAMP " +
            "WHERE id_solicitud=?", resultado.metodo(), idActor, idSolicitud);
        return resultado;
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

    private Object[] bloquearPendiente(long idSolicitud) {
        var s = jdbc.query("SELECT u.id_usuario, u.correo, u.nombre_completo, s.solicitada_en FROM solicitud_acceso s " +
            "JOIN usuario u ON u.id_usuario=s.id_usuario WHERE s.id_solicitud=? AND s.estado='PENDIENTE' AND u.estado='ACTIVO' " +
            "FOR UPDATE OF s", rs -> rs.next()
                ? new Object[]{rs.getLong(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class)} : null,
            idSolicitud);
        if (s == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud ya fue atendida o no existe.");
        if (((OffsetDateTime) s[3]).toInstant().isBefore(reloj.instant().minus(VIGENCIA_SOLICITUD)))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud venció. Pide al trabajador que la envíe de nuevo.");
        return s;
    }

    private void enviarCodigo(long idUsuario, String email, String nombre) {
        String codigo = String.format("%06d", azar.nextInt(1_000_000));
        Instant ahora = reloj.instant();
        jdbc.update("UPDATE codigo_recuperacion SET usado_en=? WHERE id_usuario=? AND usado_en IS NULL", Timestamp.from(ahora), idUsuario);
        jdbc.update("INSERT INTO codigo_recuperacion(id_usuario, codigo_hash, expira_en) VALUES (?,?,?)",
            idUsuario, hash(idUsuario, codigo), Timestamp.from(ahora.plus(VIGENCIA_CODIGO)));
        correo.enviar(email, "Tu código para recuperar el acceso a Indumotos",
            "Hola " + nombre + ":\n\nTu código para crear una nueva contraseña en el sistema de Indumotos es:\n\n    " +
            codigo.substring(0, 3) + " " + codigo.substring(3) + "\n\nVence en 15 minutos y solo se puede usar una vez. " +
            "Escríbelo en la pantalla de acceso, en \"¿Olvidaste tu contraseña?\" → \"Ya tengo un código\".\n\n" +
            "Si no lo pediste, ignora este correo: tu contraseña no cambió.\n\n— Sistema de gestión de Indumotos");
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

    /** SHA-256 del código junto al usuario: un mismo código de otra cuenta no coincide. */
    static String hash(long idUsuario, String codigo) {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((idUsuario + ":" + codigo).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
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
