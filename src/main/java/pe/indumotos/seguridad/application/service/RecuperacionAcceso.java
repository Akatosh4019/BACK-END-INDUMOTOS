package pe.indumotos.seguridad.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.seguridad.application.port.in.RecuperacionAccesoUseCase;
import pe.indumotos.seguridad.application.port.out.RecuperacionAccesoRepository;
import pe.indumotos.seguridad.domain.PoliticaClave;
import pe.indumotos.shared.domain.ReglaNegocioException;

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
public class RecuperacionAcceso implements RecuperacionAccesoUseCase {
    static final Duration VIGENCIA_SOLICITUD = Duration.ofHours(24);
    static final int MAX_SOLICITUDES_POR_CUENTA = 3;
    static final int MAX_SOLICITUDES_POR_EQUIPO = 10;
    static final Duration VENTANA_SOLICITUDES = Duration.ofHours(1);

    private final RecuperacionAccesoRepository repositorio;
    private final PasswordEncoder encoder;
    private final SecureRandom azar = new SecureRandom();
    private final Map<String, Deque<Instant>> solicitudes = new ConcurrentHashMap<>();
    private Clock reloj = Clock.systemUTC();

    public RecuperacionAcceso(RecuperacionAccesoRepository repositorio, PasswordEncoder encoder) {
        this.repositorio = repositorio;
        this.encoder = encoder;
    }

    @Autowired(required = false)
    void setReloj(Clock reloj) { this.reloj = reloj; }

    // ---------------------------------------------------------------- Solicitar

    /**
     * "¿Olvidaste tu contraseña?". No revela si la cuenta existe: siempre termina igual.
     * Si el usuario y el documento coinciden, queda una solicitud pendiente para Administración.
     */
    @Override
    @Transactional
    public void solicitar(String usuario, String documento, String ip) {
        String dato = usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
        limitar("u:" + dato, MAX_SOLICITUDES_POR_CUENTA);
        if (ip != null) limitar("ip:" + ip, MAX_SOLICITUDES_POR_EQUIPO);
        if (dato.isEmpty() || dato.length() > 160) return;

        var cuenta = repositorio.cuentaActiva(dato).orElse(null);
        if (cuenta == null) return;
        long id = cuenta.id();
        String doc = cuenta.documento();
        String docIngresado = documento == null ? "" : documento.trim().toUpperCase(Locale.ROOT);
        if (doc == null || docIngresado.isEmpty() || !MessageDigest.isEqual(
            doc.toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8), docIngresado.getBytes(StandardCharsets.UTF_8))) return;
        // Una solicitud vencida (más de 24 h) se reemplaza por una nueva.
        repositorio.descartarVencidas(id, reloj.instant().minus(VIGENCIA_SOLICITUD));
        repositorio.crearSolicitud(id);
    }

    // ---------------------------------------------------------------- Administración

    @Override
    public List<Pendiente> pendientes() {
        return repositorio.pendientes(reloj.instant().minus(VIGENCIA_SOLICITUD));
    }

    /** Administración autoriza: genera una contraseña temporal para entregar en persona. */
    @Override
    @Transactional
    public Aprobacion aprobar(long idSolicitud, String actor) {
        long idUsuario = bloquearPendiente(idSolicitud);
        Long idActor = idActor(actor);
        if (idActor != null && idActor == idUsuario)
            throw ReglaNegocioException.conflicto("No puedes aprobar tu propia solicitud.");
        String temporal = claveTemporal();
        // La cuenta compartida de Vitrina no tiene dueño que pueda reemplazarla: no se obliga a cambiarla.
        String rol = repositorio.rolDe(idUsuario);
        boolean debeCambiar = !PoliticaClave.esCuentaCompartida(rol);
        repositorio.cambiarClave(idUsuario, encoder.encode(temporal), debeCambiar,
            debeCambiar ? PoliticaClave.venceTemporal() : null);
        repositorio.registrarCambioDeClave(idUsuario, actor);
        repositorio.aprobar(idSolicitud, idActor);
        return new Aprobacion(temporal);
    }

    @Override
    @Transactional
    public void rechazar(long idSolicitud, String actor, String motivo) {
        bloquearPendiente(idSolicitud);
        String razon = motivo == null ? null : motivo.trim();
        if (razon != null && razon.length() > 300) razon = razon.substring(0, 300);
        repositorio.rechazar(idSolicitud, razon == null || razon.isEmpty() ? null : razon, idActor(actor));
    }

    // ---------------------------------------------------------------- Apoyo

    /** Bloquea la solicitud pendiente y devuelve el id del usuario que la pidió. */
    private long bloquearPendiente(long idSolicitud) {
        var s = repositorio.bloquearPendiente(idSolicitud).orElse(null);
        if (s == null) throw ReglaNegocioException.noEncontrado("La solicitud ya fue atendida o no existe.");
        if (s.solicitadaEn().toInstant().isBefore(reloj.instant().minus(VIGENCIA_SOLICITUD)))
            throw ReglaNegocioException.conflicto("La solicitud venció. Pide al trabajador que la envíe de nuevo.");
        return s.idUsuario();
    }

    private Long idActor(String actor) {
        return actor == null ? null : repositorio.idUsuario(actor);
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
