package pe.indumotos.ventas.domain;

import java.math.BigDecimal;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Validaciones de los datos que llegan a Ventas. Funciones puras: no tocan la base de datos. */
public final class ReglasVenta {
    /** Filas por página en Ventas. */
    public static final int TAMANO = 10;

    private ReglasVenta() {}

    /** Quita espacios y limita el largo de un filtro. */
    public static String filtro(String valor) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > 120) throw ReglaNegocioException.invalido("Filtro demasiado largo.");
        return v;
    }

    public static FiltroMotos filtroMotos(String marca, String modelo, String color, String chasis) {
        var f = new FiltroMotos(filtro(marca), filtro(modelo), filtro(color), filtro(chasis));
        if (f.marca().isEmpty() && f.modelo().isEmpty() && f.color().isEmpty() && f.chasis().isEmpty())
            throw ReglaNegocioException.invalido("Selecciona un filtro o escribe el chasis para buscar.");
        if (!f.chasis().isEmpty() && f.chasis().length() < 4)
            throw ReglaNegocioException.invalido("Escribe al menos cuatro caracteres del chasis.");
        return f;
    }

    public static void pagina(int pagina) {
        if (pagina < 0 || pagina > 100_000) throw ReglaNegocioException.invalido("Página no válida.");
    }

    /** Motivo u observación: hasta 1000 caracteres; obligatorio cuando el cambio lo exige. */
    public static String texto(String valor, boolean obligatorio) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > 1000 || (obligatorio && v.isEmpty()))
            throw ReglaNegocioException.invalido("Escribe un motivo de hasta 1000 caracteres.");
        return v.isEmpty() ? null : v;
    }

    /** Una venta necesita la moto, la referencia del pago, el comprobante y un importe válido (S/ con 2 decimales). */
    public static void datosVenta(long motoId, String referenciaPago, String comprobante, BigDecimal importe) {
        if (motoId <= 0 || vacioOLargo(referenciaPago) || vacioOLargo(comprobante)
            || importe == null || importe.signum() <= 0 || importe.scale() > 2 || importe.precision() > 12)
            throw ReglaNegocioException.invalido("Revisa la moto, confirmación de pago, comprobante e importe");
    }

    private static boolean vacioOLargo(String v) { return v == null || v.isBlank() || v.trim().length() > 100; }
}
