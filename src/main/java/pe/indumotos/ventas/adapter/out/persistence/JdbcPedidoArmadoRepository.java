package pe.indumotos.ventas.adapter.out.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Envio;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Evento;
import pe.indumotos.ventas.application.port.in.EnsamblajeUseCase.Pedido;
import pe.indumotos.ventas.application.port.out.PedidoArmadoRepository;
import pe.indumotos.ventas.domain.FlujoPedidoArmado;

/** Adaptador de salida: pedidos de ensamblaje (V56, V58, V59, V62) y envío de reposiciones a Almacén. */
@Repository
public class JdbcPedidoArmadoRepository implements PedidoArmadoRepository {
    private static final String ACTIVOS = FlujoPedidoArmado.ACTIVOS.stream().sorted()
        .map(e -> "'" + e + "'").collect(Collectors.joining(",", "(", ")"));
    private static final String PEDIDOS = "SELECT p.id_pedido, p.id_motocicleta, m.marca, m.modelo, m.color, m.chasis_completo, "
        + "p.mecanico_nombre, p.estado, p.observacion, u.nombre_usuario, p.creada_en, p.id_reposicion, p.actualizado_en, "
        + "v.nombre_usuario AS lector, p.visto_en FROM pedido_armado p "
        + "JOIN motocicleta m ON m.id_motocicleta=p.id_motocicleta JOIN usuario u ON u.id_usuario=p.id_solicitante "
        + "LEFT JOIN usuario v ON v.id_usuario=p.visto_por ";

    private final JdbcTemplate jdbc;

    public JdbcPedidoArmadoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<Long> cuenta(String usuario) {
        return jdbc.query("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
            (rs, n) -> rs.getLong(1), usuario).stream().findFirst();
    }

