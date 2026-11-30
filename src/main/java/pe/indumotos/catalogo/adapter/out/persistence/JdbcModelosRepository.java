package pe.indumotos.catalogo.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Color;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Imagen;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Modelo;
import pe.indumotos.catalogo.application.port.out.ModelosRepository;
import pe.indumotos.catalogo.domain.FichaTecnica;

@Repository
public class JdbcModelosRepository implements ModelosRepository {
    private final JdbcTemplate jdbc;

    public JdbcModelosRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Modelo> listar() {
        return jdbc.query("SELECT m.id_modelo,m.marca,m.modelo,m.descripcion,m.activo," +
            "m.imagen_contenido IS NOT NULL AS tiene_imagen," +
            "array_agg(DISTINCT c.color ORDER BY c.color) AS colores," +
            "m.motorizacion,m.id_tipo,t.nombre,m.destacado," +
            "(SELECT count(*) FROM catalogo_modelo_foto f WHERE f.id_modelo=m.id_modelo) AS fotos " +
            "FROM catalogo_modelo m JOIN catalogo_motocicleta c " +
            "ON lower(btrim(c.marca))=lower(btrim(m.marca)) " +
            "AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) " +
            "LEFT JOIN catalogo_tipo t ON t.id_tipo=m.id_tipo " +
            "GROUP BY m.id_modelo,t.nombre ORDER BY m.marca,m.modelo",
            (rs,n) -> new Modelo(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),
                rs.getBoolean(5),rs.getBoolean(6),(String[]) rs.getArray(7).getArray(),
                rs.getString(8),rs.getObject(9,Long.class),rs.getString(10),rs.getBoolean(11),rs.getInt(12)));
    }

    @Override
    public Optional<Cabecera> cabecera(long id) {
        return jdbc.query("SELECT m.id_modelo,m.marca,m.modelo,m.descripcion,m.activo," +
            "m.imagen_contenido IS NOT NULL,t.nombre,m.motorizacion,m.id_tipo,m.cilindrada_cc," +
            "m.rendimiento_km_gal,m.potencia_hp,m.potencia_w,m.autonomia_km,m.bateria,m.tiempo_carga_h," +
            "m.transmision,m.freno_delantero,m.freno_trasero,m.garantia,m.destacado,m.orden " +
            "FROM catalogo_modelo m LEFT JOIN catalogo_tipo t ON t.id_tipo=m.id_tipo WHERE m.id_modelo=?",
            (rs, n) -> new Cabecera(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getBoolean(5), rs.getBoolean(6), rs.getString(7),
                new FichaTecnica(rs.getString(8), rs.getObject(9, Long.class), rs.getObject(10, Integer.class),
                    rs.getBigDecimal(11), rs.getBigDecimal(12), rs.getObject(13, Integer.class),
                    rs.getObject(14, Integer.class), rs.getString(15), rs.getBigDecimal(16),
                    rs.getString(17), rs.getString(18), rs.getString(19), rs.getString(20),
                    rs.getBoolean(21), rs.getInt(22))), id).stream().findFirst();
    }

    @Override
    public List<Color> colores(String marca, String modelo) {
        return jdbc.query("SELECT id_catalogo,color,color_hex,activo FROM catalogo_motocicleta " +
            "WHERE lower(btrim(marca))=lower(btrim(?)) AND lower(btrim(modelo))=lower(btrim(?)) ORDER BY color",
            (rs, n) -> new Color(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBoolean(4)), marca, modelo);
    }

    @Override
    public Optional<Imagen> portada(long id) {
        return jdbc.query("SELECT imagen_mime,imagen_contenido FROM catalogo_modelo WHERE id_modelo=?",
            (rs,n) -> new Imagen(rs.getString(1), rs.getBytes(2)), id).stream().findFirst();
    }

    @Override
    public int actualizar(long id, String descripcion, boolean activo, boolean quitarImagen, String mime, byte[] contenido) {
        return jdbc.update("UPDATE catalogo_modelo SET descripcion=?,activo=?," +
            "imagen_mime=CASE WHEN ? THEN NULL WHEN ? IS NOT NULL THEN ? ELSE imagen_mime END," +
            "imagen_contenido=CASE WHEN ? THEN NULL WHEN ? IS NOT NULL THEN ? ELSE imagen_contenido END," +
            "actualizado_en=CURRENT_TIMESTAMP WHERE id_modelo=?", descripcion, activo,
            quitarImagen, contenido, mime, quitarImagen, contenido, contenido, id);
    }

    @Override
    public boolean tipoActivo(long idTipo) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM catalogo_tipo WHERE id_tipo=? AND activo)", Boolean.class, idTipo));
    }

    @Override
    public int actualizarFicha(long id, FichaTecnica f) {
        return jdbc.update("UPDATE catalogo_modelo SET motorizacion=?,id_tipo=?,cilindrada_cc=?," +
            "rendimiento_km_gal=?,potencia_hp=?,potencia_w=?,autonomia_km=?,bateria=?,tiempo_carga_h=?," +
            "transmision=?,freno_delantero=?,freno_trasero=?,garantia=?,destacado=?,orden=?," +
            "actualizado_en=CURRENT_TIMESTAMP WHERE id_modelo=?",
            f.motorizacion(), f.idTipo(), f.cilindradaCc(), f.rendimientoKmGal(), f.potenciaHp(),
            f.potenciaW(), f.autonomiaKm(), f.bateria(), f.tiempoCargaH(), f.transmision(),
            f.frenoDelantero(), f.frenoTrasero(), f.garantia(), f.destacado(), f.orden(), id);
    }

    @Override
    public int actualizarColor(long id, String color, String colorHex) {
        return jdbc.update("UPDATE catalogo_motocicleta c SET color_hex=? FROM catalogo_modelo m " +
            "WHERE m.id_modelo=? AND lower(btrim(c.marca))=lower(btrim(m.marca)) " +
            "AND lower(btrim(c.modelo))=lower(btrim(m.modelo)) AND lower(btrim(c.color))=lower(btrim(?))",
            colorHex, id, color);
    }
}
