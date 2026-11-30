package pe.indumotos.ventas.application.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.domain.ChasisVista;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.ventas.application.port.in.SolicitudesVentaUseCase;
import pe.indumotos.ventas.application.port.in.VentasTiendaUseCase;
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.PreparacionPort;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.FlujoSolicitudVenta;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.ReglasVenta;
import pe.indumotos.ventas.domain.SolicitudVenta;

/**
 * Caso de uso de Solicitudes de venta: el vendedor pide una unidad concreta, Facturación la atiende y la vende,
 * y Almacén, Ensamblaje o Inventarios registran su preparación.
 *
 * <p>Solo usa puertos: no conoce SQL ni HTTP. Las reglas de estados están en {@link FlujoSolicitudVenta}; el alcance
 * por sede, en {@link PoliticaSedes}. Una solicitud no reserva la moto.</p>
 *
 * <p>Qué ve cada uno: el vendedor, sus solicitudes; quien atiende, las de la tienda de su sede; quien prepara, las de
 * motos ubicadas en su sede; Administración e Inventarios, todas.</p>
 */
@Service
public class SolicitudesVentaService implements SolicitudesVentaUseCase {
    private final SolicitudVentaRepository solicitudes;
    private final DisponibilidadMotosPort disponibilidad;
    private final PermisosPort permisos;
    private final PreparacionPort preparacion;
    private final VentasTiendaUseCase ventas;

    public SolicitudesVentaService(SolicitudVentaRepository solicitudes, DisponibilidadMotosPort disponibilidad,
                                   PermisosPort permisos, PreparacionPort preparacion, VentasTiendaUseCase ventas) {
        this.solicitudes = solicitudes;
        this.disponibilidad = disponibilidad;
        this.permisos = permisos;
        this.preparacion = preparacion;
        this.ventas = ventas;
    }

    // ------------------------------------------------------------------ Buscar motos

    @Override
    public List<OpcionMoto> opciones() { return solicitudes.opciones(); }

    @Override
    public Pagina<MotoVenta> buscar(String marca, String modelo, String color, String chasis, int pagina, String actor) {
        ReglasVenta.pagina(pagina);
        var filtro = ReglasVenta.filtroMotos(marca, modelo, color, chasis);
        long total = solicitudes.contarMotos(filtro);
        var ids = solicitudes.buscarMotos(filtro, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO);
        return new Pagina<>(motos(ids, cuenta(actor)), pagina, total);
    }

    @Override
    public MotoVenta moto(long id, String actor) { return motos(List.of(id), cuenta(actor)).get(0); }

    // ------------------------------------------------------------------ Solicitudes

    @Override
    @Transactional
    public SolicitudVenta crear(long motoId, boolean requiereArmado, String observacion, String actor) {
        if (!solicitudes.bloquearMoto(motoId)) throw ReglaNegocioException.noEncontrado("Moto no encontrada.");
        var cuenta = cuenta(actor);
        var moto = motos(List.of(motoId), cuenta).get(0);
        if (!moto.puedeSolicitar()) throw ReglaNegocioException.conflicto("La moto ya no está disponible. Actualiza la búsqueda.");
        if (moto.solicitudPropiaActiva())
            throw ReglaNegocioException.conflicto("Ya tienes una solicitud activa para esta moto. Revisa Mis solicitudes.");
        long id = solicitudes.crear(motoId, cuenta.id(), solicitudes.tiendaDe(cuenta.id()), requiereArmado,
            ReglasVenta.texto(observacion, false));
        solicitudes.registrarEvento(id, FlujoSolicitudVenta.PENDIENTE,
            "Solicitud enviada a Facturación; no modifica la disponibilidad de la moto.", cuenta.id());
        return detalle(id, actor);
    }

