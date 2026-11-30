package pe.indumotos.trabajadores.application.service;

import java.util.LinkedHashSet;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.trabajadores.domain.PoliticaSedes;

/**
 * Sede donde trabaja cada trabajador (almacén, tienda, taller o despacho). Cada trabajador tiene una sola,
 * que se guarda como principal en usuario_sede. Las reglas por rol están en {@link PoliticaSedes}.
 * Si la sede es una tienda y el rol trabaja por tienda, se copia a usuario_tienda para los módulos de venta.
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
     * Reemplaza la sede del trabajador. Se recibe como lista por compatibilidad con clientes anteriores,
     * pero la política admite una sola. {@code principalId}, si llega, debe ser esa misma sede.
     */
    @Transactional
    public List<Sede> guardar(long usuarioId, List<Long> sedes, Long principalId, String rol, String actor) {
        var ids = new LinkedHashSet<Long>(sedes == null ? List.of() : sedes);
        ids.remove(null);
        var tipos = new java.util.ArrayList<String>();
        for (Long id : ids) {
            String tipo = jdbc.query("SELECT tipo FROM ubicacion WHERE id_ubicacion=? AND activo",
                rs -> rs.next() ? rs.getString(1) : null, id);
            if (tipo == null) throw invalido("La sede elegida no existe o está inactiva");
            tipos.add(tipo);
        }
        String error = PoliticaSedes.validar(rol, tipos);
        if (error != null) throw invalido(error);

        jdbc.update("DELETE FROM usuario_sede WHERE id_usuario=?", usuarioId);
        if (ids.isEmpty()) {
            jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
            return List.of();
        }
        long sede = ids.iterator().next();
        if (principalId != null && principalId != sede) throw invalido("La sede principal debe ser su sede");
        jdbc.update("INSERT INTO usuario_sede(id_usuario,id_ubicacion,principal,id_asignador) " +
            "VALUES (?,?,true,(SELECT id_usuario FROM usuario WHERE nombre_usuario=?))", usuarioId, sede, actor);

        // Tienda de venta para los módulos que trabajan por tienda (usuario_tienda, V26).
        if (PoliticaSedes.requiereTienda(rol))
            jdbc.update("INSERT INTO usuario_tienda(id_usuario,id_tienda,id_asignador) " +
                "SELECT ?,?,id_usuario FROM usuario WHERE nombre_usuario=? " +
                "ON CONFLICT(id_usuario) DO UPDATE SET id_tienda=EXCLUDED.id_tienda," +
                "id_asignador=EXCLUDED.id_asignador,asignada_en=CURRENT_TIMESTAMP", usuarioId, sede, actor);
        else
            jdbc.update("DELETE FROM usuario_tienda WHERE id_usuario=?", usuarioId);
        return listar(usuarioId);
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
