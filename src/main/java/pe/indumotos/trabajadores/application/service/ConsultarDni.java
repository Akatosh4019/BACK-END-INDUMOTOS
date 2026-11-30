package pe.indumotos.trabajadores.application.service;

import java.text.Normalizer;
import java.util.Locale;
import org.springframework.stereotype.Service;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.application.port.in.ConsultarDniUseCase;
import pe.indumotos.trabajadores.application.port.out.ConsultaDni;
import pe.indumotos.trabajadores.application.port.out.RegistroUsuariosPort;

@Service
public class ConsultarDni implements ConsultarDniUseCase {
    private final ConsultaDni consulta;
    private final RegistroUsuariosPort registro;

    public ConsultarDni(ConsultaDni consulta, RegistroUsuariosPort registro) {
        this.consulta = consulta;
        this.registro = registro;
    }

    @Override
    public Respuesta consultar(String dni) {
        if (!ConsultaDni.dniValido(dni)) throw ReglaNegocioException.invalido("El DNI debe tener 8 dígitos.");
        if (!consulta.configurada())
            throw ReglaNegocioException.noDisponible("La consulta de DNI no está configurada. Completa los datos a mano.");
        try {
            var p = consulta.buscar(dni).orElseThrow(() -> ReglaNegocioException.noEncontrado(
                "No se encontró ese DNI en RENIEC. Revisa el número o completa los datos a mano."));
            return new Respuesta(p.dni(), p.nombres(), p.apellidoPaterno(), p.apellidoMaterno(),
                p.nombreCompleto(), usuarioLibre(p), registro.existeDocumento(dni));
        } catch (ConsultaDni.ProveedorNoDisponible | ConsultaDni.NoConfigurada e) {
            throw ReglaNegocioException.noDisponible("No se pudo consultar RENIEC en este momento. Completa los datos a mano.");
        }
    }

    /** Primera letra del nombre + apellido paterno (sin tildes ni espacios); agrega un número si ya existe. */
    private String usuarioLibre(ConsultaDni.PersonaDni p) {
        String base = usuarioBase(p.nombres(), p.apellidoPaterno());
        if (base.length() < 3) return "";
        String candidato = base;
        for (int n = 2; n < 100 && registro.existeUsuario(candidato); n++) candidato = base + n;
        return candidato;
    }

    public static String usuarioBase(String nombres, String apellidoPaterno) {
        String inicial = nombres == null || nombres.isBlank() ? "" : nombres.trim().substring(0, 1);
        String apellido = apellidoPaterno == null ? "" : apellidoPaterno.replaceAll("\\s+", "");
        String sinTildes = Normalizer.normalize(inicial + apellido, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String limpio = sinTildes.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return limpio.length() > 70 ? limpio.substring(0, 70) : limpio;
    }
}