    @Override
    public Pagina<SolicitudVenta> listar(String vista, String estado, int pagina, String actor) {
        ReglasVenta.pagina(pagina);
        var cuenta = cuenta(actor);
        String filtroEstado = ReglasVenta.filtro(estado);
        if (!filtroEstado.isEmpty() && !FlujoSolicitudVenta.ESTADOS.contains(filtroEstado))
            throw ReglaNegocioException.invalido("Estado no válido.");
        Alcance alcance;
        if ("equipo".equals(vista)) {
            boolean atiende = permisos.permitido(actor, "VENTA_ATENDER");
            boolean prepara = permisos.permitido(actor, "PREPARACION_ACTUALIZAR");
            if (!atiende && !prepara) throw ReglaNegocioException.prohibido("No tienes acceso a la bandeja del equipo.");
            alcance = equipo(cuenta, atiende, prepara);
        } else {
            alcance = Alcance.propias(cuenta.id());
        }
        long total = solicitudes.contar(alcance, filtroEstado);
        var ids = solicitudes.listar(alcance, filtroEstado, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO);
        return new Pagina<>(completar(ids, cuenta), pagina, total);
    }

    @Override
    public SolicitudVenta detalle(long id, String actor) {
        var cuenta = cuenta(actor);
        verificarAcceso(id, cuenta, actor);
        return completar(List.of(id), cuenta).get(0);
    }

    @Override
    public List<EventoSolicitud> historial(long id, String actor) {
        verificarAcceso(id, cuenta(actor), actor);
        return solicitudes.historial(id);
    }

    /** El vendedor cancela su solicitud (o pide cancelarla si ya está en atención). */
    @Override
    @Transactional
    public SolicitudVenta cancelar(long id, String motivo, String actor) {
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        if (solicitud.solicitanteId() != cuenta.id()) throw ReglaNegocioException.prohibido("Solo puedes cancelar tus solicitudes.");
        cambiar(solicitud, FlujoSolicitudVenta.alCancelar(solicitud.estado()), ReglasVenta.texto(motivo, true), cuenta.id());
        return detalle(id, actor);
    }

    /** Facturación o Administración: atender, rechazar o resolver una cancelación pedida por el vendedor. */
    @Override
    @Transactional
    public SolicitudVenta atender(long id, String accion, String motivo, String actor) {
        if (!permisos.permitido(actor, "VENTA_ATENDER")) throw ReglaNegocioException.prohibido("No puedes atender solicitudes.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, equipo(cuenta, true, false));
        String siguiente = FlujoSolicitudVenta.alAtender(accion, solicitud.estado());
        String nota = ReglasVenta.texto(motivo, true);
        solicitudes.asignarResponsable(id, cuenta.id());
        cambiar(solicitud, siguiente, nota, cuenta.id());
        return detalle(id, actor);
    }

    /** Almacén, Ensamblaje o Inventarios registran la etapa de preparación de la unidad. */
    @Override
    @Transactional
    public SolicitudVenta preparar(long id, String etapa, String motivo, String actor) {
        if (!permisos.permitido(actor, "PREPARACION_ACTUALIZAR")) throw ReglaNegocioException.prohibido("No puedes registrar preparación.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, equipo(cuenta, false, true));
        FlujoSolicitudVenta.exigirEnAtencion(solicitud.estado());
        FlujoSolicitudVenta.validarPreparacion(etapa);
        String nota = ReglasVenta.texto(motivo, true);
        preparacion.registrar(solicitud.motoId(), etapa, nota, cuenta.id());
        solicitudes.registrarEvento(id, etapa, nota, cuenta.id());
        solicitudes.marcarActualizada(id);
        return detalle(id, actor);
    }

    /** Registra la venta (pago y comprobante externos). Las demás solicitudes activas de la moto se rechazan. */
    @Override
    @Transactional
    public SolicitudVenta vender(long id, Long tiendaId, String referenciaPago, String comprobante, BigDecimal importe, String actor) {
        if (!permisos.permitido(actor, "VENTAS_REGISTRAR")) throw ReglaNegocioException.prohibido("No puedes registrar ventas.");
        var solicitud = bloquear(id);
        exigirAlcance(id, equipo(cuenta(actor), true, false));
        FlujoSolicitudVenta.exigirEnAtencion(solicitud.estado());
        ventas.registrarDesdeSolicitud(actor, tiendaId, solicitud.motoId(), referenciaPago, comprobante, importe, id);
        return detalle(id, actor);
    }

    // ------------------------------------------------------------------ Armado de respuestas

    /** Datos de varias motos con pocas consultas; la disponibilidad sigue la regla de Inventario. */
    private List<MotoVenta> motos(List<Long> ids, CuentaVentas cuenta) {
        if (ids.isEmpty()) return List.of();
        var extras = solicitudes.extras(ids, cuenta.id());
        return ids.stream().map(id -> {
            var unidad = disponibilidad.consultar(id);
            var extra = extras.getOrDefault(id, new SolicitudVentaRepository.ExtraMoto(null, 0, false));
            return new MotoVenta(id, unidad.marca(), unidad.modelo(), unidad.color(), ChasisVista.de(unidad.chasis()),
                unidad.ubicacion(), extra.preparacion() == null ? "SIN_CONFIRMAR" : extra.preparacion(), unidad.estado(),
                unidad.motivo(), unidad.puedeOfrecerse(), extra.propia(), extra.activas(), unidad.actualizadoEn());
        }).toList();
    }

    private List<SolicitudVenta> completar(List<Long> ids, CuentaVentas cuenta) {
        if (ids.isEmpty()) return List.of();
        var filas = solicitudes.filas(ids);
        var motoIds = new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(filas::containsKey).map(i -> filas.get(i).motoId()).toList()));
        Map<Long, MotoVenta> motos = new HashMap<>();
        motos(motoIds, cuenta).forEach(m -> motos.put(m.id(), m));
        return ids.stream().filter(filas::containsKey).map(filas::get).map(f -> new SolicitudVenta(f.id(), f.motoId(),
            f.solicitante(), f.responsable(), f.tienda(), f.estado(), f.requiereArmado(), f.observacion(), f.creadaEn(),
            f.actualizadaEn(), motos.get(f.motoId()))).toList();
    }

