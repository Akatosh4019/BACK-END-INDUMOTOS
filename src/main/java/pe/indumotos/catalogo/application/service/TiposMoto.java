package pe.indumotos.catalogo.application.service;

import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Tipos de moto (Lineal, Scooter, Todo terreno…) que el cliente administra sin tocar el código. */
@Service
public class TiposMoto {
    public record Tipo(long id, String nombre, String icono, int orden, boolean activo, long modelos) {}
    public record Datos(String nombre, String icono, Integer orden, Boolean activo) {}

    private static final String SELECT = "SELECT t.id_tipo,t.nombre,t.icono,t.orden,t.activo," +
        "(SELECT count(*) FROM catalogo_modelo m WHERE m.id_tipo=t.id_tipo) FROM catalogo_tipo t ";
    private final JdbcTemplate jdbc;

    public TiposMoto(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Tipo> listar(boolean incluirInactivos) {
        return jdbc.query(SELECT + (incluirInactivos ? "" : "WHERE t.activo ") + "ORDER BY t.orden,t.nombre",
            (rs, n) -> new Tipo(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                rs.getBoolean(5), rs.getLong(6)));
    }

    @Transactional
    public Tipo crear(Datos datos) {
        var limpio = validar(datos, true);
        try {
            Long id = jdbc.queryForObject("INSERT INTO catalogo_tipo(nombre,icono,orden,activo) " +
                "VALUES (?,?,?,?) RETURNING id_tipo", Long.class,
                limpio.nombre(), limpio.icono(), limpio.orden(), limpio.activo());
            return buscar(id == null ? 0 : id);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un tipo con ese nombre");
        }
    }

    @Transactional
    public Tipo actualizar(long id, Datos datos) {
        var limpio = validar(datos, false);
        int cambios;
        try {
            cambios = jdbc.update("UPDATE catalogo_tipo SET nombre=?,icono=?,orden=?,activo=?," +
                "actualizado_en=CURRENT_TIMESTAMP WHERE id_tipo=?",
                limpio.nombre(), limpio.icono(), limpio.orden(), limpio.activo(), id);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un tipo con ese nombre");
        }
        if (cambios == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipo de moto no encontrado");
        return buscar(id);
    }

    private Tipo buscar(long id) {
        return jdbc.query(SELECT + "WHERE t.id_tipo=?", (rs, n) -> new Tipo(rs.getLong(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getBoolean(5), rs.getLong(6)), id)
            .stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipo de moto no encontrado"));
    }

    /** Normaliza y valida. Para crear, el estado por defecto es activo; para editar es obligatorio. */
    static Datos validar(Datos datos, boolean creando) {
        if (datos == null) throw invalido("Indica los datos del tipo de moto");
        String nombre = datos.nombre() == null ? "" : datos.nombre().trim().replaceAll("\\s+", " ");
        if (nombre.length() < 2 || nombre.length() > 60)
            throw invalido("El nombre debe tener entre 2 y 60 caracteres");
        String icono = datos.icono() == null || datos.icono().isBlank() ? "bike" : datos.icono().trim();
        if (!icono.matches("[a-z0-9-]{1,40}")) throw invalido("El ícono no es válido");
        int orden = datos.orden() == null ? 0 : datos.orden();
        if (orden < 0 || orden > 999) throw invalido("El orden debe estar entre 0 y 999");
        if (!creando && datos.activo() == null) throw invalido("Indica si el tipo está activo");
        return new Datos(nombre, icono, orden, datos.activo() == null || datos.activo());
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
