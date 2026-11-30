package pe.indumotos.ventas.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.FiltroMotos;
import pe.indumotos.ventas.domain.FotoMoto;
import pe.indumotos.ventas.domain.FlujoPedidoArmado;
import pe.indumotos.ventas.domain.FlujoSolicitudVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.SedeBusqueda;

/** Adaptador de salida: solicitudes de venta en PostgreSQL (V45–V47, V55). Todo el SQL de las solicitudes está aquí. */
@Repository
public class JdbcSolicitudVentaRepository implements SolicitudVentaRepository {
    /** "('CANCELACION_SOLICITADA','EN_ATENCION','PENDIENTE')", generado desde FlujoSolicitudVenta. */
    private static final String ACTIVOS = FlujoSolicitudVenta.ACTIVOS.stream().sorted()
        .map(e -> "'" + e + "'").collect(Collectors.joining(",", "(", ")"));
    private static final String FILTRO_MOTOS = " FROM motocicleta WHERE (?='' OR lower(marca)=lower(?)) "
        + "AND (?='' OR lower(modelo)=lower(?)) AND (?='' OR lower(color)=lower(?)) AND (?='' OR upper(chasis_completo)=upper(?) "
        + "OR (length(?)=4 AND right(upper(chasis_completo),4)=upper(?))) "
        + "AND (?::bigint IS NULL OR EXISTS(SELECT 1 FROM motocicleta_ubicacion_actual a "
        + "WHERE a.id_motocicleta=motocicleta.id_motocicleta AND a.id_ubicacion=?))";

    /** Estados de un pedido de ensamblaje sin terminar, desde FlujoPedidoArmado. */
    private static final String ARMADO_ACTIVO = FlujoPedidoArmado.ACTIVOS.stream().sorted()
        .map(e -> "'" + e + "'").collect(Collectors.joining(",", "(", ")"));

    private record Condicion(String sql, List<Object> parametros) {}

    private final JdbcTemplate jdbc;

    public JdbcSolicitudVentaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<CuentaVentas> cuenta(String usuario) {
        return Optional.ofNullable(jdbc.query("SELECT u.id_usuario, r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol "
            + "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            rs -> rs.next() ? new CuentaVentas(rs.getLong(1), rs.getString(2)) : null, usuario));
    }

    @Override
    public List<SedeBusqueda> ubicaciones() {
        return jdbc.query("SELECT DISTINCT u.id_ubicacion, u.nombre FROM ubicacion u "
            + "JOIN motocicleta_ubicacion_actual a ON a.id_ubicacion=u.id_ubicacion ORDER BY u.nombre",
            (rs, n) -> new SedeBusqueda(rs.getLong(1), rs.getString(2)));
    }

    /**
     * Foto de la galería del catálogo (V40, cargada por Administración o por V63): primero la del color exacto,
     * luego la general del modelo, luego la portada. Es la misma fuente que usa la Vitrina.
     */
    @Override
    public Optional<FotoMoto> foto(long motoId) {
        var fotos=jdbc.query("SELECT f.mime,f.contenido FROM motocicleta m JOIN catalogo_modelo c ON lower(btrim(c.marca))=lower(btrim(m.marca)) AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) " +
            "JOIN catalogo_modelo_foto f ON f.id_modelo=c.id_modelo WHERE m.id_motocicleta=? AND (f.color IS NULL OR lower(btrim(f.color))=lower(btrim(m.color))) " +
            "ORDER BY (f.color IS NOT NULL) DESC,f.orden,f.id_foto LIMIT 1",(rs,n)->new FotoMoto(rs.getString(1),rs.getBytes(2)),motoId);
        if(!fotos.isEmpty())return Optional.of(fotos.getFirst());
        var portada=jdbc.query("SELECT c.imagen_mime,c.imagen_contenido FROM motocicleta m JOIN catalogo_modelo c ON lower(btrim(c.marca))=lower(btrim(m.marca)) AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) " +
            "WHERE m.id_motocicleta=? AND c.imagen_contenido IS NOT NULL",(rs,n)->new FotoMoto(rs.getString(1),rs.getBytes(2)),motoId);
        return portada.stream().findFirst();
    }

    @Override
    public List<OpcionMoto> opciones() {
        return jdbc.query("SELECT DISTINCT marca, modelo, color FROM motocicleta ORDER BY marca, modelo, color",
            (rs, n) -> new OpcionMoto(rs.getString(1), rs.getString(2), rs.getString(3)));
    }

    private static Object[] filtros(FiltroMotos f) {
        return new Object[] {f.marca(), f.marca(), f.modelo(), f.modelo(), f.color(), f.color(),
            f.chasis(), f.chasis(), f.chasis(), f.chasis(), f.ubicacionId(), f.ubicacionId()};
    }

    @Override
    public long contarMotos(FiltroMotos filtro) {
        Long total = jdbc.queryForObject("SELECT count(*)" + FILTRO_MOTOS, Long.class, filtros(filtro));
        return total == null ? 0 : total;
    }

    @Override
    public List<Long> buscarMotos(FiltroMotos filtro, int limite, long desde) {
        var parametros = new ArrayList<Object>(java.util.Arrays.asList(filtros(filtro)));
        parametros.add(limite);
        parametros.add(desde);
        return jdbc.query("SELECT id_motocicleta" + FILTRO_MOTOS + " ORDER BY marca, modelo, chasis_completo LIMIT ? OFFSET ?",
            (rs, n) -> rs.getLong(1), parametros.toArray());
    }

    @Override
    public Map<Long, ExtraMoto> extras(List<Long> motoIds, long cuentaId) {
        Map<Long, ExtraMoto> extras = new HashMap<>();
        if (motoIds.isEmpty()) return extras;
        // Parámetros en el orden del SQL: primero la cuenta (EXISTS), luego los ids (IN).
        var parametros = new ArrayList<Object>();
        parametros.add(cuentaId);
        parametros.addAll(motoIds);
        jdbc.query("SELECT m.id_motocicleta, m.numero_motor, m.dua, m.item_dua, "
            + "(SELECT p.estado FROM preparacion_motocicleta_evento p WHERE p.id_motocicleta=m.id_motocicleta "
            + "ORDER BY p.id_evento DESC LIMIT 1), "
            + "(SELECT count(*) FROM solicitud_venta s WHERE s.id_motocicleta=m.id_motocicleta AND s.estado IN " + ACTIVOS + "), "
            + "EXISTS(SELECT 1 FROM solicitud_venta s WHERE s.id_motocicleta=m.id_motocicleta AND s.id_solicitante=? "
            + "AND s.estado IN " + ACTIVOS + "), "
            + "EXISTS(SELECT 1 FROM pedido_armado a WHERE a.id_motocicleta=m.id_motocicleta AND a.estado IN " + ARMADO_ACTIVO + ") "
            + "FROM motocicleta m WHERE m.id_motocicleta IN (" + marcadores(motoIds.size()) + ")",
            rs -> { extras.put(rs.getLong(1), new ExtraMoto(rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getInt(6), rs.getBoolean(7), rs.getBoolean(8))); },
            parametros.toArray());
        return extras;
    }

    @Override
    public boolean bloquearMoto(long motoId) {
        return !jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE",
            (rs, n) -> rs.getLong(1), motoId).isEmpty();
    }

    /** Toda mutación bloquea primero la moto (igual que la venta y la asignación) y luego la solicitud. */
    @Override
    public Optional<CabeceraSolicitud> bloquear(long id) {
        Long moto = jdbc.query("SELECT id_motocicleta FROM solicitud_venta WHERE id_solicitud=?",
            rs -> rs.next() ? rs.getLong(1) : null, id);
        if (moto == null || !bloquearMoto(moto)) return Optional.empty();
        return Optional.ofNullable(jdbc.query("SELECT id_solicitud, id_motocicleta, id_solicitante, estado FROM solicitud_venta "
            + "WHERE id_solicitud=? FOR UPDATE",
            rs -> rs.next() ? new CabeceraSolicitud(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4)) : null, id));
    }

