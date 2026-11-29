package pe.indumotos.application.ventas.solicitudes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.inventario.ChasisVista;
import pe.indumotos.application.inventario.DisponibilidadService;
import pe.indumotos.application.inventario.PreparacionMotos;
import pe.indumotos.application.seguridad.PermisoService;
import pe.indumotos.application.trabajadores.PoliticaSedes;
import pe.indumotos.application.ventas.VentasService;

/**
 * Solicitudes de venta: el vendedor pide una unidad concreta, Facturación la atiende y la vende, y
 * Almacén, Ensamblaje o Inventarios registran su preparación. Los estados están en {@link FlujoSolicitudVenta}.
 *
 * <p>Una solicitud no reserva la moto. La venta reutiliza {@link VentasService} y la disponibilidad,
 * {@link DisponibilidadService}, con las mismas reglas que Inventario.
 *
 * <p>Qué ve cada uno:
 * <ul>
 *   <li>El vendedor: sus propias solicitudes.</li>
 *   <li>Quien atiende (VENTA_ATENDER): las solicitudes de sus tiendas.</li>
 *   <li>Quien prepara (PREPARACION_ACTUALIZAR): las solicitudes de motos que están en sus sedes.</li>
 *   <li>Administración, y las cuentas antiguas sin sedes asignadas, ven todas.</li>
 * </ul>
 * Fuera de la ficha de Inventario nunca se muestra el chasis completo, el motor ni la DUA.
 */
@Service
public class SolicitudesVenta {
    public record Pagina<T>(List<T> items, int pagina, long totalElementos) {}
    public record Opcion(String marca, String modelo, String color) {}
    /** Unidad vista desde Ventas. {@code solicitudesActivas}: cuántos pedidos abiertos tiene (de cualquier vendedor). */
    public record Moto(long id, String marca, String modelo, String color, String chasisVista, String ubicacion,
        String preparacion, String disponibilidad, String motivo, boolean puedeSolicitar,
        boolean solicitudPropiaActiva, int solicitudesActivas, boolean armadoPendiente, OffsetDateTime actualizadoEn) {}
    public record Solicitud(long id, long motocicletaId, String solicitante, String responsable, String tienda,
        String estado, boolean requiereArmado, String observacion, OffsetDateTime creadaEn,
        OffsetDateTime actualizadaEn, String vistaPor, OffsetDateTime vistaEn, Moto moto) {}
    public record Evento(String estado, String motivo, String actor, OffsetDateTime fecha) {}

    private record Cuenta(long id, boolean sinRestriccion) {}
    private record Cabecera(long id, long motoId, long solicitanteId, String estado) {}
    private record Extra(String preparacion, int activas, boolean propia, boolean armado) {}
    private record Fila(long id, long motoId, String solicitante, String responsable, String tienda, String estado,
        boolean requiereArmado, String observacion, OffsetDateTime creadaEn, OffsetDateTime actualizadaEn,
        String vistaPor, OffsetDateTime vistaEn) {}
    private record Filtro(String sql, List<Object> parametros) {}

    static final int TAMANO = 10;
    /** "('CANCELACION_SOLICITADA','EN_ATENCION','PENDIENTE')", generado desde FlujoSolicitudVenta. */
    private static final String ACTIVOS = FlujoSolicitudVenta.ACTIVOS.stream().sorted()
        .map(e -> "'" + e + "'").collect(Collectors.joining(",", "(", ")"));

    private final JdbcTemplate jdbc;
    private final DisponibilidadService disponibilidad;
    private final PermisoService permisos;
    private final VentasService ventas;
    private final PreparacionMotos preparacion;

    public SolicitudesVenta(JdbcTemplate jdbc, DisponibilidadService disponibilidad, PermisoService permisos,
                            VentasService ventas, PreparacionMotos preparacion) {
        this.jdbc = jdbc;
        this.disponibilidad = disponibilidad;
        this.permisos = permisos;
        this.ventas = ventas;
        this.preparacion = preparacion;
    }

    // ------------------------------------------------------------------ Buscar motos

    public List<Opcion> opciones() {
        return jdbc.query("SELECT DISTINCT marca, modelo, color FROM motocicleta ORDER BY marca, modelo, color",
            (rs, n) -> new Opcion(rs.getString(1), rs.getString(2), rs.getString(3)));
    }

