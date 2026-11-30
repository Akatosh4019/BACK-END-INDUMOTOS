package pe.indumotos.ventas.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Venta registrada (el pago y el comprobante se hicieron fuera del sistema). */
public record VentaRegistrada(long id, String chasis, String referenciaPago, String referencia, BigDecimal importe,
    String registrador, OffsetDateTime fecha) {}
