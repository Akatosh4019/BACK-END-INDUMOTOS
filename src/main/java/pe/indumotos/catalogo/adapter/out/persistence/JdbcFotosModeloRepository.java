package pe.indumotos.catalogo.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase.Contenido;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase.Foto;
import pe.indumotos.catalogo.application.port.out.FotosModeloRepository;

@Repository
public class JdbcFotosModeloRepository implements FotosModeloRepository {
    private final JdbcTemplate jdbc;

    public JdbcFotosModeloRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Foto> listar(long idModelo) {
        return jdbc.query("SELECT id_foto,color,orden,mime,octet_length(contenido),subido_en " +
            "FROM catalogo_modelo_foto WHERE id_modelo=? ORDER BY orden,id_foto",
            (rs, n) -> new Foto(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getLong(5),
                rs.getObject(6, OffsetDateTime.class)), idModelo);
    }

    @Override
    public Optional<Contenido> contenido(long idModelo, long idFoto) {
        return jdbc.query("SELECT mime,contenido FROM catalogo_modelo_foto WHERE id_modelo=? AND id_foto=?",
            (rs, n) -> new Contenido(rs.getString(1), rs.getBytes(2)), idModelo, idFoto).stream().findFirst();
    }

    @Override
    public Optional<MarcaModelo> bloquearModelo(long idModelo) {
        return jdbc.query("SELECT marca,modelo FROM catalogo_modelo WHERE id_modelo=? FOR UPDATE",
            (rs, n) -> new MarcaModelo(rs.getString(1), rs.getString(2)), idModelo).stream().findFirst();
    }

    @Override
    public boolean colorDelModelo(String marca, String modelo, String color) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM catalogo_motocicleta WHERE lower(btrim(marca))=lower(btrim(?)) " +
            "AND lower(btrim(modelo))=lower(btrim(?)) AND lower(btrim(color))=lower(btrim(?)))",
            Boolean.class, marca, modelo, color));
    }

    @Override
    public int contar(long idModelo) {
        Integer actuales = jdbc.queryForObject("SELECT count(*) FROM catalogo_modelo_foto WHERE id_modelo=?",
            Integer.class, idModelo);
        return actuales == null ? 0 : actuales;
    }

    @Override
    public Long agregar(long idModelo, String color, String mime, byte[] contenido, String actor) {
        return jdbc.queryForObject("INSERT INTO catalogo_modelo_foto(id_modelo,color,orden,mime,contenido,subido_por) " +
            "SELECT ?,?,COALESCE((SELECT max(orden)+1 FROM catalogo_modelo_foto WHERE id_modelo=?),0),?,?," +
            "(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) RETURNING id_foto",
            Long.class, idModelo, color, idModelo, mime, contenido, actor);
    }

    @Override
    public int eliminar(long idModelo, long idFoto) {
        return jdbc.update("DELETE FROM catalogo_modelo_foto WHERE id_modelo=? AND id_foto=?", idModelo, idFoto);
    }

    @Override
    public void ordenar(long idModelo, long idFoto, int orden) {
        jdbc.update("UPDATE catalogo_modelo_foto SET orden=? WHERE id_modelo=? AND id_foto=?", orden, idModelo, idFoto);
    }
}