    public Pagina<Moto> buscar(String marca, String modelo, String color, String chasis, int pagina, String actor) {
        validarPagina(pagina);
        String ma = limpiar(marca), mo = limpiar(modelo), co = limpiar(color), ch = limpiar(chasis);
        if (ma.isEmpty() && mo.isEmpty() && co.isEmpty() && ch.isEmpty())
            throw error(HttpStatus.BAD_REQUEST, "Selecciona un filtro o escribe el chasis para buscar.");
        if (!ch.isEmpty() && ch.length() < 4)
            throw error(HttpStatus.BAD_REQUEST, "Escribe al menos cuatro caracteres del chasis.");
        String where = " FROM motocicleta WHERE (?='' OR lower(marca)=lower(?)) AND (?='' OR lower(modelo)=lower(?)) "
            + "AND (?='' OR lower(color)=lower(?)) AND (?='' OR upper(chasis_completo)=upper(?) "
            + "OR (length(?)=4 AND right(upper(chasis_completo),4)=upper(?)))";
        Object[] filtros = {ma, ma, mo, mo, co, co, ch, ch, ch, ch};
        Long total = jdbc.queryForObject("SELECT count(*)" + where, Long.class, filtros);
        var parametros = new ArrayList<Object>(List.of(filtros));
        parametros.add(TAMANO);
        parametros.add((long) pagina * TAMANO);
        List<Long> ids = jdbc.query("SELECT id_motocicleta" + where
            + " ORDER BY marca, modelo, chasis_completo LIMIT ? OFFSET ?", (rs, n) -> rs.getLong(1), parametros.toArray());
        return new Pagina<>(motos(ids, cuenta(actor)), pagina, total == null ? 0 : total);
    }

    public Moto moto(long id, String actor) {
        return motos(List.of(id), cuenta(actor)).get(0);
    }

    // ------------------------------------------------------------------ Solicitudes

    @Transactional
    public Solicitud crear(long motoId, boolean requiereArmado, String observacion, String actor) {
        bloquearMoto(motoId);
        var cuenta = cuenta(actor);
        var moto = motos(List.of(motoId), cuenta).get(0);
        if (!moto.puedeSolicitar()) throw error(HttpStatus.CONFLICT, "La moto ya no está disponible. Actualiza la búsqueda.");
        if (moto.solicitudPropiaActiva())
            throw error(HttpStatus.CONFLICT, "Ya tienes una solicitud activa para esta moto. Revisa Mis solicitudes.");
        Long tienda = jdbc.query("SELECT id_tienda FROM usuario_tienda WHERE id_usuario=?",
            rs -> rs.next() ? rs.getLong(1) : null, cuenta.id());
        Long id = jdbc.queryForObject("INSERT INTO solicitud_venta(id_motocicleta, id_solicitante, id_tienda, requiere_armado, "
            + "observacion) VALUES (?,?,?,?,?) RETURNING id_solicitud", Long.class,
            motoId, cuenta.id(), tienda, requiereArmado, texto(observacion, false));
        evento(id, FlujoSolicitudVenta.PENDIENTE, "Solicitud enviada a Facturación; no modifica la disponibilidad de la moto.", cuenta.id());
        return detalle(id, actor);
    }

