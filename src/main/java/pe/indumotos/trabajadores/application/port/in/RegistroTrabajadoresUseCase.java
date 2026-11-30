package pe.indumotos.trabajadores.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: Administración lista y registra trabajadores y les asigna una contraseña temporal. */
public interface RegistroTrabajadoresUseCase {
    record NuevoTrabajador(String nombreCompleto, String nombreUsuario, String clave, String rolCodigo, Long tiendaId,
        String documento, String telefono, String tipoDocumento, String correo, List<Long> sedes, Long sedePrincipalId) {}
    record UsuarioCreado(Long id, String nombreCompleto, String nombreUsuario, String rolCodigo) {}
    record UsuarioListado(Long id, String nombreCompleto, String nombreUsuario,
        String rolCodigo, String estado, Long tiendaId, String tiendaNombre, String documento,
        String sedePrincipal, int sedes, String revisarSedes) {}
    record PaginaUsuarios(List<UsuarioListado> items, int pagina, int tamano, long totalElementos) {}
    /**
     * Rol que se puede elegir al crear una cuenta (roles activos), con sus reglas de sede: si trabaja por tienda,
     * si la sede es obligatoria, de qué tipos puede ser y si ve todas las sedes.
     */
    record RolAsignable(String codigo, String nombre, String descripcion, boolean requiereTienda,
        int minimoSedes, int maximoSedes, List<String> tiposSede, boolean alcanceGlobal) {}
    /** Datos de identidad y contacto de la ficha del trabajador. */
    record FichaTrabajador(String nombreCompleto, String nombreUsuario, String tipoDocumento, String documento,
        String telefono, String correo, String creadoPor, boolean debeCambiarClave, OffsetDateTime claveTemporalVence) {}
    record CambioDatos(String nombreCompleto, String nombreUsuario, String tipoDocumento, String documento,
        String telefono, String correo) {}
    /** Cambio de contraseña registrado en la bitácora: cuándo, quién lo hizo y cómo (nunca la contraseña). */
    record EventoClave(OffsetDateTime fecha, String actor, String origen) {}

    /** Roles activos para el formulario de nuevo trabajador; Administración va al final. */
    record Disponibilidad(String nombreUsuario, boolean disponible) {}

    Disponibilidad disponibilidad(String nombreUsuario);

    List<RolAsignable> rolesAsignables();

    PaginaUsuarios listar(String buscar, String rol, String estado, long sede, int pagina, int tamano);

    UsuarioCreado crear(NuevoTrabajador datos, String actor);

    /** Contraseña temporal que Administración entrega cuando el trabajador la olvidó. */
    void restablecerClave(long id, String clave, String actor);

    FichaTrabajador ficha(long id);

    /** Administración corrige los datos; si cambia el usuario, se cierran sus sesiones. */
    FichaTrabajador actualizarDatos(long id, CambioDatos cambio, String actor);

    /** Los 10 cambios de contraseña más recientes del trabajador. */
    List<EventoClave> historialClave(long id);
}
