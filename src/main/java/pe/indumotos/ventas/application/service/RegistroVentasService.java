package pe.indumotos.ventas.application.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase;
import pe.indumotos.ventas.application.port.in.VentasTiendaUseCase;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.RegistroVentaRepository;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CuentaVentas;
import pe.indumotos.ventas.domain.FlujoSolicitudVenta;
import pe.indumotos.ventas.domain.ReglasRegistroVenta;

/**
 * Caso de uso del Registro de ventas (control de ventas de Facturación). Es la única forma de registrar una venta:
 * al finalizar el comprobante con el pago verificado se registra la venta de la moto y, si viene de una solicitud,
 * esta queda VENDIDA (las demás solicitudes de la moto se rechazan). Las reglas están en {@link ReglasRegistroVenta}.
 *
 * <p>Usan el registro Facturación y Administración (VENTAS_REGISTRAR y TIENDA_CONSULTAR). Cada quien ve sus
 * registros; Administración, todos.</p>
 */
@Service
public class RegistroVentasService implements RegistroVentasUseCase {
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int TAMANO = 10;

    private final RegistroVentaRepository registros;
    private final SolicitudVentaRepository solicitudes;
    private final VentasTiendaUseCase ventas;
    private final PermisosPort permisos;

    public RegistroVentasService(RegistroVentaRepository registros, SolicitudVentaRepository solicitudes,
                                 VentasTiendaUseCase ventas, PermisosPort permisos) {
        this.registros = registros;
        this.solicitudes = solicitudes;
        this.ventas = ventas;
        this.permisos = permisos;
    }

    @Override
    public Pagina listar(String buscar, String desde, String hasta, int pagina, String actor) {
        var cuenta = autorizar(actor);
        if (pagina < 0 || pagina > 100_000) throw ReglaNegocioException.invalido("Página no válida.");
        String texto = ReglasRegistroVenta.texto(buscar, 180, false, "búsqueda").toLowerCase(Locale.ROOT);
        LocalDate inicio = ReglasRegistroVenta.fechaOpcional(desde);
        LocalDate fin = ReglasRegistroVenta.fechaOpcional(hasta);
        if (inicio != null && fin != null && inicio.isAfter(fin))
            throw ReglaNegocioException.invalido("La fecha inicial debe ser anterior a la final.");
        var filtro = new RegistroVentaRepository.Filtro(texto, inicio, fin, admin(cuenta), cuenta.id());
        return new Pagina(registros.listar(filtro, TAMANO, (long) pagina * TAMANO), pagina, registros.contar(filtro));
    }

    @Override
    public Registro detalle(long id, String actor) {
        return leer(id, autorizar(actor));
    }

