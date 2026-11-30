package pe.indumotos.inventario.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class FichaAmpliadaService implements FichaAmpliadaUseCase {
    private final FichaAmpliadaRepository fichas;

    public FichaAmpliadaService(FichaAmpliadaRepository fichas) {
        this.fichas = fichas;
    }

    @Override
    public Ficha consultar(long motocicletaId) {
        if (!fichas.existeMotocicleta(motocicletaId, false)) throw noEncontrada();
        return fichas.buscar(motocicletaId).orElseGet(() -> new Ficha(FichaAmpliada.vacia(), null, null));
    }

    @Override
    @Transactional
    public Ficha guardar(long motocicletaId, FichaAmpliada datos, String actor) {
        if (datos == null) throw ReglaNegocioException.invalido("Envía las características de la motocicleta");
        FichaAmpliada limpia = datos.normalizada();
        if (!fichas.existeMotocicleta(motocicletaId, true)) throw noEncontrada();
        long vigente = fichas.buscar(motocicletaId).map(f -> f.datos().version()).orElse(0L);
        if (vigente != limpia.version())
            throw ReglaNegocioException.conflicto("Otra persona cambió esta ficha. Ya se muestran sus datos: revísalos y vuelve a guardar.");
        fichas.guardar(motocicletaId, new FichaAmpliada(limpia.anio(), limpia.cilindrada(), limpia.transmision(),
            limpia.combustible(), limpia.descripcion(), vigente + 1), actor);
        return consultar(motocicletaId);
    }

    private static ReglaNegocioException noEncontrada() {
        return ReglaNegocioException.noEncontrado("Motocicleta no encontrada");
    }
}
