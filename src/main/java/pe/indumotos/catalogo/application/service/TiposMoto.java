package pe.indumotos.catalogo.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase;
import pe.indumotos.catalogo.application.port.out.TiposMotoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Tipos de moto (Lineal, Scooter, Todo terreno…) que el cliente administra sin tocar el código. */
@Service
public class TiposMoto implements TiposMotoUseCase {
    private final TiposMotoRepository tipos;

    public TiposMoto(TiposMotoRepository tipos) { this.tipos = tipos; }

    @Override
    public List<Tipo> listar(boolean incluirInactivos) {
        return tipos.listar(incluirInactivos);
    }

    @Override
    @Transactional
    public Tipo crear(Datos datos) {
        return buscar(tipos.crear(validar(datos, true)));
    }

    @Override
    @Transactional
    public Tipo actualizar(long id, Datos datos) {
        if (tipos.actualizar(id, validar(datos, false)) == 0)
            throw ReglaNegocioException.noEncontrado("Tipo de moto no encontrado");
        return buscar(id);
    }

    private Tipo buscar(long id) {
        return tipos.buscar(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Tipo de moto no encontrado"));
    }

    /** Normaliza y valida. Para crear, el estado por defecto es activo; para editar es obligatorio. */
    static Datos validar(Datos datos, boolean creando) {
        if (datos == null) throw ReglaNegocioException.invalido("Indica los datos del tipo de moto");
        String nombre = datos.nombre() == null ? "" : datos.nombre().trim().replaceAll("\\s+", " ");
        if (nombre.length() < 2 || nombre.length() > 60)
            throw ReglaNegocioException.invalido("El nombre debe tener entre 2 y 60 caracteres");
        String icono = datos.icono() == null || datos.icono().isBlank() ? "bike" : datos.icono().trim();
        if (!icono.matches("[a-z0-9-]{1,40}")) throw ReglaNegocioException.invalido("El ícono no es válido");
        int orden = datos.orden() == null ? 0 : datos.orden();
        if (orden < 0 || orden > 999) throw ReglaNegocioException.invalido("El orden debe estar entre 0 y 999");
        if (!creando && datos.activo() == null) throw ReglaNegocioException.invalido("Indica si el tipo está activo");
        return new Datos(nombre, icono, orden, datos.activo() == null || datos.activo());
    }
}
