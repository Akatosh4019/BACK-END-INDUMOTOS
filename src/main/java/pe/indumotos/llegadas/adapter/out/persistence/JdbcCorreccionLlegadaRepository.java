package pe.indumotos.llegadas.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.EnPapelera;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.Evento;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.RetiroHistorico;
import pe.indumotos.llegadas.application.port.out.CorreccionLlegadaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Repository
public class JdbcCorreccionLlegadaRepository implements CorreccionLlegadaRepository {
    private final JdbcTemplate jdbc;

    public JdbcCorreccionLlegadaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public String bloquearPendiente(long id) {
        return jdbc.query(
                "SELECT numero_guia FROM llegada WHERE id_llegada=? " +
                "AND visible_en_listado AND eliminado_en IS NULL " +
                "AND estado_registro='PENDIENTE' FOR UPDATE",
                rs -> rs.next() ? rs.getString(1) : null,
                id);
    }

    @Override
    public boolean tieneDependencias(long id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT " +
                "EXISTS(SELECT 1 FROM motocicleta WHERE id_llegada=?) OR " +
                "EXISTS(SELECT 1 FROM borrador_motocicleta WHERE id_llegada=?)",
                Boolean.class,
                id, id));
    }

    @Override
    public int retirar(long id, String motivo, String usuario) {
        return jdbc.update(
                "UPDATE llegada SET visible_en_listado=false, eliminado_en=CURRENT_TIMESTAMP, " +
                "eliminado_por=(SELECT id_usuario FROM usuario " +
                "WHERE nombre_usuario=?), motivo_eliminacion=? " +
                "WHERE id_llegada=? AND eliminado_en IS NULL",
                usuario, motivo, id);
    }

    @Override
    public GuiaRetirada bloquear(long id) {
        return jdbc.query(
                "SELECT numero_guia, eliminado_en FROM llegada WHERE id_llegada=? FOR UPDATE",
                rs -> rs.next()
                        ? new GuiaRetirada(rs.getString(1), rs.getObject(2, OffsetDateTime.class))
                        : null,
                id);
    }

    @Override
    public int restaurar(long id, String numeroGuia) {
        try {
            return jdbc.update(
                    "UPDATE llegada SET visible_en_listado=true, eliminado_en=NULL, " +
                    "eliminado_por=NULL, motivo_eliminacion=NULL WHERE id_llegada=? " +
                    "AND NOT EXISTS (SELECT 1 FROM llegada otra WHERE otra.id_llegada<>? " +
                    "AND otra.visible_en_listado " +
                    "AND upper(btrim(otra.numero_guia))=upper(btrim(?)))",
                    id, id, numeroGuia);
        } catch (DuplicateKeyException ex) {
            throw ReglaNegocioException.conflicto("Ya existe una guía activa con ese número.");
        }
    }

    @Override
    public void quitarFotos(long id) {
        jdbc.update("DELETE FROM ocr_lectura_guia WHERE id_llegada=?", id);
        jdbc.update("DELETE FROM llegada_guia_imagen WHERE id_llegada=?", id);
    }

    @Override
    public void agregarFoto(long id, int orden, String nombreArchivo, String tipoMime,
            byte[] contenido) {
        jdbc.update(
                "INSERT INTO llegada_guia_imagen(id_llegada,orden,nombre_archivo,tipo_mime," +
                "tamano,contenido) " +
                "VALUES (?,?,?,?,?,?)",
                id, orden, nombreArchivo, tipoMime, contenido.length, contenido);
    }

    @Override
    public List<EnPapelera> papelera() {
        return jdbc.query(
                "SELECT l.id_llegada,l.numero_guia,l.eliminado_en,u.nombre_usuario," +
                "l.motivo_eliminacion " +
                "FROM llegada l LEFT JOIN usuario u ON u.id_usuario=l.eliminado_por " +
                "WHERE l.eliminado_en IS NOT NULL " +
                "AND l.eliminado_en > CURRENT_TIMESTAMP - INTERVAL '30 days' " +
                "ORDER BY l.eliminado_en DESC",
                (rs, row) -> {
                    OffsetDateTime fecha = rs.getObject(3, OffsetDateTime.class);
                    return new EnPapelera(rs.getLong(1), rs.getString(2), fecha,
                            rs.getString(4), rs.getString(5), fecha.plusDays(30));
                });
    }

    @Override
    public List<Evento> historial(long id) {
        return jdbc.query(
                "SELECT e.accion,u.nombre_usuario,e.ocurrido_en,e.motivo FROM llegada_evento e " +
                "LEFT JOIN usuario u ON u.id_usuario=e.usuario_id WHERE e.id_llegada=? " +
                "ORDER BY e.ocurrido_en DESC,e.id_evento DESC",
                (rs, row) -> new Evento(
                        rs.getString(1), rs.getString(2), rs.getObject(3, OffsetDateTime.class),
                        rs.getString(4)),
                id);
    }

    @Override
    public List<RetiroHistorico> retiros(int limite, int desde) {
        return jdbc.query(
                "SELECT e.id_llegada,e.numero_guia,u.nombre_usuario,e.ocurrido_en,e.motivo " +
                "FROM llegada_evento e LEFT JOIN usuario u ON u.id_usuario=e.usuario_id " +
                "WHERE e.accion='RETIRADA' ORDER BY e.ocurrido_en DESC,e.id_evento DESC " +
                "LIMIT ? OFFSET ?",
                (rs, row) -> new RetiroHistorico(
                        rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getObject(4, OffsetDateTime.class), rs.getString(5)),
                limite, desde);
    }

    @Override
    public List<GuiaVencida> bloquearVencidasConFotos() {
        return jdbc.query(
                "SELECT l.id_llegada,l.numero_guia FROM llegada l " +
                "WHERE l.eliminado_en <= CURRENT_TIMESTAMP - INTERVAL '30 days' " +
                "AND EXISTS(SELECT 1 FROM llegada_guia_imagen i " +
                "WHERE i.id_llegada=l.id_llegada) FOR UPDATE OF l",
                (rs, row) -> new GuiaVencida(rs.getLong(1), rs.getString(2)));
    }

    @Override
    public void registrarEvento(long id, String numeroGuia, String accion, String usuario,
            String motivo) {
        jdbc.update(
                "INSERT INTO llegada_evento(id_llegada,accion,usuario_id,motivo,numero_guia) " +
                "VALUES (?,?,(SELECT id_usuario FROM usuario WHERE nombre_usuario=?),?,?)",
                id, accion, usuario, motivo, numeroGuia);
    }
}
