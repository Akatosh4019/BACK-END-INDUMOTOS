package pe.indumotos.catalogo.application.service;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase;
import pe.indumotos.catalogo.application.port.out.ModelosRepository;
import pe.indumotos.catalogo.domain.FichaTecnica;
import pe.indumotos.catalogo.domain.ValidadorImagen;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Detalle administrable de un modelo: ficha técnica, colores con su muestra, portada y fotos de la galería. */
@Service
public class GestionModelos implements GestionModelosUseCase {
    private final ModelosRepository modelos;
    private final FotosModeloUseCase fotos;
    private final AuditoriaPort auditoria;

    public GestionModelos(ModelosRepository modelos, FotosModeloUseCase fotos, AuditoriaPort auditoria) {
        this.modelos = modelos;
        this.fotos = fotos;
        this.auditoria = auditoria;
    }

    @Override
    public List<Modelo> listar() {
        return modelos.listar();
    }

    @Override
    public Detalle detalle(long id) {
        var d = modelos.cabecera(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Modelo no encontrado"));
        return new Detalle(d.id(), d.marca(), d.modelo(), d.descripcion(), d.activo(), d.tienePortada(),
            d.tipoNombre(), d.ficha(), modelos.colores(d.marca(), d.modelo()), fotos.listar(id));
    }

    @Override
    public Imagen portada(long id) {
        return modelos.portada(id).filter(i -> i.contenido() != null)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Imagen no disponible"));
    }

    @Override
    @Transactional
    public Modelo actualizar(long id, String descripcion, boolean activo, boolean quitarImagen, ImagenNueva imagen,
                             String actor) {
        if (descripcion.length() > 1200)
            throw ReglaNegocioException.invalido("La descripción supera 1200 caracteres");
        if (imagen != null && quitarImagen)
            throw ReglaNegocioException.invalido("Elige una imagen nueva o elimina la anterior");
        if (imagen != null) ValidadorImagen.validar(imagen.mime(), imagen.tamano(), imagen.contenido());
        auditoria.registrarActor(actor);
        int cambios = modelos.actualizar(id, descripcion.trim(), activo, quitarImagen,
            imagen == null ? null : imagen.mime(), imagen == null ? null : imagen.contenido());
        if (cambios == 0) throw ReglaNegocioException.noEncontrado("Modelo no encontrado");
        return listar().stream().filter(m -> m.id() == id).findFirst().orElseThrow();
    }

    @Override
    @Transactional
    public Detalle actualizarFicha(long id, FichaTecnica ficha, String actor) {
        if (ficha == null) throw ReglaNegocioException.invalido("Indica la ficha técnica");
        var f = ficha.normalizada();
        if (f.idTipo() != null && !modelos.tipoActivo(f.idTipo()))
            throw ReglaNegocioException.invalido("Elige un tipo de moto activo");
        auditoria.registrarActor(actor);
        if (modelos.actualizarFicha(id, f) == 0) throw ReglaNegocioException.noEncontrado("Modelo no encontrado");
        return detalle(id);
    }

    @Override
    @Transactional
    public Detalle actualizarColor(long id, String color, String colorHex) {
        String hex = normalizarHex(colorHex);
        if (color == null || color.isBlank())
            throw ReglaNegocioException.invalido("Indica el color");
        if (modelos.actualizarColor(id, color.trim(), hex) == 0)
            throw ReglaNegocioException.noEncontrado("Ese color no pertenece al modelo");
        return detalle(id);
    }

    static String normalizarHex(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String hex = valor.trim().toUpperCase(Locale.ROOT);
        if (!hex.startsWith("#")) hex = "#" + hex;
        if (!hex.matches("#[0-9A-F]{6}"))
            throw ReglaNegocioException.invalido("El color debe tener el formato #RRGGBB");
        return hex;
    }
}
