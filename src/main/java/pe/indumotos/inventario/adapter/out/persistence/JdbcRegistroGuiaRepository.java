package pe.indumotos.inventario.adapter.out.persistence;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase.Borrador;
import pe.indumotos.inventario.application.port.out.RegistroGuiaRepository;

@Repository
public class JdbcRegistroGuiaRepository implements RegistroGuiaRepository {
    private final JdbcTemplate jdbc;

    public JdbcRegistroGuiaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Integer recibidas(long llegadaId) {
        return jdbc.query(
                "SELECT cantidad_recibida FROM llegada WHERE id_llegada=?",
                rs -> rs.next() ? rs.getInt(1) : null,
                llegadaId);
    }

    @Override
    public Integer bloquear(long llegadaId) {
        return jdbc.query(
                "SELECT cantidad_recibida FROM llegada WHERE id_llegada=? " +
                "AND visible_en_listado AND eliminado_en IS NULL FOR UPDATE",
                rs -> rs.next() ? rs.getInt(1) : null,
                llegadaId);
    }

    @Override
    public int registradas(long llegadaId) {
        return jdbc.queryForObject(
                "SELECT count(*) FROM motocicleta WHERE id_llegada=?",
                Integer.class,
                llegadaId);
    }

    @Override
    public boolean terminada(long llegadaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM llegada " +
                "WHERE id_llegada=? AND estado_registro='CONFIRMADA')",
                Boolean.class,
                llegadaId));
    }

    @Override
    public List<Borrador> borradores(long llegadaId) {
        return jdbc.query(
                "SELECT posicion,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua " +
                "FROM borrador_motocicleta WHERE id_llegada=? ORDER BY posicion",
                (rs, row) -> new Borrador(
                        rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)),
                llegadaId);
    }

    @Override
    public boolean modeloInactivo(String marca, String modelo) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM catalogo_modelo WHERE NOT activo " +
                "AND lower(btrim(marca))=lower(?) AND lower(btrim(modelo))=lower(?))",
                Boolean.class,
                marca, modelo));
    }

    @Override
    public boolean combinacionInactiva(String marca, String modelo, String color) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM catalogo_motocicleta " +
                "WHERE NOT activo AND lower(btrim(marca))=lower(?) " +
                "AND lower(btrim(modelo))=lower(?) " +
                "AND lower(btrim(color))=lower(?))",
                Boolean.class,
                marca, modelo, color));
    }

    @Override
    public boolean chasisEnUso(long llegadaId, int posicion, String chasis) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                        "SELECT EXISTS(SELECT 1 FROM motocicleta " +
                        "WHERE upper(btrim(chasis_completo))=upper(btrim(?)))",
                        Boolean.class,
                        chasis))
                || Boolean.TRUE.equals(jdbc.queryForObject(
                        "SELECT EXISTS(SELECT 1 FROM borrador_motocicleta " +
                        "WHERE id_llegada=? AND posicion<>? " +
                        "AND upper(btrim(chasis_completo))=upper(btrim(?)))",
                        Boolean.class,
                        llegadaId, posicion, chasis));
    }

    @Override
    public boolean motorEnUso(long llegadaId, int posicion, String numeroMotor) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM motocicleta
                    WHERE upper(btrim(numero_motor)) = upper(btrim(?))
                    UNION ALL
                    SELECT 1 FROM borrador_motocicleta
                    WHERE id_llegada = ? AND posicion <> ?
                      AND upper(btrim(numero_motor)) = upper(btrim(?))
                )
                """, Boolean.class, numeroMotor, llegadaId, posicion, numeroMotor));
    }

    @Override
    public void asegurarCatalogo(String marca, String modelo, String color, String usuario) {
        jdbc.update(
                "INSERT INTO catalogo_modelo(marca,modelo) VALUES (?,?) " +
                "ON CONFLICT DO NOTHING",
                marca, modelo);
        jdbc.update(
                "INSERT INTO catalogo_motocicleta(marca,modelo,color,id_creador) " +
                "SELECT ?,?,?,id_usuario FROM usuario " +
                "WHERE nombre_usuario=? AND estado='ACTIVO' ON CONFLICT DO NOTHING",
                marca, modelo, color, usuario);
    }

    @Override
    public void guardarBorrador(long llegadaId, Borrador b, String usuario) {
        jdbc.update(
                "INSERT INTO borrador_motocicleta(id_llegada,posicion,marca,modelo,color," +
                "chasis_completo,numero_motor,dua,item_dua,guardado_por) " +
                "SELECT ?,?,?,?,?,?,?,?,?,id_usuario FROM usuario WHERE nombre_usuario=? " +
                "ON CONFLICT(id_llegada,posicion) DO UPDATE " +
                "SET marca=excluded.marca,modelo=excluded.modelo,color=excluded.color," +
                "chasis_completo=excluded.chasis_completo,numero_motor=excluded.numero_motor," +
                "dua=excluded.dua,item_dua=excluded.item_dua," +
                "guardado_por=excluded.guardado_por,actualizado_en=CURRENT_TIMESTAMP",
                llegadaId, b.posicion(), b.marca(), b.modelo(), b.color(), b.chasisCompleto(),
                b.numeroMotor(), b.dua(), b.itemDua(), usuario);
    }

    @Override
    public List<Long> motosDeLaGuia(long llegadaId) {
        return jdbc.query(
                "SELECT id_motocicleta FROM motocicleta WHERE id_llegada=? ORDER BY id_motocicleta",
                (rs, fila) -> rs.getLong(1),
                llegadaId);
    }

    @Override
    public void confirmar(long llegadaId, long almacenId, String usuario) {
        jdbc.update(
                "UPDATE llegada SET id_almacen_recepcion=? WHERE id_llegada=?",
                almacenId, llegadaId);
        jdbc.update("DELETE FROM borrador_motocicleta WHERE id_llegada=?", llegadaId);
        jdbc.update(
                "INSERT INTO registro_guia(id_llegada,terminado_en,terminado_por) " +
                "SELECT ?,CURRENT_TIMESTAMP,id_usuario FROM usuario WHERE nombre_usuario=? " +
                "ON CONFLICT(id_llegada) DO UPDATE " +
                "SET terminado_en=excluded.terminado_en,terminado_por=excluded.terminado_por",
                llegadaId, usuario);
        jdbc.update(
                "UPDATE llegada SET estado_registro='CONFIRMADA' WHERE id_llegada=?",
                llegadaId);
    }
}
