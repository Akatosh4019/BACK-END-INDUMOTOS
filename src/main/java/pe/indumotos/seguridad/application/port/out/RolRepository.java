package pe.indumotos.seguridad.application.port.out;

import java.util.List;
import java.util.Set;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase.Rol;

/** Puerto de salida: roles y sus permisos guardados. */
public interface RolRepository {
    /** Un permiso del catálogo y si el rol lo tiene asignado. */
    record PermisoDelRol(String codigo, String nombre, String descripcion, boolean asignado) {}

    List<Rol> listar(Set<String> rolesBase);

    boolean esAdministradorActivo(String usuario);

    /** @return false si el código ya existe. */
    boolean crear(String codigo, String nombre, String descripcion);

    void editar(long id, String nombre, String descripcion, String estado);

    void quitarPermisos(long id);

    /** @return false si el rol tiene registros relacionados. */
    boolean eliminar(long id);

    List<PermisoDelRol> permisos(long id);

    Set<String> codigosDePermiso();

    void quitarPermiso(long id, String permiso);

    void asignarPermiso(long id, String permiso);
}
