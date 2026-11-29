package pe.indumotos.application.seguridad;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/**
 * Reglas sobre qué permisos puede tener cada rol. Fuente única para validar cambios
 * y para que la pantalla de Roles y permisos muestre qué casillas están bloqueadas y por qué.
 */
public final class PoliticaPermisos {
    /** Permisos de administración del sistema: solo los tiene el rol ADMIN. */
    public static final Set<String> RESERVADOS_ADMIN = Set.of("USUARIOS_CREAR", "USUARIOS_CONSULTAR",
        "USUARIOS_DESACTIVAR", "PERMISOS_ASIGNAR", "CATALOGO_GESTIONAR", "COMPANIA_CONSULTAR", "REPORTES_CONSULTAR");

    /** Roles con permisos fijos que no se pueden cambiar desde la pantalla. */
    public static final Map<String, Set<String>> PERMISOS_FIJOS = Map.of("VITRINA", Set.of("CATALOGO_VER"));

    /** Cuentas que son una pantalla (no una persona): sin menú, sin aviso de inactividad. */
    private static final Set<String> ROLES_PANTALLA = Set.of("VITRINA");

    private PoliticaPermisos() {}

    /** Cómo se usa la sesión de la cuenta: PANTALLA (Vitrina) o TRABAJADOR. */
    public static String modoSesion(String rol) {
        return ROLES_PANTALLA.contains(rol) ? "PANTALLA" : "TRABAJADOR";
    }

    /** Motivo por el que los permisos del rol no se editan, o {@code null} si se pueden editar. */
    public static String motivoRolFijo(String rol) {
        if ("ADMIN".equals(rol)) return "Administración conserva todos los permisos.";
        if ("VITRINA".equals(rol))
            return "La pantalla de mostrador solo puede ver el catálogo. Para más accesos, crea una cuenta de trabajador.";
        return null;
    }

    /** Motivo por el que un permiso no se puede marcar en este rol, o {@code null} si está permitido. */
    public static String motivoBloqueo(String rol, String permiso) {
        if ("ADMIN".equals(rol)) return null;
        if (RESERVADOS_ADMIN.contains(permiso)) return "Reservado para Administración";
        if ("VENTAS_REGISTRAR".equals(permiso) && !"FACTURACION".equals(rol)) return "Solo Facturación registra ventas";
        Set<String> fijos = PERMISOS_FIJOS.get(rol);
        if (fijos != null && !fijos.contains(permiso)) return "No disponible para la pantalla de mostrador";
        return null;
    }

    /** Valida el conjunto de permisos elegido para un rol; devuelve el error o {@code null}. */
    public static String validar(String rol, Set<String> elegidos, Collection<String> disponibles) {
        if ("ADMIN".equals(rol)) return elegidos.containsAll(disponibles) ? null : motivoRolFijo(rol);
        Set<String> fijos = PERMISOS_FIJOS.get(rol);
        if (fijos != null) return fijos.equals(elegidos) ? null : motivoRolFijo(rol);
        for (String permiso : elegidos) {
            String motivo = motivoBloqueo(rol, permiso);
            if (motivo != null) return "El rol incluye permisos reservados (" + permiso + ": " + motivo + ")";
        }
        return null;
    }
}
