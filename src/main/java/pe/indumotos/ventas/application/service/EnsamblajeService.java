package pe.indumotos.ventas.application.service;

import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase;
import pe.indumotos.ventas.application.port.in.SolicitudesVentaUseCase;
import pe.indumotos.ventas.application.port.out.PedidoArmadoRepository;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.PreparacionPort;
import pe.indumotos.ventas.domain.FlujoPedidoArmado;

/**
 * Caso de uso de Pedidos de ensamblaje (documento de flujo: Cristian coordina, Moisés y los mecánicos arman).
 *
 * <p>Las reglas dependen de permisos, no de nombres de rol: coordina quien tiene VENTA_ATENDER y avanza quien tiene
 * PREPARACION_ACTUALIZAR y es el destinatario del pedido (Administración, que tiene ambos, puede corregir cualquiera).
 * Los estados están en {@link FlujoPedidoArmado}; cada cambio actualiza también la preparación de la moto.</p>
 */
@Service
public class EnsamblajeService implements EnsamblajeUseCase {
    private static final String COORDINAR = "VENTA_ATENDER";
    private static final String PREPARAR = "PREPARACION_ACTUALIZAR";
    private static final Set<String> REPOSICION_ABIERTA = Set.of("PENDIENTE", "EN_PREPARACION");

    private final PedidoArmadoRepository pedidos;
    private final PermisosPort permisos;
    private final PreparacionPort preparacion;
    private final SolicitudesVentaUseCase ventas;

    public EnsamblajeService(PedidoArmadoRepository pedidos, PermisosPort permisos, PreparacionPort preparacion,
                             SolicitudesVentaUseCase ventas) {
        this.pedidos = pedidos;
        this.permisos = permisos;
        this.preparacion = preparacion;
        this.ventas = ventas;
    }

    @Override
    public List<String> mecanicos(String actor) {
        exigirCoordinador(actor);
        return pedidos.mecanicos();
    }

    @Override
    public List<Pedido> listar(String actor) {
        exigirLector(actor);
        return pedidos.listar(coordina(actor), cuenta(actor));
    }

    @Override
    @Transactional
    public Pedido ver(long id, String actor) {
        long cuenta = exigirAcceso(id, actor, false);
        pedidos.marcarVisto(id, cuenta);
        return pedido(id);
    }

    @Override
    public List<Evento> historial(long id, String actor) {
        exigirAcceso(id, actor, false);
        return pedidos.historial(id);
    }

    @Override
    @Transactional
    public Pedido crear(Entrada e, String actor) {
        exigirCoordinador(actor);
        if (e == null) throw ReglaNegocioException.invalido("Completa el pedido.");
        if (!pedidos.bloquearMoto(e.motocicletaId())) throw ReglaNegocioException.noEncontrado("Moto no encontrada.");
        var moto = ventas.moto(e.motocicletaId(), actor);
        FlujoPedidoArmado.exigirPedible(moto.preparacion(), moto.disponibilidad(), moto.armadoPendiente());
        String mecanico = FlujoPedidoArmado.mecanico(e.mecanico());
        long destinatario = pedidos.cuentaMecanico(mecanico)
            .orElseThrow(() -> ReglaNegocioException.invalido("Selecciona un mecánico de la lista."));
        String nota = FlujoPedidoArmado.texto(e.observacion(), "La observación");
        if (e.reposicionId() != null) {
            if (!pedidos.reposicionPide(e.reposicionId(), moto.marca(), moto.modelo(), moto.color()))
                throw ReglaNegocioException.conflicto("La moto no corresponde a una reposición activa.");
            enviar(e.reposicionId(), actor);
        }
        long solicitante = cuenta(actor);
        long id = pedidos.crear(e.motocicletaId(), solicitante, mecanico, nota, e.reposicionId(), destinatario);
        pedidos.registrarEvento(id, FlujoPedidoArmado.PENDIENTE, "", solicitante);
        return pedido(id);
    }

