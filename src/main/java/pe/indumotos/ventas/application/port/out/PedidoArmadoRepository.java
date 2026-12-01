package pe.indumotos.ventas.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Envio;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Evento;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Pedido;

/** Puerto de salida: pedidos de ensamblaje y envío de reposiciones a Almacén. */
public interface PedidoArmadoRepository {
    /** Pedido bloqueado para cambiarlo: su moto, estado y versión (fecha de la última actualización). */
    record Bloqueado(long motoId, String estado, OffsetDateTime version) {}

    /** Id de la cuenta activa; vacío si no existe o está inactiva. */
    Optional<Long> cuenta(String usuario);

    /** Bloquea la moto (FOR UPDATE). Falso si no existe. */
    boolean bloquearMoto(long motoId);

    /** Nombres de los mecánicos con cuenta activa (vista mecanico_disponible). */
    List<String> mecanicos();

    /** Cuenta del mecánico con ese nombre exacto; vacío si no está en la lista. */
    Optional<Long> cuentaMecanico(String nombre);

    /** Últimos 100 pedidos: todos, o solo los dirigidos a la cuenta. */
    List<Pedido> listar(boolean todos, long cuentaId);

    Optional<Pedido> pedido(long id);

    /** El pedido existe y la cuenta puede verlo (todos, o es su destinatario). */
    boolean accesible(long id, boolean todos, long cuentaId);

    /** Marca la primera lectura solo si la cuenta es el mecánico destinatario. */
    void marcarVisto(long id, long cuentaId);

    List<Evento> historial(long id);

    Optional<Long> motoDelPedido(long id);

    /** Bloquea el pedido (después de bloquear su moto). */
    Bloqueado bloquear(long id);

    /** Algún otro pedido abierto para la misma moto. */
    boolean otroActivo(long motoId, long pedidoId);

    /** La moto se movió o está en tránsito desde esa fecha. */
    boolean movidaDesde(long motoId, OffsetDateTime desde);

    /** La reposición sigue abierta y pide esa marca, modelo y color. */
    boolean reposicionPide(long reposicionId, String marca, String modelo, String color);

    long crear(long motoId, long solicitanteId, String mecanico, String observacion, Long reposicionId, long destinatarioId);

    void cambiarEstado(long id, String estado);
    void editar(long id, long motoId, String mecanico, long destinatarioId, String observacion);
    void auditarEdicion(Pedido anterior, Pedido nuevo, String motivo, String actor);

    void registrarEvento(long id, String estado, String motivo, long actorId);

    /** Reposiciones de tienda con su envío a Almacén: todas, o solo las solicitadas por la cuenta. */
    List<Envio> envios(boolean todas, long cuentaId);

    /** Bloquea la reposición y devuelve su estado actual; vacío si no existe. */
    Optional<String> bloquearReposicion(long id);

    /** Registra el envío a Almacén (solo la primera vez). */
    void enviarAlmacen(long id, long coordinadorId);
}
