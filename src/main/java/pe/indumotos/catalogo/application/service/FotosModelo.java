package pe.indumotos.catalogo.application.service;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.catalogo.domain.ValidadorImagen;

/** Galería de fotos de un modelo: hasta {@value #MAXIMO} fotos, opcionalmente asociadas a un color. */
@Service
public class FotosModelo {
    public static final int MAXIMO = 6;
    public record Foto(long id, String color, int orden, String mime, long tamano, OffsetDateTime subidoEn) {}
    public record Contenido(String mime, byte[] bytes) {}

    private final JdbcTemplate jdbc;

    public FotosModelo(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Foto> listar(long idModelo) {
        return jdbc.query("SELECT id_foto,color,orden,mime,octet_length(contenido),subido_en " +
            "FROM catalogo_modelo_foto WHERE id_modelo=? ORDER BY orden,id_foto",
            (rs, n) -> new Foto(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getLong(5),
                rs.getObject(6, OffsetDateTime.class)), idModelo);
    }

    public Contenido contenido(long idModelo, long idFoto) {
        var lista = jdbc.query("SELECT mime,contenido FROM catalogo_modelo_foto WHERE id_modelo=? AND id_foto=?",
            (rs, n) -> new Contenido(rs.getString(1), rs.getBytes(2)), idModelo, idFoto);
        if (lista.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Foto no encontrada");
        return lista.getFirst();
    }

    @Transactional
    public Foto agregar(long idModelo, String color, String mime, byte[] contenido, String actor) {
        ValidadorImagen.validar(mime, contenido == null ? 0 : contenido.length, contenido);
        var modelo = jdbc.query("SELECT marca,modelo FROM catalogo_modelo WHERE id_modelo=? FOR UPDATE",
            (rs, n) -> new String[]{rs.getString(1), rs.getString(2)}, idModelo);
        if (modelo.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Modelo no encontrado");
        String colorLimpio = color == null || color.isBlank() ? null : color.trim();
        if (colorLimpio != null && !Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM catalogo_motocicleta WHERE lower(btrim(marca))=lower(btrim(?)) " +
            "AND lower(btrim(modelo))=lower(btrim(?)) AND lower(btrim(color))=lower(btrim(?)))",
            Boolean.class, modelo.getFirst()[0], modelo.getFirst()[1], colorLimpio)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ese color no pertenece al modelo");
        Integer actuales = jdbc.queryForObject("SELECT count(*) FROM catalogo_modelo_foto WHERE id_modelo=?",
            Integer.class, idModelo);
        if (actuales != null && actuales >= MAXIMO)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un modelo admite como máximo " + MAXIMO + " fotos");
        Long id = jdbc.queryForObject("INSERT INTO catalogo_modelo_foto(id_modelo,color,orden,mime,contenido,subido_por) " +
            "SELECT ?,?,COALESCE((SELECT max(orden)+1 FROM catalogo_modelo_foto WHERE id_modelo=?),0),?,?," +
            "(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) RETURNING id_foto",
            Long.class, idModelo, colorLimpio, idModelo, mime, contenido, actor);
        return listar(idModelo).stream().filter(f -> id != null && f.id() == id).findFirst().orElseThrow();
    }

    @Transactional
    public void eliminar(long idModelo, long idFoto) {
        if (jdbc.update("DELETE FROM catalogo_modelo_foto WHERE id_modelo=? AND id_foto=?", idModelo, idFoto) == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Foto no encontrada");
    }

    /** Recibe los ids en el orden deseado; deben ser exactamente las fotos del modelo. */
    @Transactional
    public List<Foto> reordenar(long idModelo, List<Long> ids) {
        var actuales = listar(idModelo).stream().map(Foto::id).sorted().toList();
        if (ids == null || ids.stream().distinct().count() != ids.size()
            || !ids.stream().sorted().toList().equals(actuales))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envía todas las fotos del modelo una sola vez");
        for (int i = 0; i < ids.size(); i++)
            jdbc.update("UPDATE catalogo_modelo_foto SET orden=? WHERE id_modelo=? AND id_foto=?", i, idModelo, ids.get(i));
        return listar(idModelo);
    }
}
