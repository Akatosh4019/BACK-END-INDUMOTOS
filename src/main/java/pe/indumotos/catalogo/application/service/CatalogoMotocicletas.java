package pe.indumotos.catalogo.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.catalogo.application.port.in.CatalogoMotocicletasUseCase;
import pe.indumotos.catalogo.application.port.out.CombinacionesRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class CatalogoMotocicletas implements CatalogoMotocicletasUseCase {
    private final CombinacionesRepository combinaciones;

    public CatalogoMotocicletas(CombinacionesRepository combinaciones) { this.combinaciones = combinaciones; }

    @Override
    public List<Opcion> listar() {
        return combinaciones.listarDeModelosActivos();
    }

    @Override
    @Transactional
    public Opcion agregar(String marca, String modelo, String color, String usuario) {
        String m = marca.trim(), mod = modelo.trim(), c = color.trim();
        long id = combinaciones.agregar(m, mod, c, usuario)
            .orElseThrow(() -> ReglaNegocioException.conflicto("La combinación ya existe en el catálogo"));
        combinaciones.asegurarModelo(m, mod);
        return new Opcion(id, m, mod, c, true);
    }

    @Override
    @Transactional
    public Opcion cambiarEstado(long id, boolean activo, String usuario) {
        return combinaciones.cambiarEstado(id, activo, usuario)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("La combinación no existe en el catálogo"));
    }
}
