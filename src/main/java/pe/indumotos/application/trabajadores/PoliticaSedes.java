package pe.indumotos.application.trabajadores;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reglas sobre en qué sedes trabaja cada rol. Fuente única para crear cuentas, cambiar sedes,
 * cambiar el rol, asignar la tienda de venta y para el formulario de Trabajadores.
 * - Vitrina: exactamente una tienda (la pantalla muestra el stock de esa tienda).
 * - Comercial y Facturación: una o varias tiendas.
 * - Administración: no necesita sede (consulta todas).
 * - Los demás roles, incluidos los creados en Roles y permisos: una o varias sedes de cualquier tipo.
 */
public final class PoliticaSedes {
    /** Tipos de sede que puede tener un rol y cuántas como mínimo y como máximo. */
    public record Regla(Set<String> tipos, int minimo, int maximo) {
        public boolean soloTiendas() { return tipos.equals(Set.of("TIENDA")); }
    }

    public static final int MAXIMO_SEDES = 10;
    private static final Set<String> TODAS = Set.of("ALMACEN", "TIENDA", "TALLER", "DESPACHO");
    private static final Map<String, Regla> REGLAS = Map.of(
        "VITRINA", new Regla(Set.of("TIENDA"), 1, 1),
        "COMERCIAL", new Regla(Set.of("TIENDA"), 1, MAXIMO_SEDES),
        "FACTURACION", new Regla(Set.of("TIENDA"), 1, MAXIMO_SEDES),
        "ADMIN", new Regla(TODAS, 0, MAXIMO_SEDES));
    private static final Regla POR_DEFECTO = new Regla(TODAS, 1, MAXIMO_SEDES);

    private PoliticaSedes() {}

    public static Regla regla(String rol) { return REGLAS.getOrDefault(rol, POR_DEFECTO); }

    /** El rol trabaja en tiendas concretas (vende o muestra stock de una tienda). */
    public static boolean requiereTienda(String rol) { return regla(rol).soloTiendas(); }

    /** Roles que trabajan por tienda, para consultas SQL. */
    public static List<String> rolesConTienda() {
        return REGLAS.entrySet().stream().filter(e -> e.getValue().soloTiendas()).map(Map.Entry::getKey).sorted().toList();
    }

    /**
     * Valida las sedes elegidas para un rol a partir de sus tipos (ALMACEN, TIENDA…).
     * Devuelve el mensaje de error para el usuario, o {@code null} si son válidas.
     */
    public static String validar(String rol, Collection<String> tiposElegidos) {
        Regla r = regla(rol);
        int cantidad = tiposElegidos.size();
        if (cantidad < r.minimo())
            return r.soloTiendas() ? "Elige la tienda donde trabajará" : "Elige al menos una sede donde trabaja";
        if (cantidad > r.maximo())
            return r.maximo() == 1 ? "Una cuenta de Vitrina pertenece a una sola tienda"
                : "Un trabajador puede tener hasta " + r.maximo() + " sedes";
        if (!r.tipos().containsAll(tiposElegidos))
            return r.soloTiendas() ? "Este rol solo puede trabajar en tiendas" : "Tipo de sede no válido";
        return null;
    }
}
