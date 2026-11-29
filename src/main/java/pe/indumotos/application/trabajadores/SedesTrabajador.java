package pe.indumotos.application.trabajadores;

import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Sedes donde trabaja cada trabajador (almacén, tienda o taller). Puede tener varias y una es la principal.
 * Reglas:
 * - Administración no necesita sede: consulta todas.
 * - Comercial, Facturación y Vitrina trabajan en tiendas: todas sus sedes deben ser tiendas.
 * - La tienda principal se copia a usuario_tienda para los módulos que trabajan por tienda.
 */
@Service
public class SedesTrabajador {
    public record Sede(long id, String codigo, String nombre, String tipo, boolean principal) {}

    private final JdbcTemplate jdbc;

    public SedesTrabajador(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Sede> listar(long usuarioId) {
        return jdbc.query("SELECT u.id_ubicacion,u.codigo,u.nombre,u.tipo,s.principal FROM usuario_sede s " +
            "JOIN ubicacion u ON u.id_ubicacion=s.id_ubicacion WHERE s.id_usuario=? " +
            "ORDER BY s.principal DESC, u.nombre",
            (rs, n) -> new Sede(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5)),
            usuarioId);
    }

    /**
     * Reemplaza las sedes del trabajador. Si no se indica la principal, se toma la primera.
     * Debe llamarse dentro de una transacción (el controlador ya la abre).
     */
    @Transactional
    public List<Sede> guardar(long usuarioId, List<Long> sedes, Long principalId, String rol, String actor) {
        var ids = new LinkedHashSet<Long>(sedes == null ? List.of() : sedes);
        ids.remove(null);
        if (ids.isEmpty()) {
            if (!"ADMIN".equals(rol)) throw invalido("Elige al menos una sede donde trabaja");
            jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=?", usuarioId);
            jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
            return List.of();
        }
        if (ids.size() > 10) throw invalido("Un trabajador puede tener hasta 10 sedes");
        long principal = principalId != null ? principalId : ids.iterator().next();
        if (!ids.contains(principal)) throw invalido("La sede principal debe ser una de sus sedes");

        boolean soloTiendas = DatosTrabajador.rolConTienda(rol);
        for (Long id : ids) {
            String tipo = jdbc.query("SELECT tipo FROM ubicacion WHERE id_ubicacion=? AND activo",
                rs -> rs.next() ? rs.getString(1) : null, id);
            if (tipo == null) throw invalido("Una de las sedes elegidas no existe o está inactiva");
            if (soloTiendas && !"TIENDA".equals(tipo))
                throw invalido("Comercial y Facturación solo pueden tener tiendas como sede");
        }

        jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=?", usuarioId);
        for (Long id : ids)
            jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) " +
                "VALUES (?,?,?,(SELECT id_usuario FROM usuario WHERE nombre_usuario=?))",
                usuarioId, id, id == principal, actor);

        // Tienda principal para los módulos por tienda (usuario_tienda, V26).
        if (soloTiendas)
            jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) " +
                "SELECT ?,?,id_usuario FROM usuario WHERE nombre_usuario=? " +
                "ON CONFLICT(id_usuario) DO UPDATE SET id_tienda=EXCLUDED.id_tienda," +
                "id_asignador=EXCLUDED.id_asignador,asignada_en=CURRENT_TIMESTAMP", usuarioId, principal, actor);
        else
            jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
        return listar(usuarioId);
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
