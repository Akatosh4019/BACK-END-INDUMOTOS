package pe.indumotos.inventario.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase;
import pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository;
import pe.indumotos.inventario.domain.FotoMotocicleta;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class FotosMotocicletaService implements FotosMotocicletaUseCase {
    private final FotosMotocicletaRepository fotos;

    public FotosMotocicletaService(FotosMotocicletaRepository fotos) {
        this.fotos = fotos;
    }

    @Override
    public List<Foto> listar(long motocicletaId) {
        if (!fotos.existeMotocicleta(motocicletaId, false)) throw motoNoEncontrada();
        return fotos.listar(motocicletaId);
    }

    @Override
    public Contenido contenido(long motocicletaId, long fotoId) {
        return fotos.contenido(motocicletaId, fotoId).orElseThrow(FotosMotocicletaService::fotoNoEncontrada);
    }

    @Override
    @Transactional
    public void agregar(long motocicletaId, String mime, byte[] bytes, String actor) {
        String tipo = FotoMotocicleta.validar(mime, bytes);
        // Se bloquea la moto para que dos subidas a la vez no pasen del máximo.
        if (!fotos.existeMotocicleta(motocicletaId, true)) throw motoNoEncontrada();
        if (fotos.listar(motocicletaId).size() >= FotoMotocicleta.MAXIMO)
            throw ReglaNegocioException.conflicto("La moto ya tiene " + FotoMotocicleta.MAXIMO + " fotos. Quita una para adjuntar otra.");
        String huella = FotoMotocicleta.huella(bytes);
        if (fotos.existeHuella(motocicletaId, huella))
            throw ReglaNegocioException.conflicto("Esta foto ya está adjunta a la moto.");
        fotos.guardar(motocicletaId, tipo, bytes, huella, actor);
    }

    @Override
    @Transactional
    public void quitar(long motocicletaId, long fotoId, String actor) {
        if (!fotos.existeMotocicleta(motocicletaId, true)) throw motoNoEncontrada();
        if (!fotos.quitar(motocicletaId, fotoId, actor)) throw fotoNoEncontrada();
    }

    private static ReglaNegocioException motoNoEncontrada() {
        return ReglaNegocioException.noEncontrado("Motocicleta no encontrada");
    }

    private static ReglaNegocioException fotoNoEncontrada() {
        return ReglaNegocioException.noEncontrado("La foto no existe o ya se quitó.");
    }
}
