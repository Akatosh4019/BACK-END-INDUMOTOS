package pe.indumotos.ventas.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase.Registro;
import pe.indumotos.ventas.application.port.out.RegistroVentaRepository;
import pe.indumotos.ventas.domain.DatosRegistroVenta;
import pe.indumotos.ventas.domain.UnidadRegistrada;

/**
 * Adaptador de salida: control de ventas (V57, V60). Los campos del formulario se guardan como JSON en
 * {@code datos} y la identificación de la moto en {@code moto}; fecha, cliente y estado van también en columnas
 * para buscar y ordenar.
 */
@Repository
public class JdbcRegistroVentaRepository implements RegistroVentaRepository {
    private static final String SELECCION = "SELECT r.*, u.nombre_usuario, t.nombre AS tienda FROM registro_venta_comercial r "
        + "JOIN usuario u ON u.id_usuario=r.id_registrador JOIN ubicacion t ON t.id_ubicacion=r.id_tienda ";
    private static final String FILTRO = "WHERE (? OR r.id_registrador=?) "
        + "AND (?='' OR strpos(lower(r.cliente||' '||(r.moto->>'chasis')),?)>0 OR strpos(lower(r.datos->>'gar'),?)>0 "
        + "OR strpos(lower(r.datos->>'comprobanteActual'),?)>0) "
        + "AND (?::date IS NULL OR r.fecha>=?::date) AND (?::date IS NULL OR r.fecha<=?::date) ";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper();

    public JdbcRegistroVentaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static List<Object> parametros(Filtro f) {
        return new ArrayList<>(List.of(f.todos(), f.cuentaId(), f.texto(), f.texto(), f.texto(), f.texto()));
    }

    private static Object[] conFechas(Filtro f, Object... extra) {
        var p = parametros(f);
        p.add(f.desde()); p.add(f.desde()); p.add(f.hasta()); p.add(f.hasta());
        p.addAll(List.of(extra));
        return p.toArray();
    }

    @Override
    public long contar(Filtro filtro) {
        Long total = jdbc.queryForObject("SELECT count(*) FROM registro_venta_comercial r " + FILTRO, Long.class, conFechas(filtro));
        return total == null ? 0 : total;
    }

    @Override
    public List<Registro> listar(Filtro filtro, int limite, long desde) {
        return jdbc.query(SELECCION + FILTRO + "ORDER BY r.id_registro DESC LIMIT ? OFFSET ?", (rs, n) -> registro(rs),
            conFechas(filtro, limite, desde));
    }

    @Override
    public Optional<Registro> leer(long id, boolean todos, long cuentaId) {
        return jdbc.query(SELECCION + "WHERE r.id_registro=? AND (? OR r.id_registrador=?)", (rs, n) -> registro(rs),
            id, todos, cuentaId).stream().findFirst();
    }

    @Override
    public Optional<UnidadRegistrada> bloquearMoto(long motoId) {
        return jdbc.query("SELECT marca, modelo, color, chasis_completo, numero_motor, dua, item_dua FROM motocicleta "
            + "WHERE id_motocicleta=? FOR UPDATE", (rs, n) -> new UnidadRegistrada(rs.getString(1), rs.getString(2),
            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)), motoId).stream().findFirst();
    }

    @Override
    public void bloquearRegistro(long id) {
        jdbc.queryForObject("SELECT id_registro FROM registro_venta_comercial WHERE id_registro=? FOR UPDATE", Long.class, id);
    }

    @Override
    public Optional<Long> porClave(UUID clave) {
        return jdbc.query("SELECT id_registro FROM registro_venta_comercial WHERE clave_guardado=?", (rs, n) -> rs.getLong(1), clave)
            .stream().findFirst();
    }

    @Override
    public long tiendaDe(long id) {
        return jdbc.queryForObject("SELECT id_tienda FROM registro_venta_comercial WHERE id_registro=?", Long.class, id);
    }

    @Override
    public boolean solicitudDeMoto(long solicitudId, long motoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM solicitud_venta WHERE id_solicitud=? "
            + "AND id_motocicleta=?)", Boolean.class, solicitudId, motoId));
    }

    @Override
    public String estadoSolicitud(long solicitudId) {
        return jdbc.queryForObject("SELECT estado FROM solicitud_venta WHERE id_solicitud=?", String.class, solicitudId);
    }

    @Override
    public Optional<Long> ventaDeMoto(long motoId) {
        return jdbc.query("SELECT id_venta FROM venta_motocicleta WHERE id_motocicleta=?", (rs, n) -> rs.getLong(1), motoId)
            .stream().findFirst();
    }

    @Override
    public long crear(UUID clave, long motoId, long registradorId, long tiendaId, Long solicitudId, Long ventaId,
                      DatosRegistroVenta datos, UnidadRegistrada moto) {
        try {
            return jdbc.queryForObject("INSERT INTO registro_venta_comercial(clave_guardado, id_motocicleta, id_registrador, "
                + "id_tienda, id_solicitud, id_venta, fecha, cliente, estado_comprobante, datos, moto) "
                + "VALUES (?,?,?,?,?,?,?::date,?,?,?::jsonb,?::jsonb) RETURNING id_registro", Long.class,
                clave, motoId, registradorId, tiendaId, solicitudId, ventaId, datos.fecha(), datos.cliente(),
                datos.estadoComprobante(), aJson(datos), aJson(moto));
        } catch (DuplicateKeyException e) {
            throw ReglaNegocioException.conflicto("Esta moto ya tiene un registro activo. Abre ese registro desde la lista para continuarlo.");
        }
    }

    @Override
    public void actualizar(long id, Long ventaId, DatosRegistroVenta datos, UnidadRegistrada moto) {
        jdbc.update("UPDATE registro_venta_comercial SET id_venta=?, fecha=?::date, cliente=?, estado_comprobante=?, "
            + "datos=?::jsonb, moto=?::jsonb, actualizado_en=CURRENT_TIMESTAMP WHERE id_registro=?",
            ventaId, datos.fecha(), datos.cliente(), datos.estadoComprobante(), aJson(datos), aJson(moto), id);
    }

    @Override
    public void auditar(long id, boolean nuevo, DatosRegistroVenta antes, DatosRegistroVenta despues, String actor) {
        jdbc.update("INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_antes, datos_despues, actor) "
            + "VALUES ('registro_venta', ?, ?, ?::jsonb, ?::jsonb, ?)", id, nuevo ? "INSERT" : "UPDATE",
            antes == null ? null : aJson(antes), aJson(despues), actor);
    }

    private Registro registro(ResultSet rs) throws SQLException {
        return new Registro(rs.getLong("id_registro"), rs.getLong("id_motocicleta"), rs.getObject("id_solicitud", Long.class),
            rs.getObject("id_venta", Long.class), rs.getString("nombre_usuario"), rs.getString("tienda"),
            desdeJson(rs.getString("datos"), DatosRegistroVenta.class), desdeJson(rs.getString("moto"), UnidadRegistrada.class),
            rs.getString("creado_en"), rs.getString("actualizado_en"));
    }

    private String aJson(Object valor) {
        try {
            return json.writeValueAsString(valor);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar el registro", e);
        }
    }

    private <T> T desdeJson(String valor, Class<T> tipo) {
        try {
            return json.readValue(valor, tipo);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo leer el registro", e);
        }
    }
}
