package pe.indumotos.ventas.domain;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Reglas del Registro de ventas. Funciones puras: no tocan la base de datos.
 * Una venta queda confirmada cuando el comprobante pasa a FINALIZADO con el pago verificado fuera del sistema.
 */
public final class ReglasRegistroVenta {
    public static final String FINALIZADO = "FINALIZADO";
    private static final Set<String> COMPROBANTE = Set.of("EN_PROCESO", FINALIZADO, "ANULADO", "ANULAR");
    private static final Set<String> ENTREGA = Set.of("ENTREGADO", "PENDIENTE_RECOJO", "ENVIADO", "AGENDADO");
    private static final Set<String> TRAMITE = Set.of("PENDIENTE", "EN_PROGRESO", FINALIZADO, "ELECTRICA");
    /** Estados de entrega que solo caben con una venta confirmada. */
    private static final Set<String> SALIDA = Set.of("ENTREGADO", "ENVIADO");

    private ReglasRegistroVenta() {}

    /** Valida y normaliza (recorta) los datos del registro. */
    public static DatosRegistroVenta validar(DatosRegistroVenta d) {
        if (d == null) throw ReglaNegocioException.invalido("Selecciona una moto y completa el registro.");
        String estado = texto(d.estadoComprobante(), 20, true, "estado del comprobante");
        if (!COMPROBANTE.contains(estado)) throw ReglaNegocioException.invalido("Elige un estado válido del comprobante.");
        String entrega = texto(d.estadoMoto(), 25, true, "estado de la moto");
        if (!ENTREGA.contains(entrega)) throw ReglaNegocioException.invalido("Elige el estado de entrega de la moto.");
        String tramite = texto(d.estadoTramite(), 20, true, "estado de trámite");
        if (!TRAMITE.contains(tramite)) throw ReglaNegocioException.invalido("Elige un estado de trámite de la lista.");
        var precio = d.precio();
        if (precio == null || precio.signum() <= 0 || precio.scale() > 2 || precio.precision() > 12)
            throw ReglaNegocioException.invalido("Ingresa un precio positivo con hasta dos decimales.");
        String telefono = texto(d.telefono(), 30, true, "teléfono");
        if (!telefono.matches("[+()0-9 -]{6,30}")) throw ReglaNegocioException.invalido("Revisa el teléfono del cliente.");
        LocalDate dia = fechaOpcional(d.fecha());
        if (dia == null) throw ReglaNegocioException.invalido("Ingresa la fecha de venta.");
        return new DatosRegistroVenta(texto(d.gar(), 100, true, "comprobante de origen / GAR"),
            texto(d.observacion(), 1000, false, "observación"), estado,
            texto(d.comprobanteActual(), 100, false, "comprobante actual"), dia.toString(),
            texto(d.cliente(), 180, true, "cliente"), precio, texto(d.formaPago(), 120, true, "forma de pago"),
            texto(d.detalle(), 1000, false, "detalle"), telefono, texto(d.vendedor(), 100, true, "vendedor"),
            entrega, texto(d.regalos(), 500, false, "regalos"), tramite);
    }

    public static boolean confirmaVenta(DatosRegistroVenta d) { return FINALIZADO.equals(d.estadoComprobante()); }

    /** Para confirmar la venta: pago verificado y fecha no futura. */
    public static void exigirConfirmable(DatosRegistroVenta d, boolean pagoVerificado, LocalDate hoy) {
        if (!pagoVerificado)
            throw ReglaNegocioException.invalido("Confirma que verificaste el pago y el comprobante fuera del sistema.");
        if (LocalDate.parse(d.fecha()).isAfter(hoy))
            throw ReglaNegocioException.invalido("Una venta realizada no puede tener fecha futura.");
    }

    /** Una venta confirmada conserva comprobante, fecha, precio y pago; solo cambian entrega, trámite y notas. */
    public static void exigirVentaIntacta(DatosRegistroVenta previo, DatosRegistroVenta nuevo) {
        if (!confirmaVenta(nuevo) || !nuevo.gar().equals(previo.gar())
            || !nuevo.comprobanteActual().equals(previo.comprobanteActual())
            || nuevo.precio().compareTo(previo.precio()) != 0 || !nuevo.formaPago().equals(previo.formaPago())
            || !nuevo.fecha().equals(previo.fecha()))
            throw ReglaNegocioException.conflicto("Una venta confirmada conserva comprobante, fecha, precio y pago. "
                + "Su anulación requiere un procedimiento aparte.");
    }

    /** Sin venta confirmada la moto no puede figurar como enviada o entregada. */
    public static void exigirEntregaCoherente(DatosRegistroVenta d, boolean hayVenta) {
        if (!hayVenta && SALIDA.contains(d.estadoMoto()))
            throw ReglaNegocioException.invalido("No marques una moto enviada o entregada sin una venta confirmada.");
    }

    /** Comprobante con el que se registra la venta: el actual o, si falta, el de origen (GAR). */
    public static String comprobante(DatosRegistroVenta d) {
        return d.comprobanteActual().isBlank() ? d.gar() : d.comprobanteActual();
    }

    /** Referencia del pago verificado (hasta 100 caracteres). */
    public static String referenciaPago(String actor, DatosRegistroVenta d) {
        String referencia = "Verificado por " + actor + ": " + d.formaPago();
        return referencia.length() > 100 ? referencia.substring(0, 100) : referencia;
    }

    public static LocalDate fechaOpcional(String valor) {
        if (valor == null || valor.isBlank()) return null;
        try {
            return LocalDate.parse(valor);
        } catch (DateTimeParseException e) {
            throw ReglaNegocioException.invalido("Fecha no válida.");
        }
    }

    public static String texto(String valor, int max, boolean requerido, String campo) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > max || (requerido && v.isBlank())) throw ReglaNegocioException.invalido("Revisa el campo " + campo + ".");
        return v;
    }
}
