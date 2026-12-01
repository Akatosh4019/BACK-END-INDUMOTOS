package pe.indumotos.inventario.domain;

/**
 * Chasis oculto para listas y pantallas fuera de la ficha: solo los últimos cuatro caracteres
 * ("**** 1234").
 */
public final class ChasisVista {
    private ChasisVista() {}

    public static String de(String chasisCompleto) {
        if (chasisCompleto == null || chasisCompleto.length() <= 4) return "****";
        return "**** " + chasisCompleto.substring(chasisCompleto.length() - 4);
    }
}
