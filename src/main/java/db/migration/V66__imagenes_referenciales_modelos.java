package db.migration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.sql.PreparedStatement;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/** Ilustraciones referenciales transparentes, por modelo y color; conserva las fotos existentes. */
public class V66__imagenes_referenciales_modelos extends BaseJavaMigration {
    private record Referencia(String marca, String modelo, String color, String archivo) {}

    @Override
    public void migrate(Context context) throws Exception {
        Referencia[] referencias;
        try (InputStream in = recurso("indice.json")) {
            referencias = new ObjectMapper().readValue(in, Referencia[].class);
        }
        String sql = "INSERT INTO catalogo_modelo_foto(id_modelo,color,orden,mime,contenido) "
            + "SELECT c.id_modelo,?,0,'image/png',? FROM catalogo_modelo c "
            + "WHERE lower(btrim(c.marca))=lower(btrim(?)) AND lower(btrim(c.modelo))=lower(btrim(?)) "
            + "AND NOT EXISTS(SELECT 1 FROM catalogo_modelo_foto f WHERE f.id_modelo=c.id_modelo "
            + "AND (f.color IS NULL OR lower(btrim(f.color))=lower(btrim(?)))) "
            + "AND c.imagen_contenido IS NULL "
            + "AND (SELECT count(*) FROM catalogo_modelo_foto f WHERE f.id_modelo=c.id_modelo)<6";
        try (PreparedStatement insertar = context.getConnection().prepareStatement(sql)) {
            for (Referencia r : referencias) {
                if (!r.archivo().matches("[a-z0-9-]+\\.png")) throw new IllegalStateException("Archivo inválido");
                byte[] bytes;
                try (InputStream in = recurso(r.archivo())) { bytes = in.readAllBytes(); }
                insertar.setString(1,r.color());
                insertar.setBytes(2,bytes);
                insertar.setString(3,r.marca());
                insertar.setString(4,r.modelo());
                insertar.setString(5,r.color());
                insertar.executeUpdate();
            }
        }
    }

    private static InputStream recurso(String archivo) {
        InputStream in = V66__imagenes_referenciales_modelos.class.getClassLoader()
            .getResourceAsStream("catalogo/fotos/referenciales-50/"+archivo);
        if (in == null) throw new IllegalStateException("Falta imagen referencial: "+archivo);
        return in;
    }
}
