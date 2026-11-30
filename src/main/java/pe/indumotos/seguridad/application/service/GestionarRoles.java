package pe.indumotos.seguridad.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase;
import pe.indumotos.seguridad.application.port.out.RolRepository;
import pe.indumotos.seguridad.domain.PoliticaPermisos;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class GestionarRoles implements GestionarRolesUseCase {
    private static final Set<String> ROLES_BASE = Set.of("ADMIN", "ALMACEN", "INVENTARIOS",
        "COMERCIAL", "FACTURACION", "ENSAMBLAJE", "VITRINA");

    private final RolRepository roles;
    private final AuditoriaPort auditoria;

    public GestionarRoles(RolRepository roles, AuditoriaPort auditoria) {
        this.roles = roles;
        this.auditoria = auditoria;
    }

    @Override
    public List<Rol> listar(String actor) {
        exigirAdministrador(actor);
        return roles.listar(ROLES_BASE);
    }

    @Override
    @Transactional
    public Rol crear(String codigo, String nombre, String descripcion, String actor) {
        exigirAdministrador(actor);
        if (codigo == null || !codigo.matches("[A-Za-z][A-Za-z0-9_]{2,49}"))
            throw ReglaNegocioException.invalido("El código debe tener entre 3 y 50 letras, números o guiones bajos");
        String valor = codigo.toUpperCase(Locale.ROOT);
        String nombreValido = validarNombre(nombre);
        String descripcionValida = validarDescripcion(descripcion);
        auditoria.registrarActor(actor);
        if (!roles.crear(valor, nombreValido, descripcionValida))
            throw ReglaNegocioException.conflicto("El código del rol ya existe");
        return buscar(valor);
    }

    @Override
    @Transactional
    public Rol editar(String codigo, String nombre, String descripcion, String estado, String actor) {
        exigirAdministrador(actor);
        Rol rol = buscar(codigo);
        if ("ADMIN".equals(rol.codigo()))
            throw ReglaNegocioException.invalido("El rol ADMIN está protegido");
        if (!("ACTIVO".equals(estado) || "INACTIVO".equals(estado)))
            throw ReglaNegocioException.invalido("Selecciona un estado válido");
        String nombreValido = validarNombre(nombre);
        String descripcionValida = validarDescripcion(descripcion);
        if ("INACTIVO".equals(estado) && rol.trabajadores() > 0)
            throw ReglaNegocioException.conflicto("Reasigna primero los trabajadores de este rol");
        auditoria.registrarActor(actor);
        roles.editar(rol.id(), nombreValido, descripcionValida, estado);
        return buscar(rol.codigo());
    }

    @Override
    @Transactional
    public void eliminar(String codigo, String actor) {
        exigirAdministrador(actor);
        Rol rol = buscar(codigo);
        if (ROLES_BASE.contains(rol.codigo()))
            throw ReglaNegocioException.invalido("Los roles iniciales no se eliminan");
        if (rol.trabajadores() > 0)
            throw ReglaNegocioException.conflicto("Reasigna primero los trabajadores de este rol");
        auditoria.registrarActor(actor);
        roles.quitarPermisos(rol.id());
        if (!roles.eliminar(rol.id()))
            throw ReglaNegocioException.conflicto("El rol tiene registros relacionados y no puede eliminarse");
    }

    @Override
    public Detalle consultar(String codigo, String actor) {
        exigirAdministrador(actor);
        Rol rol = buscar(codigo);
        var permisos = roles.permisos(rol.id()).stream().map(p -> new Permiso(p.codigo(), p.nombre(),
            p.descripcion(), "ADMIN".equals(rol.codigo()) || p.asignado(),
            PoliticaPermisos.motivoBloqueo(rol.codigo(), p.codigo()))).toList();
        return new Detalle(rol, PoliticaPermisos.motivoRolFijo(rol.codigo()), permisos);
    }

    @Override
    @Transactional
    public Detalle actualizarPermisos(String codigo, List<String> codigos, String actor) {
        exigirAdministrador(actor);
        Rol rol = buscar(codigo);
        if (!"ACTIVO".equals(rol.estado()))
            throw ReglaNegocioException.invalido("No se puede editar un rol inactivo");
        if (codigos == null)
            throw ReglaNegocioException.invalido("Indica los permisos del rol");
        Set<String> elegidos = new HashSet<>(codigos);
        if (elegidos.size() != codigos.size() || elegidos.stream().anyMatch(c -> c == null || c.isBlank()))
            throw ReglaNegocioException.invalido("Hay permisos repetidos o vacíos");
        Set<String> disponibles = roles.codigosDePermiso();
        if (!disponibles.containsAll(elegidos))
            throw ReglaNegocioException.invalido("Hay permisos desconocidos");
        String error = PoliticaPermisos.validar(rol.codigo(), elegidos, disponibles);
        if (error != null) throw ReglaNegocioException.invalido(error);
        auditoria.registrarActor(actor);
        for (Permiso permiso : consultar(codigo, actor).permisos()) {
            if (permiso.asignado() && !elegidos.contains(permiso.codigo()))
                roles.quitarPermiso(rol.id(), permiso.codigo());
        }
        for (String permiso : elegidos) roles.asignarPermiso(rol.id(), permiso);
        return consultar(codigo, actor);
    }

    private String validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank() || nombre.trim().length() > 100)
            throw ReglaNegocioException.invalido("El nombre debe tener entre 1 y 100 caracteres");
        return nombre.trim();
    }

    private String validarDescripcion(String descripcion) {
        if (descripcion != null && descripcion.trim().length() > 300)
            throw ReglaNegocioException.invalido("La descripción supera 300 caracteres");
        return descripcion == null || descripcion.isBlank() ? null : descripcion.trim();
    }

    private Rol buscar(String codigo) {
        return roles.listar(ROLES_BASE).stream().filter(r -> r.codigo().equalsIgnoreCase(codigo))
            .findFirst().orElseThrow(() -> ReglaNegocioException.noEncontrado("Rol no encontrado"));
    }

    private void exigirAdministrador(String actor) {
        if (actor == null || !roles.esAdministradorActivo(actor))
            throw ReglaNegocioException.prohibido("Solo Administración puede editar roles");
    }
}
