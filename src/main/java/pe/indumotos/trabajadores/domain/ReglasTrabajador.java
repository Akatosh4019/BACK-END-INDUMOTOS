package pe.indumotos.trabajadores.domain;

import java.util.List;

/** Reglas puras para el listado y el historial de trabajadores. */
public final class ReglasTrabajador {
    private ReglasTrabajador() {}

    public static boolean requiereTienda(String rolCodigo) {
        return rolCodigo != null && PoliticaSedes.requiereTienda(rolCodigo);
    }

    /** Motivo por el que la sede no cumple la regla del rol (cuentas anteriores a la regla), o null. */
    public static String revisarSedes(String rol, String tipos) {
        return PoliticaSedes.validar(rol, tipos == null || tipos.isBlank() ? List.of() : List.of(tipos.split(",")));
    }

    /** Los registros anteriores al historial de contraseñas no guardan el origen: se deduce del autor. */
    public static String origenClave(String origen, String actor, String usuario) {
        if (origen != null) return origen;
        if (actor == null || actor.startsWith("recuperacion")) return "RECUPERACION";
        return actor.equals(usuario) ? "PERFIL" : "ADMINISTRACION";
    }
}
