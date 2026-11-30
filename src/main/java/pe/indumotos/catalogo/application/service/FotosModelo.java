package pe.indumotos.catalogo.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase;
import pe.indumotos.catalogo.application.port.out.FotosModeloRepository;
import pe.indumotos.catalogo.domain.ValidadorImagen;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Galería de fotos de un modelo: hasta {@value #MAXIMO} fotos, opcionalmente asociadas a un color. */
@Service
public class FotosModelo implements FotosModeloUseCase {
    public static final int MAXIMO = 6;

    private final FotosModeloRepository fotos;

    public FotosModelo(FotosModeloRepository fotos) { this.fotos = fotos; }

    @Override
    public List<Foto> listar(long idModelo) {
        return fotos.listar(idModelo);
    }

    @Override
    public Contenido contenido(long idModelo, long idFoto) {
        return fotos.contenido(idModelo, idFoto).orElseThrow(() -> ReglaNegocioException.noEncontrado("Foto no encontrada"));
    }

    @Override
    @Transactional
    public Foto agregar(long idModelo, String color, String mime, byte[] contenido, String actor) {
        ValidadorImagen.validar(mime, contenido == null ? 0 : contenido.length, contenido);
        var modelo = fotos.bloquearModelo(idModelo)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Modelo no encontrado"));
        String colorLimpio = color == null || color.isBlank() ? null : color.trim();
        if (colorLimpio != null && !fotos.colorDelModelo(modelo.marca(), modelo.modelo(), colorLimpio))
            throw ReglaNegocioException.invalido("Ese color no pertenece al modelo");
        if (fotos.contar(idModelo) >= MAXIMO)
            throw ReglaNegocioException.conflicto("Un modelo admite como máximo " + MAXIMO + " fotos");
        Long id = fotos.agregar(idModelo, colorLimpio, mime, contenido, actor);
        return listar(idModelo).stream().filter(f -> id != null && f.id() == id).findFirst().orElseThrow();
    }

    @Override
    @Transactional
    public void eliminar(long idModelo, long idFoto) {
        if (fotos.eliminar(idModelo, idFoto) == 0) throw ReglaNegocioException.noEncontrado("Foto no encontrada");
    }

    @Override
    @Transactional
    public List<Foto> reordenar(long idModelo, List<Long> ids) {
        var actuales = listar(idModelo).stream().map(Foto::id).sorted().toList();
        if (ids == null || ids.stream().distinct().count() != ids.size()
            || !ids.stream().sorted().toList().equals(actuales))
            throw ReglaNegocioException.invalido("Envía todas las fotos del modelo una sola vez");
        for (int i = 0; i < ids.size(); i++) fotos.ordenar(idModelo, ids.get(i), i);
        return listar(idModelo);
    }
}
