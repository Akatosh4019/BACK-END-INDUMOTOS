package pe.indumotos.trabajadores.adapter.out.dni;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

/**
 * Consulta de DNI con JSON.pe (https://docs.json.pe): POST {"dni": "########"} con token Bearer.
 * Respuesta: {"success": true, "data": {"nombres", "apellido_paterno", "apellido_materno", ...}}.
 * Alternativa a APIsPERU: se elige con DNI_PROVEEDOR=jsonpe. El token nunca se envía al navegador.
 */
public class JsonPeConsultaDni implements ConsultaDni {
    private final RestClient http;
    private final String token;

    public JsonPeConsultaDni(String url, String token) {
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
            cuerpo = http.post()
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + token)
                .body(Map.of("dni", dni))
                .exchange((req, res) -> {
                    HttpStatusCode estado = res.getStatusCode();
                    Map<String, Object> json;
                    try { json = res.bodyTo(Map.class); } catch (RuntimeException sinCuerpo) { json = null; }
                    if (estado.is2xxSuccessful()) return json;
                    String mensaje = json == null ? "" : String.valueOf(json.getOrDefault("message", ""));
                    // JSON.pe responde 404 tanto si el DNI no existe como si el token no es válido.
                    if (estado.value() == 404 && mensaje.toLowerCase().contains("dni")) return null;
                    throw new ProveedorNoDisponible("El proveedor respondió " + estado.value());
                });
        } catch (RestClientException e) {
            throw new ProveedorNoDisponible("No se pudo conectar con el proveedor");
        }
        return desdeRespuesta(dni, cuerpo);
    }

    /** Convierte la respuesta de JSON.pe; vacío si no hay datos de la persona. */
    @SuppressWarnings("unchecked")
    static Optional<PersonaDni> desdeRespuesta(String dni, Map<String, Object> cuerpo) {
        if (cuerpo == null || Boolean.FALSE.equals(cuerpo.get("success"))) return Optional.empty();
        if (!(cuerpo.get("data") instanceof Map<?, ?> datos)) return Optional.empty();
        Map<String, Object> d = (Map<String, Object>) datos;
        String nombres = ConsultaDni.capitalizar(texto(d.get("nombres")));
        String paterno = ConsultaDni.capitalizar(texto(d.get("apellido_paterno")));
        String materno = ConsultaDni.capitalizar(texto(d.get("apellido_materno")));
        if (nombres.isBlank() && paterno.isBlank()) return Optional.empty();
        return Optional.of(new PersonaDni(dni, nombres, paterno, materno));
    }

    private static String texto(Object valor) { return valor == null ? "" : valor.toString(); }
}
