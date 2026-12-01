package pe.indumotos.inventario.application.service;

import java.time.Clock;
import java.time.Year;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository;
import pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class FichaAmpliadaService implements FichaAmpliadaUseCase {
    private static final int HISTORIAL_MAXIMO = 50;
    private static final java.time.ZoneId LIMA = java.time.ZoneId.of("America/Lima");

    private final FichaAmpliadaRepository fichas;
    private final FotosMotocicletaRepository fotos;
    private final Clock reloj;

    @Autowired
    public FichaAmpliadaService(FichaAmpliadaRepository fichas, FotosMotocicletaRepository fotos) {
        this(fichas, fotos, Clock.system(LIMA));
    }

    FichaAmpliadaService(FichaAmpliadaRepository fichas, FotosMotocicletaRepository fotos, Clock reloj) {
        this.fichas = fichas;
        this.fotos = fotos;
        this.reloj = reloj;
    }

    @Override
    public Ficha consultar(long motocicletaId) {
        if (!fichas.existeMotocicleta(motocicletaId, false)) throw noEncontrada();
        var catalogo = fichas.referencia(motocicletaId);
        var vigentes = fotos.listar(motocicletaId);
        return fichas.buscar(motocicletaId)
            .map(g -> new Ficha(g.datos(), catalogo, vigentes, g.actualizadoPor(), g.actualizadoEn(),
                g.datos().contradiccionCon(catalogo).map(m -> m + ". Revisa y vuelve a guardar las características.").orElse(null)))
            .orElseGet(() -> new Ficha(FichaAmpliada.vacia(), catalogo, vigentes, null, null, null));
    }

    @Override
    @Transactional
    public Ficha guardar(long motocicletaId, FichaAmpliada datos, String actor) {
        if (datos == null) throw ReglaNegocioException.invalido("Envía las características de la motocicleta");
        FichaAmpliada limpia = datos.normalizada(Year.now(reloj).getValue() + 1);
        if (!fichas.existeMotocicleta(motocicletaId, true)) throw noEncontrada();
        limpia.contradiccionCon(fichas.referencia(motocicletaId)).ifPresent(m -> { throw ReglaNegocioException.invalido(m); });
        long vigente = fichas.buscar(motocicletaId).map(g -> g.datos().version()).orElse(0L);
        if (vigente != limpia.version())
            throw ReglaNegocioException.conflicto("Otra persona cambió esta ficha. Ya se muestran sus datos: revísalos y vuelve a guardar.");
        fichas.guardar(motocicletaId, new FichaAmpliada(limpia.anio(), limpia.cilindrada(), limpia.transmision(),
            limpia.combustible(), limpia.descripcion(), vigente + 1), actor);
        return consultar(motocicletaId);
    }

    @Override
    public List<Cambio> historial(long motocicletaId) {
        if (!fichas.existeMotocicleta(motocicletaId, false)) throw noEncontrada();
        return fichas.historial(motocicletaId, HISTORIAL_MAXIMO);
    }

    private static ReglaNegocioException noEncontrada() {
        return ReglaNegocioException.noEncontrado("Motocicleta no encontrada");
    }
}