    /** {@code vista}: "mis" (las propias) o "equipo" (la bandeja de quien atiende o prepara, según sus sedes). */
    public Pagina<Solicitud> listar(String vista, String estado, int pagina, String actor) {
        validarPagina(pagina);
        var cuenta = cuenta(actor);
        String filtroEstado = limpiar(estado);
        if (!filtroEstado.isEmpty() && !FlujoSolicitudVenta.ESTADOS.contains(filtroEstado))
            throw error(HttpStatus.BAD_REQUEST, "Estado no válido.");
        Filtro alcance;
        if ("equipo".equals(vista)) {
            boolean atiende = permisos.permitido(actor, "VENTA_ATENDER");
            boolean prepara = permisos.permitido(actor, "PREPARACION_ACTUALIZAR");
            if (!atiende && !prepara) throw error(HttpStatus.FORBIDDEN, "No tienes acceso a la bandeja del equipo.");
            alcance = alcanceEquipo(cuenta, atiende, prepara);
        } else {
            alcance = new Filtro("s.id_solicitante=?", List.of(cuenta.id()));
        }
        String where = " FROM solicitud_venta s WHERE " + alcance.sql() + " AND (?='' OR s.estado=?)";
        var parametros = new ArrayList<Object>(alcance.parametros());
        parametros.add(filtroEstado);
        parametros.add(filtroEstado);
        Long total = jdbc.queryForObject("SELECT count(*)" + where, Long.class, parametros.toArray());
        parametros.add(TAMANO);
        parametros.add((long) pagina * TAMANO);
        List<Long> ids = jdbc.query("SELECT s.id_solicitud" + where
            + " ORDER BY s.creada_en DESC, s.id_solicitud DESC LIMIT ? OFFSET ?", (rs, n) -> rs.getLong(1), parametros.toArray());
        return new Pagina<>(solicitudes(ids, cuenta), pagina, total == null ? 0 : total);
    }

    public Solicitud detalle(long id, String actor) {
        var cuenta = cuenta(actor);
        verificarAcceso(id, cuenta, actor);
        return solicitudes(List.of(id), cuenta).get(0);
    }

    public List<Evento> historial(long id, String actor) {
        verificarAcceso(id, cuenta(actor), actor);
        return jdbc.query("SELECT e.estado, e.motivo, u.nombre_usuario, e.fecha FROM solicitud_venta_evento e "
            + "JOIN usuario u ON u.id_usuario=e.id_actor WHERE e.id_solicitud=? ORDER BY e.id_evento",
            (rs, n) -> new Evento(rs.getString(1), rs.getString(2), rs.getString(3), rs.getObject(4, OffsetDateTime.class)), id);
    }

    /** El vendedor cancela su solicitud (o pide cancelarla si ya está en atención). */
    @Transactional
    public Solicitud cancelar(long id, String motivo, String actor) {
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        if (solicitud.solicitanteId() != cuenta.id()) throw error(HttpStatus.FORBIDDEN, "Solo puedes cancelar tus solicitudes.");
        cambiar(solicitud, FlujoSolicitudVenta.alCancelar(solicitud.estado()), texto(motivo, true), cuenta.id());
        return detalle(id, actor);
    }