    // ------------------------------------------------------------------ Alcance por sede

    private Alcance equipo(CuentaVentas cuenta, boolean atiende, boolean prepara) {
        return Alcance.equipo(cuenta.id(), PoliticaSedes.alcanceGlobal(cuenta.rol()), atiende, prepara);
    }

    private void exigirAlcance(long id, Alcance alcance) {
        if (!solicitudes.enAlcance(id, alcance)) throw ReglaNegocioException.prohibido("Esta solicitud es de otra tienda.");
    }

    /** Ve la solicitud quien la creó o el equipo de su tienda o de la sede donde está la moto. */
    private void verificarAcceso(long id, CuentaVentas cuenta, String actor) {
        long solicitante = solicitudes.solicitante(id)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Solicitud no encontrada."));
        if (solicitante == cuenta.id()) return;
        boolean atiende = permisos.permitido(actor, "VENTA_ATENDER");
        boolean prepara = permisos.permitido(actor, "PREPARACION_ACTUALIZAR");
        if ((atiende || prepara) && solicitudes.enAlcance(id, equipo(cuenta, atiende, prepara))) return;
        throw ReglaNegocioException.prohibido("Esta solicitud pertenece a otra cuenta o a otra tienda.");
    }

    // ------------------------------------------------------------------ Apoyo

    private void cambiar(CabeceraSolicitud solicitud, String estado, String motivo, long actor) {
        solicitudes.cambiarEstado(solicitud.id(), estado);
        solicitudes.registrarEvento(solicitud.id(), estado, motivo, actor);
    }

    private CabeceraSolicitud bloquear(long id) {
        return solicitudes.bloquear(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Solicitud no encontrada."));
    }

    private CuentaVentas cuenta(String actor) {
        return solicitudes.cuenta(actor).orElseThrow(() -> ReglaNegocioException.prohibido("Cuenta no válida."));
    }
}