    @Override
    public Optional<Long> solicitante(long id) {
        return Optional.ofNullable(jdbc.query("SELECT id_solicitante FROM solicitud_venta WHERE id_solicitud=?",
            rs -> rs.next() ? rs.getLong(1) : null, id));
    }

    @Override
    public Long tiendaDe(long usuarioId) {
        return jdbc.query("SELECT id_tienda FROM usuario_tienda WHERE id_usuario=?", rs -> rs.next() ? rs.getLong(1) : null, usuarioId);
    }

    @Override
    public long crear(long motoId, long solicitanteId, Long tiendaId, boolean requiereArmado, String observacion) {
        return jdbc.queryForObject("INSERT INTO solicitud_venta(id_motocicleta, id_solicitante, id_tienda, requiere_armado, "
            + "observacion) VALUES (?,?,?,?,?) RETURNING id_solicitud", Long.class,
            motoId, solicitanteId, tiendaId, requiereArmado, observacion);
    }

    @Override
    public void editar(long id, boolean requiereArmado, String observacion) {
        // clock_timestamp: la versión cambia aunque la edición ocurra en la misma transacción que la creación.
        jdbc.update("UPDATE solicitud_venta SET requiere_armado=?, observacion=?, actualizada_en=clock_timestamp() "
            + "WHERE id_solicitud=?", requiereArmado, observacion, id);
    }

    @Override
    public void cambiarEstado(long id, String estado) {
        jdbc.update("UPDATE solicitud_venta SET estado=?, actualizada_en=CURRENT_TIMESTAMP WHERE id_solicitud=?", estado, id);
    }

    @Override
    public void asignarResponsable(long id, long responsableId) {
        jdbc.update("UPDATE solicitud_venta SET id_responsable=? WHERE id_solicitud=?", responsableId, id);
    }

    @Override
    public void asignarResponsableSiFalta(long id, long responsableId) {
        jdbc.update("UPDATE solicitud_venta SET id_responsable=coalesce(id_responsable, ?) WHERE id_solicitud=?", responsableId, id);
    }

