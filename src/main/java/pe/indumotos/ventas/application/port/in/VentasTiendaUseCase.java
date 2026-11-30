package pe.indumotos.ventas.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import pe.indumotos.ventas.domain.MotoEnTienda;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.TiendaResumen;
import pe.indumotos.ventas.domain.VentaRegistrada;

/** Puerto de entrada: stock y ventas por tienda, y registro de una venta (pago y comprobante externos). */
public interface VentasTiendaUseCase {
    List<TiendaResumen> compania();
    /** Tienda en la que opera la cuenta: la suya, o la elegida si es Administración. */
    long tienda(String usuario, Long elegida);
    TiendaResumen detalle(String usuario, Long elegida);
    void asignar(long usuarioId, long tiendaId, String actor);
    Pagina<MotoEnTienda> stock(String usuario, Long elegida, int pagina);
    Pagina<VentaRegistrada> ventas(String usuario, Long elegida, int pagina);
    void registrar(String usuario, Long elegida, long motoId, String referenciaPago, String referencia, BigDecimal importe);
    /** Igual que registrar, y además cierra la solicitud de venta como VENDIDA y rechaza las demás de la moto. */
    void registrarDesdeSolicitud(String usuario, Long elegida, long motoId, String referenciaPago, String referencia,
        BigDecimal importe, long solicitudId);
}
