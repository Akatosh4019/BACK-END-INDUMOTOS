package pe.indumotos.trabajadores.adapter.out.dni;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;

/**
 * Elige el proveedor de consulta de DNI desde el .env:
 * DNI_PROVEEDOR=apisperu (por defecto) o jsonpe; DNI_API_TOKEN con el token; DNI_API_URL opcional.
 */
@Configuration
public class ConsultaDniConfig {
    static final String URL_APISPERU = "https://dniruc.apisperu.com/api/v1/dni";
    static final String URL_JSONPE = "https://api.json.pe/api/dni";

    @Bean
    ConsultaDni consultaDni(@Value("${DNI_PROVEEDOR:apisperu}") String proveedor,
                            @Value("${DNI_API_TOKEN:}") String token,
                            @Value("${DNI_API_URL:}") String url) {
        String elegido = proveedor == null ? "apisperu" : proveedor.trim().toLowerCase(Locale.ROOT);
        boolean sinUrl = url == null || url.isBlank();
        return switch (elegido) {
            case "jsonpe", "json.pe" -> new JsonPeConsultaDni(sinUrl ? URL_JSONPE : url.trim(), token);
            case "apisperu", "apis-peru", "" -> new ApisPeruConsultaDni(sinUrl ? URL_APISPERU : url.trim(), token);
            default -> throw new IllegalStateException("DNI_PROVEEDOR no reconocido: use apisperu o jsonpe");
        };
    }
}
