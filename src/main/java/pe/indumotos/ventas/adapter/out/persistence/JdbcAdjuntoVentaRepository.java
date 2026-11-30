package pe.indumotos.ventas.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Adjunto;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Archivo;
import pe.indumotos.ventas.application.port.out.AdjuntoVentaRepository;

/** Adaptador de salida: comprobantes adjuntos al registro de venta (V60). */
@Repository
public class JdbcAdjuntoVentaRepository implements AdjuntoVentaRepository {
    private final JdbcTemplate jdbc;

    public JdbcAdjuntoVentaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Adjunto> listar(long registroId) {
        return jdbc.query("SELECT id_adjunto, nombre, tipo, octet_length(contenido) FROM registro_venta_adjunto "
            + "WHERE id_registro=? ORDER BY id_adjunto",
            (rs, n) -> new Adjunto(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)), registroId);
    }

    @Override
    public Optional<Archivo> archivo(long registroId, long adjuntoId) {
        return jdbc.query("SELECT nombre, tipo, contenido FROM registro_venta_adjunto WHERE id_registro=? AND id_adjunto=?",
            (rs, n) -> new Archivo(rs.getString(1), rs.getString(2), rs.getBytes(3)), registroId, adjuntoId).stream().findFirst();
    }

    @Override
    public void bloquearRegistro(long registroId) {
        jdbc.queryForObject("SELECT id_registro FROM registro_venta_comercial WHERE id_registro=? FOR UPDATE", Long.class, registroId);
    }

    @Override
    public void eliminar(long registroId, long adjuntoId) {
        jdbc.update("DELETE FROM registro_venta_adjunto WHERE id_adjunto=? AND id_registro=?", adjuntoId, registroId);
    }

    @Override
    public void agregar(long registroId, Archivo archivo) {
        jdbc.update("INSERT INTO registro_venta_adjunto(id_registro, nombre, tipo, contenido) VALUES (?,?,?,?)",
            registroId, archivo.nombre(), archivo.tipo(), archivo.contenido());
    }
}
