package pe.indumotos.trabajadores.adapter.out.dni;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

/**
 * Consulta de DNI con APIsPERU (https://www.apisperu.com/servicios/dniruc):
 * GET {url}/{dni}?token=... → {"dni", "nombres", "apellidoPaterno", "apellidoMaterno", "codVerifica"}.
 * Si no hay resultados responde {"success": false, "message": "..."}.
 * El token va en la URL, pero la consulta la hace el servidor: nunca llega al navegador.
 */
public class ApisPeruConsultaDni implements ConsultaDni {
    private final RestClient http;
    private final String token;

    public ApisPeruConsultaDni(String url, String token) {
        SimpleClientHttpRequestFactory tiempos = new SimpleClientHttpRequestFactory();
        tiempos.setConnectTimeout(Duration.ofSeconds(5));
        tiempos.setReadTimeout(Duration.ofSeconds(8));
        this.http = RestClient.builder().baseUrl(url).requestFactory(tiempos).build();
        this.token = token == null ? "" : token.trim();
    }

    @Override
    public boolean configurada() { return !token.isEmpty(); }

    @Override
    @SuppressWarnings("unchecked")
    public Optional<PersonaDni> buscar(String dni) {
        if (!configurada()) throw new NoConfigurada();
        Map<String, Object> cuerpo;
        try {
            cuerpo = http.get()
                .uri(u -> u.path("/{dni}").queryParam("token", token).build(dni))
                .accept(MediaType.APPLICATION_JSON)
                .exchange((req, res) -> {
                    int estado = res.getStatusCode().value();
                    Map<String, Object> json;
                    try { json = res.bodyTo(Map.class); } catch (RuntimeException sinCuerpo) { json = null; }
                    if (estado >= 200 && estado < 300) return json;
                    if (estado == 404) return null; // DNI sin resultados
                    // 401/403: token inválido; 429: límite de consultas; 5xx: servicio caído.
                    throw new ProveedorNoDisponible("El proveedor respondió " + estado);
                });
        } catch (RestClientException e) {
            throw new ProveedorNoDisponible("No se pudo conectar con el proveedor");
        }
        return desdeRespuesta(dni, cuerpo);
    }

    /** Convierte la respuesta de APIsPERU; vacío si no hay datos de la persona. */
    static Optional<PersonaDni> desdeRespuesta(String dni, Map<String, Object> cuerpo) {
        if (cuerpo == null || Boolean.FALSE.equals(cuerpo.get("success"))) return Optional.empty();
        String nombres = ConsultaDni.capitalizar(texto(cuerpo.get("nombres")));
        String paterno = ConsultaDni.capitalizar(texto(cuerpo.get("apellidoPaterno")));
        String materno = ConsultaDni.capitalizar(texto(cuerpo.get("apellidoMaterno")));
        if (nombres.isBlank() && paterno.isBlank()) return Optional.empty();
        return Optional.of(new PersonaDni(dni, nombres, paterno, materno));
    }

    private static String texto(Object valor) { return valor == null ? "" : valor.toString(); }
}