    @Override
    public boolean bloquearMoto(long motoId) {
        return !jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
            (rs, n) -> rs.getLong(1), motoId).isEmpty();
    }

    @Override
    public List<String> mecanicos() {
        return jdbc.query("SELECT nombre FROM mecanico_disponible ORDER BY nombre", (rs, n) -> rs.getString(1));
    }

    @Override
    public Optional<Long> cuentaMecanico(String nombre) {
        return jdbc.query("SELECT id_usuario FROM mecanico_disponible WHERE nombre=?", (rs, n) -> rs.getLong(1), nombre)
            .stream().findFirst();
    }

    @Override
    public List<Pedido> listar(boolean todos, long cuentaId) {
        return jdbc.query(PEDIDOS + "WHERE (? OR p.id_destinatario=?) ORDER BY p.id_pedido DESC LIMIT 100",
            (rs, n) -> pedido(rs), todos, cuentaId);
    }

    @Override
    public Optional<Pedido> pedido(long id) {
        return jdbc.query(PEDIDOS + "WHERE p.id_pedido=?", (rs, n) -> pedido(rs), id).stream().findFirst();
    }

    @Override
    public boolean accesible(long id, boolean todos, long cuentaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado "
            + "WHERE id_pedido=? AND (? OR id_destinatario=?))", Boolean.class, id, todos, cuentaId));
    }

    @Override
    public void marcarVisto(long id, long cuentaId) {
        jdbc.update("UPDATE pedido_armado SET visto_por=?, visto_en=CURRENT_TIMESTAMP "
            + "WHERE id_pedido=? AND id_destinatario=? AND visto_en IS NULL", cuentaId, id, cuentaId);
    }

    @Override
    public List<Evento> historial(long id) {
        return jdbc.query("SELECT e.estado, u.nombre_usuario, e.motivo, e.fecha FROM pedido_armado_evento e "
            + "JOIN usuario u ON u.id_usuario=e.id_actor WHERE e.id_pedido=? ORDER BY e.id_evento",
            (rs, n) -> new Evento(rs.getString(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class)), id);
    }

    @Override
    public Optional<Long> motoDelPedido(long id) {
        return jdbc.query("SELECT id_motocicleta FROM pedido_armado WHERE id_pedido=?", (rs, n) -> rs.getLong(1), id)
            .stream().findFirst();
    }

    @Override
    public Bloqueado bloquear(long id) {
        return jdbc.queryForObject("SELECT id_motocicleta, estado, actualizado_en FROM pedido_armado WHERE id_pedido=? FOR UPDATE",
            (rs, n) -> new Bloqueado(rs.getLong(1), rs.getString(2), rs.getObject(3, OffsetDateTime.class)), id);
    }

    @Override
    public boolean otroActivo(long motoId, long pedidoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM pedido_armado "
            + "WHERE id_motocicleta=? AND id_pedido<>? AND estado IN " + ACTIVOS + ")", Boolean.class, motoId, pedidoId));
    }

    @Override
    public boolean movidaDesde(long motoId, OffsetDateTime desde) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM movimiento_motocicleta "
            + "WHERE id_motocicleta=? AND registrado_en>?) OR EXISTS(SELECT 1 FROM envio_solicitud_motocicleta "
            + "WHERE id_motocicleta=? AND recibido_en IS NULL)", Boolean.class, motoId, desde, motoId));
    }

    @Override
    public boolean reposicionPide(long reposicionId, String marca, String modelo, String color) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_ensamblaje s "
            + "JOIN solicitud_ensamblaje_estado_actual a ON a.id_solicitud=s.id_solicitud "
            + "JOIN solicitud_ensamblaje_detalle d ON d.id_solicitud=s.id_solicitud "
            + "WHERE s.id_solicitud=? AND a.estado IN ('PENDIENTE','EN_PREPARACION') "
            + "AND lower(d.marca)=lower(?) AND lower(d.modelo)=lower(?) AND lower(d.color)=lower(?))",
            Boolean.class, reposicionId, marca, modelo, color));
    }

    @Override
    public long crear(long motoId, long solicitanteId, String mecanico, String observacion, Long reposicionId,
                      long destinatarioId) {
        return jdbc.queryForObject("INSERT INTO pedido_armado(id_motocicleta, id_solicitante, mecanico_nombre, observacion, "
            + "id_reposicion, id_destinatario) VALUES (?,?,?,?,?,?) RETURNING id_pedido", Long.class,
            motoId, solicitanteId, mecanico, observacion, reposicionId, destinatarioId);
    }

    @Override
    public void cambiarEstado(long id, String estado) {
        // clock_timestamp: cada guardado cambia la versión aunque ocurra en la misma transacción.
        jdbc.update("UPDATE pedido_armado SET estado=?, actualizado_en=clock_timestamp() WHERE id_pedido=?", estado, id);
    }

    @Override
    public void editar(long id, long motoId, String mecanico, long destinatarioId, String observacion) {
        jdbc.update("UPDATE pedido_armado SET mecanico_nombre=?, id_mecanico=NULL, observacion=?, "
            + "visto_por=CASE WHEN id_destinatario IS DISTINCT FROM ? OR id_motocicleta<>? THEN NULL ELSE visto_por END, "
            + "visto_en=CASE WHEN id_destinatario IS DISTINCT FROM ? OR id_motocicleta<>? THEN NULL ELSE visto_en END, "
            + "id_destinatario=?, id_motocicleta=?, actualizado_en=clock_timestamp() WHERE id_pedido=?",
            mecanico,observacion,destinatarioId,motoId,destinatarioId,motoId,destinatarioId,motoId,id);
    }

    @Override
    public void auditarEdicion(Pedido anterior,Pedido nuevo,String motivo,String actor){
        jdbc.update("INSERT INTO bitacora_cambio(entidad,entidad_id,accion,datos_antes,datos_despues,actor) "
            + "VALUES('pedido_armado',?,'UPDATE',jsonb_build_object('motoId',?::bigint,'chasis',?::text,'mecanico',?::text,'indicaciones',?::text),"
            + "jsonb_build_object('motoId',?::bigint,'chasis',?::text,'mecanico',?::text,'indicaciones',?::text,'motivo',?::text),?)",
            anterior.id(),anterior.motocicletaId(),anterior.chasis(),anterior.mecanico(),anterior.observacion(),
            nuevo.motocicletaId(),nuevo.chasis(),nuevo.mecanico(),nuevo.observacion(),motivo,actor);
    }

    @Override
    public void registrarEvento(long id, String estado, String motivo, long actorId) {
        jdbc.update("INSERT INTO pedido_armado_evento(id_pedido, estado, id_actor, motivo) VALUES (?,?,?,?)",
            id, estado, actorId, motivo == null ? "" : motivo);
    }

    @Override
    public List<Envio> envios(boolean todas, long cuentaId) {
        return jdbc.query("SELECT s.id_solicitud, s.enviada_almacen_en, u.nombre_usuario FROM solicitud_ensamblaje s "
            + "LEFT JOIN usuario u ON u.id_usuario=s.id_coordinador WHERE (? OR s.id_solicitante=?) ORDER BY s.id_solicitud DESC",
            (rs, n) -> new Envio(rs.getLong(1), rs.getObject(2, OffsetDateTime.class), rs.getString(3)), todas, cuentaId);
    }

    @Override
    public Optional<String> bloquearReposicion(long id) {
        return jdbc.query("SELECT e.estado FROM solicitud_ensamblaje s JOIN solicitud_ensamblaje_estado_actual e "
            + "ON e.id_solicitud=s.id_solicitud WHERE s.id_solicitud=? FOR UPDATE OF s", (rs, n) -> rs.getString(1), id)
            .stream().findFirst();
    }

    @Override
    public void enviarAlmacen(long id, long coordinadorId) {
        jdbc.update("UPDATE solicitud_ensamblaje SET enviada_almacen_en=CURRENT_TIMESTAMP, id_coordinador=? "
            + "WHERE id_solicitud=? AND enviada_almacen_en IS NULL", coordinadorId, id);
    }

    private static Pedido pedido(ResultSet rs) throws SQLException {
        return new Pedido(rs.getLong("id_pedido"), rs.getLong("id_motocicleta"), rs.getString("marca"), rs.getString("modelo"),
            rs.getString("color"), rs.getString("chasis_completo"), rs.getString("mecanico_nombre"), rs.getString("estado"),
            rs.getString("observacion"), rs.getString("nombre_usuario"), rs.getObject("creada_en", OffsetDateTime.class),
            rs.getObject("id_reposicion", Long.class), rs.getObject("actualizado_en", OffsetDateTime.class),
            rs.getString("lector"), rs.getObject("visto_en", OffsetDateTime.class));
    }
}
