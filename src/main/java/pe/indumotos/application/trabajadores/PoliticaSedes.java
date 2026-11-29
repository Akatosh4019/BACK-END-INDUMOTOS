package pe.indumotos.application.trabajadores;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reglas sobre dónde trabaja cada rol. Fuente única para crear cuentas, cambiar la sede, cambiar el rol,
 * asignar la tienda de venta, el alcance de las bandejas y el formulario de Trabajadores.
 *
 * <p>Según el análisis del negocio (entrevistas 3 y 4), cada trabajador trabaja en <b>una sola sede</b>
 * (Moisés en el almacén, Comercial y Facturación en su tienda). El rol decide de qué tipo es esa sede.
 * Administración e Inventarios tienen alcance sobre todas las sedes y no necesitan una.</p>
 */
public final class PoliticaSedes {
    /**
     * @param tipos         tipos de sede que puede tener el rol
     * @param obligatoria   si la cuenta debe tener una sede
     * @param alcanceGlobal si ve la información de todas las sedes (no se restringe por la suya)
     */
    public record Regla(Set<String> tipos, boolean obligatoria, boolean alcanceGlobal) {
        public boolean soloTiendas() { return tipos.equals(Set.of("TIENDA")); }
        public int minimo() { return obligatoria ? 1 : 0; }
        public int maximo() { return MAXIMO_SEDES; }
    }

    /** Cada trabajador trabaja en una sola sede. */
    public static final int MAXIMO_SEDES = 1;
    /** Orden en que se muestran los tipos de sede. */
    public static final List<String> TIPOS = List.of("ALMACEN", "TIENDA", "TALLER", "DESPACHO");
    private static final Set<String> TODAS = Set.copyOf(TIPOS);
    private static final Set<String> TIENDA = Set.of("TIENDA");
    private static final Map<String, Regla> REGLAS = Map.of(
        "VITRINA", new Regla(TIENDA, true, false),
        "COMERCIAL", new Regla(TIENDA, true, false),
        "FACTURACION", new Regla(TIENDA, true, false),
        "ALMACEN", new Regla(Set.of("ALMACEN", "DESPACHO"), true, false),
        "ENSAMBLAJE", new Regla(Set.of("TALLER", "ALMACEN", "TIENDA"), true, false),
        "INVENTARIOS", new Regla(TODAS, false, true),
        "ADMIN", new Regla(TODAS, false, true));
    /** Roles creados en Roles y permisos: una sede de cualquier tipo. */
    private static final Regla POR_DEFECTO = new Regla(TODAS, true, false);

    private PoliticaSedes() {}

    public static Regla regla(String rol) { return REGLAS.getOrDefault(rol, POR_DEFECTO); }

    public static boolean requiereTienda(String rol) { return regla(rol).soloTiendas(); }

    public static boolean alcanceGlobal(String rol) { return regla(rol).alcanceGlobal(); }

    /** Tipos de sede permitidos para el rol, en orden de presentación. */
    public static List<String> tipos(String rol) {
        var permitidos = regla(rol).tipos();
        return TIPOS.stream().filter(permitidos::contains).toList();
    }

    public static List<String> rolesConTienda() {
        return REGLAS.entrySet().stream().filter(e -> e.getValue().soloTiendas()).map(Map.Entry::getKey).sorted().toList();
    }

    /** Devuelve el motivo por el que las sedes no cumplen la regla del rol, o null si la cumplen. */
    public static String validar(String rol, Collection<String> tiposElegidos) {
        Regla r = regla(rol);
        int cantidad = tiposElegidos.size();
        if (cantidad < r.minimo())
            return r.soloTiendas() ? "Elige la tienda donde trabajará" : "Elige la sede donde trabaja";
        if (cantidad > MAXIMO_SEDES)
            return "Cada trabajador trabaja en una sola sede";
        if (!r.tipos().containsAll(tiposElegidos))
            return r.soloTiendas() ? "Este rol solo puede trabajar en una tienda"
                : "Este rol trabaja en: " + tipos(rol).stream().map(PoliticaSedes::nombreTipo)
                    .collect(Collectors.joining(", "));
        return null;
    }

    public static String nombreTipo(String tipo) {
        return switch (tipo) {
            case "ALMACEN" -> "almacén";
            case "TIENDA" -> "tienda";
            case "TALLER" -> "taller";
            case "DESPACHO" -> "despacho";
            default -> tipo.toLowerCase(java.util.Locale.ROOT);
        };
    }
}