    /** Facturación o Administración: atender, rechazar o resolver una cancelación pedida por el vendedor. */
    @Transactional
    public Solicitud atender(long id, String accion, String motivo, String actor) {
        if (!permisos.permitido(actor, "VENTA_ATENDER")) throw error(HttpStatus.FORBIDDEN, "No puedes atender solicitudes.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, cuenta, true, false);
        String siguiente = FlujoSolicitudVenta.alAtender(accion, solicitud.estado());
        String nota = texto(motivo, true);
        jdbc.update("UPDATE solicitud_venta SET id_responsable=? WHERE id_solicitud=?", cuenta.id(), id);
        cambiar(solicitud, siguiente, nota, cuenta.id());
        return detalle(id, actor);
    }

    /**
     * Facturación abre la solicitud: queda registrado quién la leyó y cuándo. Si estaba pendiente pasa a "En atención";
     * la lectura no confirma la venta ni el armado.
     */
    @Transactional
    public Solicitud marcarVista(long id, String actor) {
        if (!permisos.permitido(actor, "VENTA_ATENDER"))
            throw error(HttpStatus.FORBIDDEN, "Solo el equipo de Facturación puede registrar la lectura.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, cuenta, true, false);
        int n = jdbc.update("UPDATE solicitud_venta SET vista_por=?, vista_en=CURRENT_TIMESTAMP WHERE id_solicitud=? AND vista_en IS NULL",
            cuenta.id(), id);
        if (n > 0) {
            if (FlujoSolicitudVenta.PENDIENTE.equals(solicitud.estado())) {
                jdbc.update("UPDATE solicitud_venta SET id_responsable=coalesce(id_responsable,?) WHERE id_solicitud=?", cuenta.id(), id);
                cambiar(solicitud, FlujoSolicitudVenta.EN_ATENCION,
                    "Solicitud abierta por Facturación; la lectura no confirma venta ni armado.", cuenta.id());
            } else evento(id, "VISTA", "Solicitud abierta por Facturación.", cuenta.id());
        }
        return detalle(id, actor);
    }

    /** Almacén, Ensamblaje o Inventarios registran la etapa de preparación de la unidad. */
    @Transactional
    public Solicitud preparar(long id, String etapa, String motivo, String actor) {
        if (!permisos.permitido(actor, "PREPARACION_ACTUALIZAR")) throw error(HttpStatus.FORBIDDEN, "No puedes registrar preparación.");
        var solicitud = bloquear(id);
        var cuenta = cuenta(actor);
        exigirAlcance(id, cuenta, false, true);
        FlujoSolicitudVenta.exigirEnAtencion(solicitud.estado());
        FlujoSolicitudVenta.validarPreparacion(etapa);
        String nota = texto(motivo, true);
        preparacion.registrar(solicitud.motoId(), etapa, nota, cuenta.id());
        evento(id, etapa, nota, cuenta.id());
        jdbc.update("UPDATE solicitud_venta SET actualizada_en=CURRENT_TIMESTAMP WHERE id_solicitud=?", id);
        return detalle(id, actor);
    }

    /** Registra la venta (pago y comprobante externos). Las demás solicitudes activas de la moto se rechazan. */
    @Transactional
    public Solicitud vender(long id, Long tiendaId, String pago, String comprobante, BigDecimal importe, String actor) {
        if (!permisos.permitido(actor, "VENTAS_REGISTRAR")) throw error(HttpStatus.FORBIDDEN, "No puedes registrar ventas.");
        var solicitud = bloquear(id);
        exigirAlcance(id, cuenta(actor), true, false);
        FlujoSolicitudVenta.exigirEnAtencion(solicitud.estado());
        ventas.registrarDesdeSolicitud(actor, tiendaId, solicitud.motoId(), pago, comprobante, importe, id);
        return detalle(id, actor);
    }

    // ------------------------------------------------------------------ Consultas por página (sin N+1)

    /** Datos de varias motos con pocas consultas; la disponibilidad sigue la regla de Inventario. */
    private List<Moto> motos(List<Long> ids, Cuenta cuenta) {
        if (ids.isEmpty()) return List.of();
        // Parámetros en el orden del SQL: primero la cuenta (EXISTS), luego los ids (IN).
        var parametros = new ArrayList<Object>();
        parametros.add(cuenta.id());
        parametros.addAll(ids);
        Map<Long, Extra> extras = new HashMap<>();
        jdbc.query("SELECT m.id_motocicleta, "
            + "(SELECT p.estado FROM preparacion_motocicleta_evento p WHERE p.id_motocicleta=m.id_motocicleta "
            + "ORDER BY p.id_evento DESC LIMIT 1), "
            + "(SELECT count(*) FROM solicitud_venta s WHERE s.id_motocicleta=m.id_motocicleta AND s.estado IN " + ACTIVOS + "), "
            + "EXISTS(SELECT 1 FROM solicitud_venta s WHERE s.id_motocicleta=m.id_motocicleta AND s.id_solicitante=? "
            + "AND s.estado IN " + ACTIVOS + "), "
            + "EXISTS(SELECT 1 FROM pedido_armado a WHERE a.id_motocicleta=m.id_motocicleta "
            + "AND a.estado IN ('PENDIENTE','EN_ESPERA','EN_PROCESO')) "
            + "FROM motocicleta m WHERE m.id_motocicleta IN (" + marcadores(ids.size()) + ")",
            rs -> { extras.put(rs.getLong(1), new Extra(rs.getString(2), rs.getInt(3), rs.getBoolean(4), rs.getBoolean(5))); },
            parametros.toArray());
        return ids.stream().map(id -> {
            // Hasta la vista SQL de estado (Fase 3), la disponibilidad se calcula con DisponibilidadService.
            var unidad = disponibilidad.consultar(id);
            var extra = extras.getOrDefault(id, new Extra(null, 0, false, false));
            return new Moto(id, unidad.marca(), unidad.modelo(), unidad.color(), ChasisVista.de(unidad.chasis()),
                unidad.ubicacion(), extra.preparacion() == null ? "SIN_CONFIRMAR" : extra.preparacion(), unidad.estado(),
                unidad.motivo(), unidad.puedeOfrecerse(), extra.propia(), extra.activas(), extra.armado(), unidad.actualizadoEn());
        }).toList();
    }

    private List<Solicitud> solicitudes(List<Long> ids, Cuenta cuenta) {
        if (ids.isEmpty()) return List.of();
        Map<Long, Fila> filas = new HashMap<>();
        jdbc.query("SELECT s.id_solicitud, s.id_motocicleta, u.nombre_usuario, r.nombre_usuario, t.nombre, s.estado, "
            + "s.requiere_armado, s.observacion, s.creada_en, s.actualizada_en, lector.nombre_usuario, s.vista_en FROM solicitud_venta s "
            + "JOIN usuario u ON u.id_usuario=s.id_solicitante LEFT JOIN usuario r ON r.id_usuario=s.id_responsable "
            + "LEFT JOIN usuario lector ON lector.id_usuario=s.vista_por "
            + "LEFT JOIN ubicacion t ON t.id_ubicacion=s.id_tienda WHERE s.id_solicitud IN (" + marcadores(ids.size()) + ")",
            rs -> { filas.put(rs.getLong(1), new Fila(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getBoolean(7), rs.getString(8),
                rs.getObject(9, OffsetDateTime.class), rs.getObject(10, OffsetDateTime.class),
                rs.getString(11), rs.getObject(12, OffsetDateTime.class))); },
            ids.toArray());
        var motoIds = new ArrayList<>(new LinkedHashSet<>(ids.stream().filter(filas::containsKey).map(i -> filas.get(i).motoId()).toList()));
        Map<Long, Moto> motos = new HashMap<>();
        motos(motoIds, cuenta).forEach(m -> motos.put(m.id(), m));
        return ids.stream().filter(filas::containsKey).map(filas::get).map(f -> new Solicitud(f.id(), f.motoId(), f.solicitante(),
            f.responsable(), f.tienda(), f.estado(), f.requiereArmado(), f.observacion(), f.creadaEn(), f.actualizadaEn(),
            f.vistaPor(), f.vistaEn(), motos.get(f.motoId()))).toList();
    }

    // ------------------------------------------------------------------ Alcance por sede

    /** Bandeja del equipo: solicitudes de las tiendas de quien atiende o de motos en las sedes de quien prepara. */
    private Filtro alcanceEquipo(Cuenta cuenta, boolean atiende, boolean prepara) {
        if (cuenta.sinRestriccion()) return new Filtro("TRUE", List.of());
        var partes = new ArrayList<String>();
        var parametros = new ArrayList<Object>();
        if (atiende) {
            // Las solicitudes sin tienda (anteriores a V47) solo las ven los roles con alcance global.
            partes.add("s.id_tienda IN (SELECT id_ubicacion FROM usuario_sede WHERE id_usuario=?)");
            parametros.add(cuenta.id());
        }
        if (prepara) {
            partes.add("EXISTS(SELECT 1 FROM motocicleta_ubicacion_actual a JOIN usuario_sede us ON us.id_ubicacion=a.id_ubicacion "
                + "WHERE a.id_motocicleta=s.id_motocicleta AND us.id_usuario=?)");
            parametros.add(cuenta.id());
        }
        return new Filtro(partes.isEmpty() ? "FALSE" : "(" + String.join(" OR ", partes) + ")", parametros);
    }

    private boolean enAlcance(long id, Cuenta cuenta, boolean atiende, boolean prepara) {
        var alcance = alcanceEquipo(cuenta, atiende, prepara);
        var parametros = new ArrayList<Object>();
        parametros.add(id);
        parametros.addAll(alcance.parametros());
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_venta s WHERE s.id_solicitud=? AND "
            + alcance.sql() + ")", Boolean.class, parametros.toArray()));
    }

