package pe.indumotos.seguridad.application.port.in;

import java.util.List;

/** Caso de uso: Administración crea, edita y elimina roles y decide sus permisos. */
public interface GestionarRolesUseCase {
    /** {@code base}: rol inicial del sistema (no se elimina). */
    record Rol(long id, String codigo, String nombre, String descripcion, String estado,
        int trabajadores, int permisos, boolean base) {}
    /** {@code bloqueo}: motivo por el que la casilla no se puede cambiar en este rol, o null. */
    record Permiso(String codigo, String nombre, String descripcion, boolean asignado, String bloqueo) {}
    /** {@code rolFijo}: motivo por el que todo el rol es de solo lectura (ADMIN, VITRINA), o null. */
    record Detalle(Rol rol, String rolFijo, List<Permiso> permisos) {}

    List<Rol> listar(String actor);

    Rol crear(String codigo, String nombre, String descripcion, String actor);

    Rol editar(String codigo, String nombre, String descripcion, String estado, String actor);

    void eliminar(String codigo, String actor);

    Detalle consultar(String codigo, String actor);

    Detalle actualizarPermisos(String codigo, List<String> codigos, String actor);
}
