package pe.indumotos.trabajadores.application.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase;
import pe.indumotos.trabajadores.application.port.out.SedesRepository;
import pe.indumotos.trabajadores.domain.PoliticaSedes;

/**
 * Sede donde trabaja cada trabajador (almacén, tienda, taller o despacho). Cada trabajador tiene una sola,
 * que se guarda como principal en usuario_sede. Las reglas por rol están en {@link PoliticaSedes}.
 * Si la sede es una tienda y el rol trabaja por tienda, se copia a usuario_tienda para los módulos de venta.
 */
@Service
public class SedesTrabajador implements SedesTrabajadorUseCase {
    private final SedesRepository repositorio;

    public SedesTrabajador(SedesRepository repositorio) { this.repositorio = repositorio; }

    @Override
    public List<Sede> listar(long usuarioId) {
        return repositorio.sedes(usuarioId);
    }

    @Override
    public List<Sede> consultar(long usuarioId) {
        if (!repositorio.existeUsuario(usuarioId)) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado");
        return listar(usuarioId);
    }

    @Override
    @Transactional
    public List<Sede> cambiar(long usuarioId, List<Long> sedes, Long principalId, String actor) {
        String rol = repositorio.bloquearRol(usuarioId);
        if (rol == null) throw ReglaNegocioException.noEncontrado("Trabajador no encontrado o inactivo");
        return guardar(usuarioId, sedes, principalId, rol, actor);
    }

    /**
     * Reemplaza la sede del trabajador. Se recibe como lista por compatibilidad con clientes anteriores,
     * pero la política admite una sola. {@code principalId}, si llega, debe ser esa misma sede.
     */
    @Override
    @Transactional
    public List<Sede> guardar(long usuarioId, List<Long> sedes, Long principalId, String rol, String actor) {
        var ids = new LinkedHashSet<Long>(sedes == null ? List.of() : sedes);
        ids.remove(null);
        var tipos = new ArrayList<String>();
        for (Long id : ids) {
            String tipo = repositorio.tipoDeSede(id);
            if (tipo == null) throw ReglaNegocioException.invalido("La sede elegida no existe o está inactiva");
            tipos.add(tipo);
        }
        String error = PoliticaSedes.validar(rol, tipos);
        if (error != null) throw ReglaNegocioException.invalido(error);

        repositorio.quitarSedes(usuarioId);
        if (ids.isEmpty()) {
            repositorio.quitarTienda(usuarioId);
            return List.of();
        }
        long sede = ids.iterator().next();
        if (principalId != null && principalId != sede)
            throw ReglaNegocioException.invalido("La sede principal debe ser su sede");
        repositorio.asignarSede(usuarioId, sede, actor);

        // Tienda de venta para los módulos que trabajan por tienda (usuario_tienda, V26).
        if (PoliticaSedes.requiereTienda(rol)) repositorio.asignarTienda(usuarioId, sede, actor);
        else repositorio.quitarTienda(usuarioId);
        return listar(usuarioId);
    }
}