    private void exigirAlcance(long id, Cuenta cuenta, boolean atiende, boolean prepara) {
        if (!enAlcance(id, cuenta, atiende, prepara))
            throw error(HttpStatus.FORBIDDEN, "Esta solicitud es de otra tienda.");
    }

    /** Ve la solicitud quien la creó o el equipo de su tienda o de la sede donde está la moto. */
    private void verificarAcceso(long id, Cuenta cuenta, String actor) {
        Long solicitante = jdbc.query("SELECT id_solicitante FROM solicitud_venta WHERE id_solicitud=?",
            rs -> rs.next() ? rs.getLong(1) : null, id);
        if (solicitante == null) throw error(HttpStatus.NOT_FOUND, "Solicitud no encontrada.");
        if (solicitante == cuenta.id()) return;
        boolean atiende = permisos.permitido(actor, "VENTA_ATENDER");
        boolean prepara = permisos.permitido(actor, "PREPARACION_ACTUALIZAR");
        if ((atiende || prepara) && enAlcance(id, cuenta, atiende, prepara)) return;
        throw error(HttpStatus.FORBIDDEN, "Esta solicitud pertenece a otra cuenta o a otra tienda.");
    }

    // ------------------------------------------------------------------ Apoyo

    private void cambiar(Cabecera solicitud, String estado, String motivo, long actor) {
        jdbc.update("UPDATE solicitud_venta SET estado=?, actualizada_en=CURRENT_TIMESTAMP WHERE id_solicitud=?", estado, solicitud.id());
        evento(solicitud.id(), estado, motivo, actor);
    }

