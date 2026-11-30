package pe.indumotos.ventas.application.port.in;

import java.util.List;
import java.util.UUID;
import pe.indumotos.ventas.domain.DatosRegistroVenta;
import pe.indumotos.ventas.domain.UnidadRegistrada;

/**
 * Puerto de entrada: Registro de ventas (control de ventas de Facturación). Al finalizar el comprobante con el pago
 * verificado se registra la venta de la moto; si viene de una solicitud, esta queda VENDIDA.
 */
public interface RegistroVentasUseCase {
    /** {@code claveGuardado}: identifica el envío para que un reintento no duplique el registro. */
    record Entrada(UUID claveGuardado, long motocicletaId, Long solicitudId, Long tiendaId, DatosRegistroVenta datos,
        boolean pagoVerificado) {}

    record Registro(long id, long motocicletaId, Long solicitudId, Long ventaId, String registrador, String tienda,
        DatosRegistroVenta datos, UnidadRegistrada moto, String creadoEn, String actualizadoEn) {}

    record Pagina(List<Registro> items, int pagina, long totalElementos) {}

    Pagina listar(String buscar, String desde, String hasta, int pagina, String actor);

    Registro guardar(Long id, Entrada e, String actor);

    Registro detalle(long id, String actor);
}