    @Override
    public boolean marcarVista(long id, long lectorId) {
        return jdbc.update("UPDATE solicitud_venta SET vista_por=?, vista_en=CURRENT_TIMESTAMP "
            + "WHERE id_solicitud=? AND vista_en IS NULL", lectorId, id) > 0;
    }

    @Override
    public void registrarEvento(long id, String estado, String motivo, long actorId) {
        jdbc.update("INSERT INTO solicitud_venta_evento(id_solicitud, estado, motivo, id_actor) VALUES (?,?,?,?)", id, estado, motivo, actorId);
    }

    /** Traduce el alcance del dominio a una condición SQL sobre solicitud_venta s. */
    private static Condicion condicion(Alcance a) {
        if (a.soloPropias()) return new Condicion("s.id_solicitante=?", List.of(a.cuentaId()));
        if (a.global()) return new Condicion("TRUE", List.of());
        var partes = new ArrayList<String>();
        var parametros = new ArrayList<Object>();
        if (a.atiende()) {
            // Las solicitudes sin tienda (anteriores a V47) solo las ven los roles con alcance global.
            partes.add("s.id_tienda IN (SELECT id_ubicacion FROM usuario_sede WHERE id_usuario=?)");
            parametros.add(a.cuentaId());
        }
        if (a.prepara()) {
            partes.add("EXISTS(SELECT 1 FROM motocicleta_ubicacion_actual u JOIN usuario_sede us ON us.id_ubicacion=u.id_ubicacion "
                + "WHERE u.id_motocicleta=s.id_motocicleta AND us.id_usuario=?)");
            parametros.add(a.cuentaId());
        }
        return new Condicion(partes.isEmpty() ? "FALSE" : "(" + String.join(" OR ", partes) + ")", parametros);
    }

    @Override
    public long contar(Alcance alcance, String estado) {
        var c = condicion(alcance);
        var parametros = new ArrayList<Object>(c.parametros());
        parametros.add(estado);
        parametros.add(estado);
        Long total = jdbc.queryForObject("SELECT count(*) FROM solicitud_venta s WHERE " + c.sql() + " AND (?='' OR s.estado=?)",
            Long.class, parametros.toArray());
        return total == null ? 0 : total;
    }

    @Override
    public List<Long> listar(Alcance alcance, String estado, int limite, long desde) {
        var c = condicion(alcance);
        var parametros = new ArrayList<Object>(c.parametros());
        parametros.add(estado);
        parametros.add(estado);
        parametros.add(limite);
        parametros.add(desde);
        return jdbc.query("SELECT s.id_solicitud FROM solicitud_venta s WHERE " + c.sql() + " AND (?='' OR s.estado=?) "
            + "ORDER BY s.creada_en DESC, s.id_solicitud DESC LIMIT ? OFFSET ?", (rs, n) -> rs.getLong(1), parametros.toArray());
    }

    @Override
    public boolean enAlcance(long id, Alcance alcance) {
        var c = condicion(alcance);
        var parametros = new ArrayList<Object>();
        parametros.add(id);
        parametros.addAll(c.parametros());
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_venta s WHERE s.id_solicitud=? AND "
            + c.sql() + ")", Boolean.class, parametros.toArray()));
    }

    @Override
    public Map<Long, Fila> filas(List<Long> ids) {
        Map<Long, Fila> filas = new HashMap<>();
        if (ids.isEmpty()) return filas;
        jdbc.query("SELECT s.id_solicitud, s.id_motocicleta, u.nombre_usuario, r.nombre_usuario, t.nombre, s.estado, "
            + "s.requiere_armado, s.observacion, s.creada_en, s.actualizada_en, l.nombre_usuario, s.vista_en "
            + "FROM solicitud_venta s "
            + "JOIN usuario u ON u.id_usuario=s.id_solicitante LEFT JOIN usuario r ON r.id_usuario=s.id_responsable "
            + "LEFT JOIN usuario l ON l.id_usuario=s.vista_por "
            + "LEFT JOIN ubicacion t ON t.id_ubicacion=s.id_tienda WHERE s.id_solicitud IN (" + marcadores(ids.size()) + ")",
            rs -> { filas.put(rs.getLong(1), new Fila(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getBoolean(7), rs.getString(8),
                rs.getObject(9, OffsetDateTime.class), rs.getObject(10, OffsetDateTime.class), rs.getString(11),
                rs.getObject(12, OffsetDateTime.class))); },
            ids.toArray());
        return filas;
    }

    @Override
    public List<EventoSolicitud> historial(long id) {
        return jdbc.query("SELECT e.estado, e.motivo, u.nombre_usuario, e.fecha FROM solicitud_venta_evento e "
            + "JOIN usuario u ON u.id_usuario=e.id_actor WHERE e.id_solicitud=? ORDER BY e.id_evento",
            (rs, n) -> new EventoSolicitud(rs.getString(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class)), id);
    }

    private static String marcadores(int cantidad) { return String.join(",", Collections.nCopies(cantidad, "?")); }
}