    private void evento(long id, String estado, String motivo, long actor) {
        jdbc.update("INSERT INTO solicitud_venta_evento(id_solicitud, estado, motivo, id_actor) VALUES (?,?,?,?)", id, estado, motivo, actor);
    }

    /** Toda mutación bloquea primero la moto (igual que la venta y la asignación) y luego la solicitud. */
    private Cabecera bloquear(long id) {
        Long moto = jdbc.query("SELECT id_motocicleta FROM solicitud_venta WHERE id_solicitud=?",
            rs -> rs.next() ? rs.getLong(1) : null, id);
        if (moto == null) throw error(HttpStatus.NOT_FOUND, "Solicitud no encontrada.");
        bloquearMoto(moto);
        return jdbc.queryForObject("SELECT id_solicitud, id_motocicleta, id_solicitante, estado FROM solicitud_venta "
            + "WHERE id_solicitud=? FOR UPDATE", (rs, n) -> new Cabecera(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4)), id);
    }

    private void bloquearMoto(long id) {
        if (jdbc.query("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=? FOR UPDATE", (rs, n) -> rs.getLong(1), id).isEmpty())
            throw error(HttpStatus.NOT_FOUND, "Moto no encontrada.");
    }

    /**
     * Solo los roles con alcance global ({@link PoliticaSedes#alcanceGlobal}: Administración e Inventarios)
     * ven todas las sedes. Una cuenta de otro rol sin sede no ve la bandeja del equipo hasta que se la asignen.
     */
    private Cuenta cuenta(String actor) {
        var cuenta = jdbc.query("SELECT u.id_usuario, r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol "
            + "WHERE u.nombre_usuario=? AND u.estado='ACTIVO'",
            rs -> rs.next() ? new Cuenta(rs.getLong(1), PoliticaSedes.alcanceGlobal(rs.getString(2))) : null, actor);
        if (cuenta == null) throw error(HttpStatus.FORBIDDEN, "Cuenta no válida.");
        return cuenta;
    }

    private static String marcadores(int cantidad) { return String.join(",", Collections.nCopies(cantidad, "?")); }

    private static String limpiar(String valor) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > 120) throw error(HttpStatus.BAD_REQUEST, "Filtro demasiado largo.");
        return v;
    }

    private static void validarPagina(int pagina) {
        if (pagina < 0 || pagina > 100_000) throw error(HttpStatus.BAD_REQUEST, "Página no válida.");
    }

    private static String texto(String valor, boolean obligatorio) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > 1000 || (obligatorio && v.isEmpty()))
            throw error(HttpStatus.BAD_REQUEST, "Escribe un motivo de hasta 1000 caracteres.");
        return v.isEmpty() ? null : v;
    }

    private static ResponseStatusException error(HttpStatus estado, String mensaje) {
        return new ResponseStatusException(estado, mensaje);
    }
}
