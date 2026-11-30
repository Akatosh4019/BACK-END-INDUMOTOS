package pe.indumotos.trabajadores.adapter.in.web;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

/**
 * Autocompletar el registro de un trabajador a partir de su DNI (RENIEC vía proveedor externo).
 * Solo para quien puede crear cuentas (USUARIOS_CREAR). No guarda nada: Administración revisa
 * los datos y los envía con el formulario de siempre.
 */
@RestController
@RequestMapping("/api/v1/consulta-dni")
public class ConsultaDniController {
    private final ConsultaDni consulta;
    private final JdbcTemplate jdbc;

    public ConsultaDniController(ConsultaDni consulta, JdbcTemplate jdbc) {
        this.consulta = consulta;
        this.jdbc = jdbc;
    }

    public record Respuesta(String dni, String nombres, String apellidoPaterno, String apellidoMaterno,
                            String nombreCompleto, String usuarioSugerido, boolean yaRegistrado) {}

    @GetMapping("/{dni}")
    public ResponseEntity<?> consultar(@PathVariable String dni) {
        if (!ConsultaDni.dniValido(dni))
            return error(HttpStatus.BAD_REQUEST, "El DNI debe tener 8 dígitos.");
        if (!consulta.configurada())
            return error(HttpStatus.SERVICE_UNAVAILABLE,
                "La consulta de DNI no está configurada. Completa los datos a mano.");
        try {
            var persona = consulta.buscar(dni);
            if (persona.isEmpty())
                return error(HttpStatus.NOT_FOUND, "No se encontró ese DNI en RENIEC. Revisa el número o completa los datos a mano.");
            var p = persona.get();
            boolean registrado = Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM usuario WHERE upper(documento)=upper(?))", Boolean.class, dni));
            return ResponseEntity.ok(new Respuesta(p.dni(), p.nombres(), p.apellidoPaterno(), p.apellidoMaterno(),
                p.nombreCompleto(), usuarioLibre(p), registrado));
        } catch (ConsultaDni.ProveedorNoDisponible | ConsultaDni.NoConfigurada e) {
            return error(HttpStatus.SERVICE_UNAVAILABLE,
                "No se pudo consultar RENIEC en este momento. Completa los datos a mano.");
        }
    }

    /** Primera letra del nombre + apellido paterno (sin tildes ni espacios); agrega un número si ya existe. */
    private String usuarioLibre(ConsultaDni.PersonaDni p) {
        String base = usuarioBase(p.nombres(), p.apellidoPaterno());
        if (base.length() < 3) return "";
        String candidato = base;
        for (int n = 2; n < 100 && existeUsuario(candidato); n++) candidato = base + n;
        return candidato;
    }

    static String usuarioBase(String nombres, String apellidoPaterno) {
        String inicial = nombres == null || nombres.isBlank() ? "" : nombres.trim().substring(0, 1);
        String apellido = apellidoPaterno == null ? "" : apellidoPaterno.replaceAll("\\s+", "");
        String sinTildes = Normalizer.normalize(inicial + apellido, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String limpio = sinTildes.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return limpio.length() > 70 ? limpio.substring(0, 70) : limpio;
    }

    private boolean existeUsuario(String usuario) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM usuario WHERE nombre_usuario=?)", Boolean.class, usuario));
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus estado, String mensaje) {
        return ResponseEntity.status(estado).body(Map.of("error", mensaje));
    }
}
