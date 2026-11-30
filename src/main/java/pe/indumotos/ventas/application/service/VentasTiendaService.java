package pe.indumotos.ventas.application.service;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.ventas.application.port.in.VentasTiendaUseCase;
import pe.indumotos.ventas.application.port.out.VentaRepository;
import pe.indumotos.ventas.domain.MotoEnTienda;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.ReglasVenta;
import pe.indumotos.ventas.domain.TiendaResumen;
import pe.indumotos.ventas.domain.VentaRegistrada;

/**
 * Caso de uso de stock y ventas por tienda. La venta se registra cuando el pago y el comprobante ya se hicieron
 * fuera del sistema; desde ese momento la moto deja de ofrecerse. Solo usa puertos.
 */
@Service
public class VentasTiendaService implements VentasTiendaUseCase {
    private final VentaRepository ventas;

    public VentasTiendaService(VentaRepository ventas) { this.ventas = ventas; }

    @Override
    public List<TiendaResumen> compania() { return ventas.compania(); }

    @Override
    public long tienda(String usuario, Long elegida) {
        var cuenta = ventas.cuentaTienda(usuario).orElseThrow(() -> ReglaNegocioException.prohibido("Cuenta inactiva"));
        boolean admin = "ADMIN".equals(cuenta.rol());
        Long asignada = cuenta.tiendaAsignada();
        if (!admin && asignada == null) throw ReglaNegocioException.conflicto("Administración debe asignarte una tienda");
        if (admin && elegida == null) throw ReglaNegocioException.invalido("Elige una tienda");
        if (!admin && elegida != null && !elegida.equals(asignada) && !ventas.tieneSede(usuario, elegida))
            throw ReglaNegocioException.prohibido("No tienes acceso a esa tienda");
        long id = admin ? elegida : asignada;
        if (!ventas.tiendaActiva(id)) throw ReglaNegocioException.invalido("Tienda no válida");
        return id;
    }

    @Override
    public TiendaResumen detalle(String usuario, Long elegida) {
        long id = tienda(usuario, elegida);
        return compania().stream().filter(t -> t.id() == id).findFirst().orElseThrow();
    }

    /** Qué roles trabajan por tienda lo decide PoliticaSedes; la tienda nueva reemplaza a la sede anterior. */
    @Override
    @Transactional
    public void asignar(long usuarioId, long tiendaId, String actor) {
        if (!ventas.tiendaActiva(tiendaId)) throw ReglaNegocioException.invalido("Tienda no válida");
        String rol = ventas.rolBloqueado(usuarioId);
        if (rol == null || !PoliticaSedes.requiereTienda(rol))
            throw ReglaNegocioException.invalido("Elige una cuenta activa de Comercial, Facturación o Vitrina");
        if (!ventas.asignarTienda(usuarioId, tiendaId, actor)) throw ReglaNegocioException.invalido("No se pudo asignar la tienda");
    }

    @Override
    public Pagina<MotoEnTienda> stock(String usuario, Long elegida, int pagina) {
        long id = tienda(usuario, elegida);
        ReglasVenta.pagina(pagina);
        return new Pagina<>(ventas.stock(id, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO), pagina, ventas.contarStock(id));
    }

    @Override
    public Pagina<VentaRegistrada> ventas(String usuario, Long elegida, int pagina) {
        long id = tienda(usuario, elegida);
        ReglasVenta.pagina(pagina);
        return new Pagina<>(ventas.ventas(id, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO), pagina, ventas.contarVentas(id));
    }

    @Override
    @Transactional
    public void registrar(String usuario, Long elegida, long motoId, String referenciaPago, String referencia, BigDecimal importe) {
        registrarVenta(usuario, elegida, motoId, referenciaPago, referencia, importe, null);
    }

    @Override
    @Transactional
    public void registrarDesdeSolicitud(String usuario, Long elegida, long motoId, String referenciaPago, String referencia,
                                        BigDecimal importe, long solicitudId) {
        registrarVenta(usuario, elegida, motoId, referenciaPago, referencia, importe, solicitudId);
    }

    private void registrarVenta(String usuario, Long elegida, long motoId, String referenciaPago, String referencia,
                                BigDecimal importe, Long solicitudId) {
        long tienda = tienda(usuario, elegida);
        ReglasVenta.datosVenta(motoId, referenciaPago, referencia, importe);
        if (!ventas.bloquearMoto(motoId)) throw ReglaNegocioException.noEncontrado("Moto no encontrada");
        // HU-22: una moto con datos en revisión no se ofrece ni se vende hasta resolver la diferencia.
        if (ventas.diferenciaPendiente(motoId)) throw ReglaNegocioException.conflicto("La moto tiene una diferencia de datos en revisión");
        if (!ventas.disponibleEn(motoId, tienda)) throw ReglaNegocioException.conflicto("Moto vendida, en tránsito o fuera de esta tienda");
        ventas.insertarVenta(motoId, tienda, referenciaPago.trim(), referencia.trim(), importe, usuario);
        ventas.cerrarSolicitudes(motoId, solicitudId, usuario);
    }
}
