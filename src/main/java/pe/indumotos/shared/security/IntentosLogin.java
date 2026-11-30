package pe.indumotos.shared.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Límite de intentos fallidos de inicio de sesión.
 * - Por cuenta: 5 fallos en 15 minutos bloquean esa cuenta 5 minutos.
 * - Por equipo (IP): 20 fallos en 15 minutos bloquean ese equipo 5 minutos. Es más alto porque en una
 *   tienda varias personas comparten la misma conexión.
 * Se guarda en memoria: al reiniciar el servidor los contadores vuelven a cero.
 */
@Component
public class IntentosLogin {
    static final int MAX_POR_CUENTA = 5;
    static final int MAX_POR_EQUIPO = 20;
    static final Duration VENTANA = Duration.ofMinutes(15);
    static final Duration BLOQUEO = Duration.ofMinutes(5);

    /** El inicio de sesión está bloqueado temporalmente. */
    public static class Bloqueado extends RuntimeException {
        private final long segundos;
        public Bloqueado(long segundos) { super("Demasiados intentos"); this.segundos = segundos; }
        public long segundos() { return segundos; }
    }

    private record Registro(Deque<Instant> fallos, Instant bloqueadoHasta) {}

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final Clock reloj;

    public IntentosLogin() { this(Clock.systemUTC()); }
    IntentosLogin(Clock reloj) { this.reloj = reloj; }

    /** Lanza {@link Bloqueado} si la cuenta o el equipo están bloqueados. */
    public void comprobar(String usuario, String ip) {
        Instant ahora = reloj.instant();
        long espera = Math.max(espera(cuenta(usuario), ahora), espera(equipo(ip), ahora));
        if (espera > 0) throw new Bloqueado(espera);
    }

    public void registrarFallo(String usuario, String ip) {
        Instant ahora = reloj.instant();
        fallo(cuenta(usuario), MAX_POR_CUENTA, ahora);
        fallo(equipo(ip), MAX_POR_EQUIPO, ahora);
    }

    /** Un ingreso correcto limpia los fallos de esa cuenta. */
    public void registrarExito(String usuario) {
        if (cuenta(usuario) != null) registros.remove(cuenta(usuario));
    }

    private long espera(String clave, Instant ahora) {
        if (clave == null) return 0;
        Registro r = registros.get(clave);
        if (r == null || r.bloqueadoHasta() == null || !ahora.isBefore(r.bloqueadoHasta())) return 0;
        return Math.max(1, Duration.between(ahora, r.bloqueadoHasta()).toSeconds());
    }

    private void fallo(String clave, int maximo, Instant ahora) {
        if (clave == null) return;
        registros.compute(clave, (k, r) -> {
            Deque<Instant> fallos = r == null ? new ArrayDeque<>() : r.fallos();
            Instant hasta = r == null ? null : r.bloqueadoHasta();
            if (hasta != null && !ahora.isBefore(hasta)) { fallos.clear(); hasta = null; }
            while (!fallos.isEmpty() && fallos.peekFirst().isBefore(ahora.minus(VENTANA))) fallos.pollFirst();
            fallos.addLast(ahora);
            if (fallos.size() >= maximo) { hasta = ahora.plus(BLOQUEO); fallos.clear(); }
            return new Registro(fallos, hasta);
        });
        if (registros.size() > 10_000) limpiarViejos(ahora);
    }

    private void limpiarViejos(Instant ahora) {
        registros.entrySet().removeIf(e -> (e.getValue().bloqueadoHasta() == null || !ahora.isBefore(e.getValue().bloqueadoHasta()))
            && (e.getValue().fallos().isEmpty() || e.getValue().fallos().peekLast().isBefore(ahora.minus(VENTANA))));
    }

    private static String cuenta(String usuario) {
        return usuario == null || usuario.isBlank() ? null : "u:" + usuario.trim().toLowerCase(Locale.ROOT);
    }

    private static String equipo(String ip) {
        return ip == null || ip.isBlank() ? null : "ip:" + ip;
    }
}
