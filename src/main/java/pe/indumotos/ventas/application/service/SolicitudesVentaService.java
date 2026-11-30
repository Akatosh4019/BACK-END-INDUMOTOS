package pe.indumotos.ventas.application.service;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.ventas.application.port.in.SolicitudesVentaUseCase;
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.FlujoSolicitudVenta;
import pe.indumotos.ventas.domain.FotoMoto;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.ReglasVenta;
import pe.indumotos.ventas.domain.SedeBusqueda;
import pe.indumotos.ventas.domain.SolicitudVenta;

/**
 * Caso de uso de Buscar motos y Solicitudes de venta: el vendedor pide una unidad concreta y Facturación la abre,
 * la atiende o la rechaza. La venta se confirma en el Registro de ventas y el armado con un pedido de ensamblaje.
 *
 * <p>Solo usa puertos: no conoce SQL ni HTTP. Las reglas de estados están en {@link FlujoSolicitudVenta}; el alcance
 * por sede, en {@link PoliticaSedes}. Una solicitud no reserva la moto.</p>
 *
 * <p>Qué ve cada uno: el vendedor, sus solicitudes; Facturación, las de la tienda de su sede; Administración, todas.
 * Las listas se arman con pocas consultas (sin una consulta por fila).</p>
 */
@Service
public class SolicitudesVentaService implements SolicitudesVentaUseCase {
    static final String ATENDER = "VENTA_ATENDER";

    private final SolicitudVentaRepository solicitudes;
    private final DisponibilidadMotosPort disponibilidad;
    private final PermisosPort permisos;

    public SolicitudesVentaService(SolicitudVentaRepository solicitudes, DisponibilidadMotosPort disponibilidad,
                                   PermisosPort permisos) {
        this.solicitudes = solicitudes;
        this.disponibilidad = disponibilidad;
        this.permisos = permisos;
    }

    // ------------------------------------------------------------------ Buscar motos

    @Override
    public List<OpcionMoto> opciones() { return solicitudes.opciones(); }

    @Override
    public List<SedeBusqueda> ubicaciones() { return solicitudes.ubicaciones(); }

    @Override
    public FotoMoto foto(long motoId) { return solicitudes.foto(motoId).orElse(null); }

    @Override
    public Pagina<MotoVenta> buscar(String marca, String modelo, String color, String chasis, Long ubicacionId,
                                    int pagina, String actor) {
        ReglasVenta.pagina(pagina);
        var filtro = ReglasVenta.filtroMotos(marca, modelo, color, chasis, ubicacionId);
        var cuenta = cuenta(actor);
        long total = solicitudes.contarMotos(filtro);
        var ids = solicitudes.buscarMotos(filtro, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO);
        return new Pagina<>(motos(ids, cuenta), pagina, total);
    }

