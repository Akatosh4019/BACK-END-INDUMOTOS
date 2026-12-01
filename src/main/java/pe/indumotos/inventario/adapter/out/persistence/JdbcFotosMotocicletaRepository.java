package pe.indumotos.inventario.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase.Contenido;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase.Foto;
import pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Repository
public class JdbcFotosMotocicletaRepository implements FotosMotocicletaRepository {
    private final JdbcTemplate jdbc;

    public JdbcFotosMotocicletaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existeMotocicleta(long motocicletaId, boolean bloquear) {
        return !jdbc.queryForList("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=?"
            + (bloquear ? " FOR UPDATE" : ""), Long.class, motocicletaId).isEmpty();
    }

    @Override
    public List<Foto> listar(long motocicletaId) {
        return jdbc.query("SELECT f.id_foto, f.mime, f.tamano, f.subida_en, u.nombre_completo FROM motocicleta_foto f "
                + "JOIN usuario u ON u.id_usuario=f.id_autor WHERE f.id_motocicleta=? AND f.eliminada_en IS NULL "
                + "ORDER BY f.id_foto",
            (rs, n) -> new Foto(rs.getLong(1), rs.getString(2), rs.getLong(3),
                rs.getObject(4, OffsetDateTime.class), rs.getString(5)), motocicletaId);
    }

    @Override
    public Optional<Contenido> contenido(long motocicletaId, long fotoId) {
        return jdbc.query("SELECT mime, contenido FROM motocicleta_foto WHERE id_motocicleta=? AND id_foto=? "
                + "AND eliminada_en IS NULL",
            (rs, n) -> new Contenido(rs.getString(1), rs.getBytes(2)), motocicletaId, fotoId).stream().findFirst();
    }

    @Override
    public boolean existeHuella(long motocicletaId, String sha256) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM motocicleta_foto "
            + "WHERE id_motocicleta=? AND sha256=? AND eliminada_en IS NULL)", Boolean.class, motocicletaId, sha256));
    }

    @Override
    public void guardar(long motocicletaId, String mime, byte[] bytes, String sha256, String actor) {
        jdbc.update("INSERT INTO motocicleta_foto(id_motocicleta, contenido, mime, tamano, sha256, id_autor) "
            + "VALUES (?,?,?,?,?,?)", motocicletaId, bytes, mime, bytes.length, sha256, usuarioActivo(actor));
    }

    @Override
    public boolean quitar(long motocicletaId, long fotoId, String actor) {
        return jdbc.update("UPDATE motocicleta_foto SET eliminada_en=CURRENT_TIMESTAMP, id_eliminador=? "
            + "WHERE id_motocicleta=? AND id_foto=? AND eliminada_en IS NULL", usuarioActivo(actor), motocicletaId, fotoId) == 1;
    }

    private long usuarioActivo(String actor) {
        return jdbc.queryForList("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'", Long.class, actor)
            .stream().findFirst().orElseThrow(() -> ReglaNegocioException.prohibido("Tu cuenta no está activa"));
    }
}