    @Override
    @Transactional
    public Registro guardar(Long id, Entrada e, String actor) {
        var cuenta = autorizar(actor);
        if (e == null || e.claveGuardado() == null || e.motocicletaId() <= 0 || e.datos() == null)
            throw ReglaNegocioException.invalido("Selecciona una moto y completa el registro.");
        var datos = ReglasRegistroVenta.validar(e.datos());
        var unidad = registros.bloquearMoto(e.motocicletaId())
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Moto no encontrada."));
        Registro anterior = null;
        if (id != null) {
            anterior = leer(id, cuenta);
            if (anterior.motocicletaId() != e.motocicletaId())
                throw ReglaNegocioException.conflicto("El registro pertenece a otra motocicleta.");
            registros.bloquearRegistro(id);
        } else {
            var repetido = registros.porClave(e.claveGuardado());
            if (repetido.isPresent()) {
                // Reintento del mismo envío: devuelve lo ya guardado en vez de duplicarlo.
                var guardado = leer(repetido.get(), cuenta);
                if (guardado.motocicletaId() == e.motocicletaId() && guardado.datos().equals(datos)) return guardado;
                throw ReglaNegocioException.conflicto("Este envío ya fue guardado. Actualiza la lista antes de continuar.");
            }
        }
        long tienda = anterior == null ? ventas.tienda(actor, e.tiendaId()) : registros.tiendaDe(id);
        Long solicitud = anterior == null ? e.solicitudId() : anterior.solicitudId();
        if (solicitud != null) exigirSolicitud(solicitud, e.motocicletaId(), cuenta, actor);

        Long venta = anterior == null ? null : anterior.ventaId();
        if (venta != null) {
            ReglasRegistroVenta.exigirVentaIntacta(anterior.datos(), datos);
        } else if (ReglasRegistroVenta.confirmaVenta(datos)) {
            ReglasRegistroVenta.exigirConfirmable(datos, e.pagoVerificado(), LocalDate.now(LIMA));
            venta = registrarVenta(actor, tienda, e.motocicletaId(), solicitud, datos);
        }
        ReglasRegistroVenta.exigirEntregaCoherente(datos, venta != null);
        if (venta == null && registros.ventaDeMoto(e.motocicletaId()).isPresent())
            throw ReglaNegocioException.conflicto("La motocicleta ya tiene una venta registrada.");

        if (id == null) {
            id = registros.crear(e.claveGuardado(), e.motocicletaId(), cuenta.id(), tienda, solicitud, venta, datos, unidad);
        } else {
            // Una vez vendida, la moto del registro queda como estaba al venderse.
            registros.actualizar(id, venta, datos, anterior.ventaId() == null ? unidad : anterior.moto());
        }
        registros.auditar(id, anterior == null, anterior == null ? null : anterior.datos(), datos, actor);
        return leer(id, cuenta);
    }

    /** La solicitud debe ser de esta moto, de la tienda de quien atiende y estar en atención. */
    private void exigirSolicitud(long solicitud, long motoId, CuentaVentas cuenta, String actor) {
        if (!registros.solicitudDeMoto(solicitud, motoId))
            throw ReglaNegocioException.invalido("La solicitud no corresponde a esta moto.");
        if (!permisos.permitido(actor, "VENTA_ATENDER")
            || !solicitudes.enAlcance(solicitud, Alcance.equipo(cuenta.id(), admin(cuenta), true, false)))
            throw ReglaNegocioException.prohibido("Esta solicitud es de otra tienda.");
    }

    private long registrarVenta(String actor, long tienda, long motoId, Long solicitud,
                                pe.indumotos.ventas.domain.DatosRegistroVenta datos) {
        String comprobante = ReglasRegistroVenta.comprobante(datos);
        String referencia = ReglasRegistroVenta.referenciaPago(actor, datos);
        if (solicitud != null) {
            if (!FlujoSolicitudVenta.EN_ATENCION.equals(registros.estadoSolicitud(solicitud)))
                throw ReglaNegocioException.conflicto("La solicitud debe estar abierta por Facturación y sin cancelación pendiente.");
            ventas.registrarDesdeSolicitud(actor, tienda, motoId, referencia, comprobante, datos.precio(), solicitud);
        } else {
            ventas.registrar(actor, tienda, motoId, referencia, comprobante, datos.precio());
        }
        return registros.ventaDeMoto(motoId).orElseThrow(() -> new IllegalStateException("La venta no quedó registrada"));
    }

    private Registro leer(long id, CuentaVentas cuenta) {
        return registros.leer(id, admin(cuenta), cuenta.id())
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Registro no encontrado o sin acceso."));
    }

    private CuentaVentas autorizar(String actor) {
        if (!permisos.permitido(actor, "VENTAS_REGISTRAR") || !permisos.permitido(actor, "TIENDA_CONSULTAR"))
            throw ReglaNegocioException.prohibido("Solo Facturación y Administración pueden consultar o registrar ventas.");
        return solicitudes.cuenta(actor).orElseThrow(() -> ReglaNegocioException.prohibido("Cuenta no válida."));
    }

    private static boolean admin(CuentaVentas cuenta) { return "ADMIN".equals(cuenta.rol()); }
}