    @Override
    public MotoVenta moto(long id, String actor) {
        var motos = motos(List.of(id), cuenta(actor));
        if (motos.isEmpty()) throw ReglaNegocioException.noEncontrado("Moto no encontrada");
        return motos.get(0);
    }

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
        return una(id, cuenta);
    }

    @Override
    public Pagina<SolicitudVenta> listar(String vista, String estado, int pagina, String actor) {
        ReglasVenta.pagina(pagina);
        var cuenta = cuenta(actor);
        Alcance alcance;
        if ("equipo".equals(vista)) {
            if (!permisos.permitido(actor, ATENDER)) throw ReglaNegocioException.prohibido("No tienes acceso a la bandeja del equipo.");
            alcance = equipo(cuenta);
        } else {
            alcance = Alcance.propias(cuenta.id());
        }
        String filtroEstado = ReglasVenta.filtro(estado);
        if (!filtroEstado.isEmpty() && !FlujoSolicitudVenta.ESTADOS.contains(filtroEstado))
            throw ReglaNegocioException.invalido("Estado no válido.");
        long total = solicitudes.contar(alcance, filtroEstado);
        var ids = solicitudes.listar(alcance, filtroEstado, ReglasVenta.TAMANO, (long) pagina * ReglasVenta.TAMANO);
        return new Pagina<>(completar(ids, cuenta), pagina, total);
    }

    @Override
    public SolicitudVenta detalle(long id, String actor) {
        var cuenta = cuenta(actor);
        verificarAcceso(id, cuenta, actor);
        return una(id, cuenta);
    }

    @Override
    public List<EventoSolicitud> historial(long id, String actor) {
        verificarAcceso(id, cuenta(actor), actor);
        return solicitudes.historial(id);
    }

    @Override
    @Transactional
    public SolicitudVenta marcarVista(long id, String actor) {
        if (!permisos.permitido(actor, ATENDER))
            throw ReglaNegocioException.prohibido("Solo el equipo de Facturación puede registrar la lectura.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, cuenta);
        if (solicitudes.marcarVista(id, cuenta.id())) {
            if (FlujoSolicitudVenta.PENDIENTE.equals(solicitud.estado())) {
                solicitudes.asignarResponsableSiFalta(id, cuenta.id());
                cambiar(solicitud, FlujoSolicitudVenta.EN_ATENCION,
                    "Solicitud abierta por Facturación; la lectura no confirma venta ni armado.", cuenta.id());
            } else {
                solicitudes.registrarEvento(id, FlujoSolicitudVenta.VISTA, "Solicitud abierta por Facturación.", cuenta.id());
            }
        }
        return una(id, cuenta);
    }

    /** El vendedor corrige el armado o la observación mientras la solicitud sigue pendiente. */
    @Override
    @Transactional
    public SolicitudVenta editar(long id, boolean requiereArmado, String observacion, String motivo,
                                 OffsetDateTime version, String actor) {
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        if (solicitud.solicitanteId() != cuenta.id()) throw ReglaNegocioException.prohibido("Solo puedes editar tus solicitudes.");
        FlujoSolicitudVenta.exigirEditable(solicitud.estado());
        var actual = solicitudes.filas(List.of(id)).get(id);
        if (version == null || actual == null || !version.isEqual(actual.actualizadaEn()))
            throw ReglaNegocioException.conflicto("La solicitud cambió. Ábrela nuevamente antes de editar.");
        String nota = ReglasVenta.texto(observacion, false);
        String razon = ReglasVenta.texto(motivo, true);
        solicitudes.editar(id, requiereArmado, nota);
        solicitudes.registrarEvento(id, FlujoSolicitudVenta.EDITADA, razon, cuenta.id());
        return una(id, cuenta);
    }

    /** El vendedor cancela su solicitud (o pide cancelarla si ya está en atención). */
    @Override
    @Transactional
    public SolicitudVenta cancelar(long id, String motivo, String actor) {
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        if (solicitud.solicitanteId() != cuenta.id()) throw ReglaNegocioException.prohibido("Solo puedes cancelar tus solicitudes.");
        String siguiente = FlujoSolicitudVenta.alCancelar(solicitud.estado());
        cambiar(solicitud, siguiente, ReglasVenta.texto(motivo, true), cuenta.id());
        return una(id, cuenta);
    }

    /** Facturación o Administración: atender, rechazar o resolver una cancelación pedida por el vendedor. */
    @Override
    @Transactional
    public SolicitudVenta atender(long id, String accion, String motivo, String actor) {
        if (!permisos.permitido(actor, ATENDER)) throw ReglaNegocioException.prohibido("No puedes atender solicitudes.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        String nota = ReglasVenta.texto(motivo, true);
        exigirAlcance(id, cuenta);
        String siguiente = FlujoSolicitudVenta.alAtender(accion, solicitud.estado());
        solicitudes.asignarResponsable(id, cuenta.id());
        cambiar(solicitud, siguiente, nota, cuenta.id());
        return una(id, cuenta);
    }

    // ------------------------------------------------------------------ Armado de respuestas

    /** Datos de varias motos con dos consultas en total; la disponibilidad sigue la regla de Inventario. */
    private List<MotoVenta> motos(List<Long> ids, CuentaVentas cuenta) {
        if (ids.isEmpty()) return List.of();
        var unidades = disponibilidad.consultarVarias(ids);
        var extras = solicitudes.extras(ids, cuenta.id());
        var sinDatos = new SolicitudVentaRepository.ExtraMoto(null, null, null, null, 0, false, false);
        return ids.stream().filter(unidades::containsKey).map(id -> {
            var unidad = unidades.get(id);
            var extra = extras.getOrDefault(id, sinDatos);
            return new MotoVenta(id, unidad.marca(), unidad.modelo(), unidad.color(), unidad.chasis(),
                extra.numeroMotor(), extra.dua(), extra.itemDua(), unidad.ubicacion(),
                extra.preparacion() == null ? "SIN_CONFIRMAR" : extra.preparacion(), unidad.estado(), unidad.motivo(),
                unidad.puedeOfrecerse(), extra.propia(), extra.armadoPendiente(), unidad.actualizadoEn());
        }).toList();
    }

    /** Solicitudes con su moto: tres consultas en total, sin importar cuántas filas. */
    private List<SolicitudVenta> completar(List<Long> ids, CuentaVentas cuenta) {
        if (ids.isEmpty()) return List.of();
        var filas = solicitudes.filas(ids);
        var motoIds = new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(filas::containsKey)
            .map(i -> filas.get(i).motoId()).toList()));
        Map<Long, MotoVenta> motos = new HashMap<>();
        motos(motoIds, cuenta).forEach(m -> motos.put(m.id(), m));
        return ids.stream().filter(filas::containsKey).map(filas::get).map(f -> new SolicitudVenta(f.id(), f.motoId(),
            f.solicitante(), f.responsable(), f.tienda(), f.estado(), f.requiereArmado(), f.observacion(), f.creadaEn(),
            f.actualizadaEn(), f.vistaPor(), f.vistaEn(), motos.get(f.motoId()))).toList();
    }

    private SolicitudVenta una(long id, CuentaVentas cuenta) {
        var lista = completar(List.of(id), cuenta);
        if (lista.isEmpty()) throw ReglaNegocioException.noEncontrado("Solicitud no encontrada.");
        return lista.get(0);
    }

    // ------------------------------------------------------------------ Alcance por sede

    private Alcance equipo(CuentaVentas cuenta) {
        return Alcance.equipo(cuenta.id(), PoliticaSedes.alcanceGlobal(cuenta.rol()), true, false);
    }

    private void exigirAlcance(long id, CuentaVentas cuenta) {
        if (!solicitudes.enAlcance(id, equipo(cuenta)))
            throw ReglaNegocioException.prohibido("Esta solicitud pertenece a otra cuenta o a otra tienda.");
    }

    /** Ve la solicitud quien la creó o Facturación de su tienda (Administración, todas). */
    private void verificarAcceso(long id, CuentaVentas cuenta, String actor) {
        long solicitante = solicitudes.solicitante(id)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Solicitud no encontrada."));
        if (solicitante == cuenta.id()) return;
        if (permisos.permitido(actor, ATENDER) && solicitudes.enAlcance(id, equipo(cuenta))) return;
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
