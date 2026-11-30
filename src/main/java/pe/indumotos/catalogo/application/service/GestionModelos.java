package pe.indumotos.catalogo.application.service;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.catalogo.domain.FichaTecnica;

/** Detalle administrable de un modelo: ficha técnica, colores con su muestra y fotos de la galería. */
@Service
public class GestionModelos {
    public record Color(long id, String nombre, String colorHex, boolean activo) {}
    public record Detalle(long id, String marca, String modelo, String descripcion, boolean activo,
        boolean tienePortada, String tipoNombre, FichaTecnica ficha, List<Color> colores,
        List<FotosModelo.Foto> fotos) {}

    private final JdbcTemplate jdbc;
    private final FotosModelo fotos;

    public GestionModelos(JdbcTemplate jdbc, FotosModelo fotos) {
        this.jdbc = jdbc;
        this.fotos = fotos;
    }

    public Detalle detalle(long id) {
        var detalle = jdbc.query("SELECT m.id_modelo,m.marca,m.modelo,m.descripcion,m.activo," +
            "m.imagen_contenido IS NOT NULL,t.nombre,m.motorizacion,m.id_tipo,m.cilindrada_cc," +
            "m.rendimiento_km_gal,m.potencia_hp,m.potencia_w,m.autonomia_km,m.bateria,m.tiempo_carga_h," +
            "m.transmision,m.freno_delantero,m.freno_trasero,m.garantia,m.destacado,m.orden " +
            "FROM catalogo_modelo m LEFT JOIN catalogo_tipo t ON t.id_tipo=m.id_tipo WHERE m.id_modelo=?",
            (rs, n) -> new Detalle(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getBoolean(5), rs.getBoolean(6), rs.getString(7),
                new FichaTecnica(rs.getString(8), rs.getObject(9, Long.class), rs.getObject(10, Integer.class),
                    rs.getBigDecimal(11), rs.getBigDecimal(12), rs.getObject(13, Integer.class),
                    rs.getObject(14, Integer.class), rs.getString(15), rs.getBigDecimal(16),
                    rs.getString(17), rs.getString(18), rs.getString(19), rs.getString(20),
                    rs.getBoolean(21), rs.getInt(22)),
                List.of(), List.of()), id);
        if (detalle.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Modelo no encontrado");
        var d = detalle.getFirst();
        return new Detalle(d.id(), d.marca(), d.modelo(), d.descripcion(), d.activo(), d.tienePortada(),
            d.tipoNombre(), d.ficha(), colores(d.marca(), d.modelo()), fotos.listar(id));
    }

    @Transactional
    public Detalle actualizarFicha(long id, FichaTecnica ficha, String actor) {
        if (ficha == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica la ficha técnica");
        var f = ficha.normalizada();
        if (f.idTipo() != null && !Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM catalogo_tipo WHERE id_tipo=? AND activo)", Boolean.class, f.idTipo())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige un tipo de moto activo");
        jdbc.queryForObject("SELECT set_config('indumotos.actor', ?, true)", String.class, actor);
        int cambios = jdbc.update("UPDATE catalogo_modelo SET motorizacion=?,id_tipo=?,cilindrada_cc=?," +
            "rendimiento_km_gal=?,potencia_hp=?,potencia_w=?,autonomia_km=?,bateria=?,tiempo_carga_h=?," +
            "transmision=?,freno_delantero=?,freno_trasero=?,garantia=?,destacado=?,orden=?," +
            "actualizado_en=CURRENT_TIMESTAMP WHERE id_modelo=?",
            f.motorizacion(), f.idTipo(), f.cilindradaCc(), f.rendimientoKmGal(), f.potenciaHp(),
            f.potenciaW(), f.autonomiaKm(), f.bateria(), f.tiempoCargaH(), f.transmision(),
            f.frenoDelantero(), f.frenoTrasero(), f.garantia(), f.destacado(), f.orden(), id);
        if (cambios == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Modelo no encontrado");
        return detalle(id);
    }

    /** Guarda la muestra de color (#RRGGBB) de un color existente del modelo; vacío la quita. */
    @Transactional
    public Detalle actualizarColor(long id, String color, String colorHex) {
        String hex = normalizarHex(colorHex);
        if (color == null || color.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el color");
        int cambios = jdbc.update("UPDATE catalogo_motocicleta c SET color_hex=? FROM catalogo_modelo m " +
            "WHERE m.id_modelo=? AND lower(btrim(c.marca))=lower(btrim(m.marca)) " +
            "AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) AND lower(btrim(c.color))=lower(btrim(?))",
            hex, id, color.trim());
        if (cambios == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ese color no pertenece al modelo");
        return detalle(id);
    }

    static String normalizarHex(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String hex = valor.trim().toUpperCase(Locale.ROOT);
        if (!hex.startsWith("#")) hex = "#" + hex;
        if (!hex.matches("#[0-9A-F]{6}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El color debe tener el formato #RRGGBB");
        return hex;
    }

    private List<Color> colores(String marca, String modelo) {
        return jdbc.query("SELECT id_catalogo,color,color_hex,activo FROM catalogo_motocicleta " +
            "WHERE lower(btrim(marca))=lower(btrim(?)) AND lower(btrim(modelo))=lower(btrim(?)) ORDER BY color",
            (rs, n) -> new Color(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4)), marca, modelo);
    }
}
