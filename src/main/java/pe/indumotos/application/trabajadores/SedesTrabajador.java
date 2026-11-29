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
 * Las reglas por rol (cuántas sedes y de qué tipo) están en {@link PoliticaSedes}.
 * La tienda principal se copia a usuario_tienda para los módulos que trabajan por tienda.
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
        if (ids.size() > PoliticaSedes.MAXIMO_SEDES) throw invalido("Un trabajador puede tener hasta "
            + PoliticaSedes.MAXIMO_SEDES + " sedes");
        var tipos = new java.util.ArrayList<String>();
        for (Long id : ids) {
            String tipo = jdbc.query("SELECT tipo FROM ubicacion WHERE id_ubicacion=? AND activo",
                rs -> rs.next() ? rs.getString(1) : null, id);
            if (tipo == null) throw invalido("Una de las sedes elegidas no existe o está inactiva");
            tipos.add(tipo);
        }
        String error = PoliticaSedes.validar(rol, tipos);
        if (error != null) throw invalido(error);
        if (ids.isEmpty()) {
            jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=?", usuarioId);
            jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
            return List.of();
        }
        long principal = principalId != null ? principalId : ids.iterator().next();
        if (!ids.contains(principal)) throw invalido("La sede principal debe ser una de sus sedes");
        boolean soloTiendas = PoliticaSedes.requiereTienda(rol);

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
