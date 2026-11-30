package db.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.sql.PreparedStatement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * Carga una sola vez las fotos del catálogo facilitado por la empresa en la galería de cada modelo
 * (catalogo_modelo_foto), con su color. Los modelos los creó V52.
 *
 * <p>Las fotos van en src/main/resources/catalogo/fotos (PNG con fondo transparente, ~130 KB cada una) y el índice
 * indica marca, modelo, color y archivo. Desde aquí Administración las gestiona como cualquier foto del catálogo:
 * Ventas y la Vitrina las leen de la galería. Si el modelo ya tiene una foto de ese color, no se duplica.</p>
 */
public class V63__fotos_catalogo_empresa extends BaseJavaMigration {
    private record Referencia(String marca, String modelo, String color, String archivo) {}

    @Override
    public void migrate(Context context) throws Exception {
        Referencia[] indice;
        try (InputStream in = recurso("indice.json")) {
            indice = new ObjectMapper().readValue(in, Referencia[].class);
        }
        String sql = "INSERT INTO catalogo_modelo_foto(id_modelo, color, orden, mime, contenido) "
            + "SELECT c.id_modelo, ?, 0, 'image/png', ? FROM catalogo_modelo c "
            + "WHERE lower(btrim(c.marca))=lower(btrim(?)) AND lower(btrim(c.modelo))=lower(btrim(?)) "
            + "AND NOT EXISTS (SELECT 1 FROM catalogo_modelo_foto f WHERE f.id_modelo=c.id_modelo "
            + "AND lower(btrim(f.color))=lower(btrim(?))) "
            + "AND (SELECT count(*) FROM catalogo_modelo_foto f WHERE f.id_modelo=c.id_modelo) < 6";
        try (PreparedStatement insertar = context.getConnection().prepareStatement(sql)) {
            for (Referencia r : indice) {
                if (!r.archivo().matches("moto-[0-9]{2}\\.png")) throw new IllegalStateException("Archivo no válido: " + r.archivo());
                byte[] foto;
                try (InputStream in = recurso(r.archivo())) { foto = in.readAllBytes(); }
                insertar.setString(1, r.color());
                insertar.setBytes(2, foto);
                insertar.setString(3, r.marca());
                insertar.setString(4, r.modelo());
                insertar.setString(5, r.color());
                insertar.executeUpdate();
            }
        }
    }

    private static InputStream recurso(String archivo) {
        InputStream in = V63__fotos_catalogo_empresa.class.getClassLoader().getResourceAsStream("catalogo/fotos/" + archivo);
        if (in == null) throw new IllegalStateException("Falta la foto del catálogo: " + archivo);
        return in;
    }
}