    @Override
    @Transactional
    public void avanzar(long id, Cambio cambio, String actor) {
        if (!permisos.permitido(actor, PREPARAR))
            throw ReglaNegocioException.prohibido("Solo el mecánico asignado puede guardar el avance.");
        long cuenta = exigirAcceso(id, actor, true);
        if (cambio == null || cambio.actualizadoEn() == null || cambio.estadoEsperado() == null)
            throw ReglaNegocioException.invalido("Actualiza el pedido antes de guardar.");
        // Mismo orden de bloqueo que ventas y asignaciones: primero la moto, luego el pedido.
        long moto = pedidos.motoDelPedido(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Pedido no encontrado."));
        pedidos.bloquearMoto(moto);
        var actual = pedidos.bloquear(id);
        if (!actual.version().toInstant().equals(cambio.actualizadoEn().toInstant())
            || !actual.estado().equals(cambio.estadoEsperado()))
            throw ReglaNegocioException.conflicto("El pedido cambió. Revisa su estado actual antes de confirmar otra vez.");
        String motivo = FlujoPedidoArmado.texto(cambio.motivo(), "El motivo");
        if (!FlujoPedidoArmado.validarCambio(actual.estado(), cambio.estado(), motivo, cambio.confirmarTerminada())) return;
        if (FlujoPedidoArmado.TERMINADO.equals(actual.estado())) {
            if (pedidos.otroActivo(moto, id))
                throw ReglaNegocioException.conflicto("La moto ya tiene otro pedido activo. Solicita la revisión de Facturación.");
            if (pedidos.movidaDesde(moto, actual.version()))
                throw ReglaNegocioException.conflicto("La moto ya fue trasladada o está en tránsito. Coordina la corrección con Facturación.");
        }
        pedidos.cambiarEstado(id, cambio.estado());
        preparacion.registrar(moto, FlujoPedidoArmado.etapaPreparacion(cambio.estado()),
            "Pedido #" + id + ": " + (motivo.isBlank() ? cambio.estado() : motivo), cuenta);
        pedidos.registrarEvento(id, cambio.estado(), motivo, cuenta);
    }

    /** Facturación y Almacén ven todas las reposiciones; Comercial, las suyas; los mecánicos, ninguna. */
    @Override
    public List<Envio> envios(String actor) {
        boolean todas = coordina(actor) || permisos.permitido(actor, "SOLICITUDES_AVANZAR");
        if (!todas && !permisos.permitido(actor, "SOLICITUDES_CREAR"))
            throw ReglaNegocioException.prohibido("Los mecánicos consultan sus pedidos de ensamblaje, no las reposiciones.");
        return pedidos.envios(todas, cuenta(actor));
    }

    /** Facturación revisa la reposición y la envía a Almacén; recién entonces Almacén puede prepararla. */
    @Override
    @Transactional
    public void enviar(long id, String actor) {
        exigirCoordinador(actor);
        String estado = pedidos.bloquearReposicion(id)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Reposición no encontrada."));
        if (!REPOSICION_ABIERTA.contains(estado)) throw ReglaNegocioException.conflicto("Esta reposición ya no admite envío.");
        pedidos.enviarAlmacen(id, cuenta(actor));
    }

    // ------------------------------------------------------------------ Permisos y acceso

    private boolean coordina(String actor) { return permisos.permitido(actor, COORDINAR); }

    private boolean prepara(String actor) { return permisos.permitido(actor, PREPARAR); }

    private void exigirCoordinador(String actor) {
        if (!coordina(actor)) throw ReglaNegocioException.prohibido("Solo Facturación o Administración coordina estos pedidos.");
    }

    private void exigirLector(String actor) {
        if (!coordina(actor) && !prepara(actor)) throw ReglaNegocioException.prohibido("No tienes acceso a esta bandeja.");
    }

    /**
     * Consultar: quien coordina o el mecánico destinatario. Modificar: el destinatario, o quien coordina y además
     * prepara (Administración). Devuelve la cuenta del actor.
     */
    private long exigirAcceso(long id, String actor, boolean modificar) {
        exigirLector(actor);
        boolean todos = modificar ? coordina(actor) && prepara(actor) : coordina(actor);
        long cuenta = cuenta(actor);
        if (!pedidos.accesible(id, todos, cuenta)) throw ReglaNegocioException.prohibido("Este pedido pertenece a otro mecánico.");
        return cuenta;
    }

    private Pedido pedido(long id) {
        return pedidos.pedido(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Pedido no encontrado."));
    }

    private long cuenta(String actor) {
        return pedidos.cuenta(actor).orElseThrow(() -> ReglaNegocioException.prohibido("Cuenta no válida."));
    }
}
