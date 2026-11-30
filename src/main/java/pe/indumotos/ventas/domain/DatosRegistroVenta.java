package pe.indumotos.ventas.domain;

import java.math.BigDecimal;

/**
 * Campos del control de ventas de la empresa (capturas del registro de Facturación). {@code gar} conserva el
 * identificador usado por la empresa (no es la DUA). Las fechas van como texto ISO (yyyy-MM-dd).
 */
public record DatosRegistroVenta(String gar, String observacion, String estadoComprobante, String comprobanteActual,
    String fecha, String cliente, BigDecimal precio, String formaPago, String detalle, String telefono,
    String vendedor, String estadoMoto, String regalos, String estadoTramite) {}
