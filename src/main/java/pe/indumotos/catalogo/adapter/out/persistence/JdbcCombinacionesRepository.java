package pe.indumotos.catalogo.adapter.out.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;
import pe.indumotos.catalogo.application.port.in.CatalogoMotocicletasUseCase.Opcion;
import pe.indumotos.catalogo.application.port.in.ReferenciasMotocicletasUseCase.Referencias;
import pe.indumotos.catalogo.application.port.out.CombinacionesRepository;

@Repository
public class JdbcCombinacionesRepository implements CombinacionesRepository {
    private final JdbcTemplate jdbc;
    private final Referencias empresa;

    public JdbcCombinacionesRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        try (var archivo = new ClassPathResource("catalogo/referencias_empresa.json").getInputStream()) {
            empresa = new ObjectMapper().readValue(archivo, Referencias.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("No se pudieron leer las referencias del catálogo", e);
        }
    }

    @Override
    public List<Opcion> listarDeModelosActivos() {
        // Solo modelos activos (se desactiva por modelo); "activo" es el estado propio de cada color.
        return jdbc.query("SELECT c.id_catalogo,c.marca,c.modelo,c.color,c.activo " +
            "FROM catalogo_motocicleta c LEFT JOIN catalogo_modelo m " +
            "ON lower(btrim(m.marca))=lower(btrim(c.marca)) AND lower(btrim(m.modelo))=lower(btrim(c.modelo)) " +
            "WHERE COALESCE(m.activo,true) ORDER BY c.marca,c.modelo,c.color",
            (rs,n) -> new Opcion(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)));
    }

    @Override
    public Optional<Long> agregar(String marca, String modelo, String color, String usuario) {
        return jdbc.query("INSERT INTO catalogo_motocicleta(marca,modelo,color,id_creador) " +
            "SELECT ?,?,?,id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO' " +
            "ON CONFLICT DO NOTHING RETURNING id_catalogo",
            (rs,n) -> rs.getLong(1), marca, modelo, color, usuario).stream().findFirst();
    }

    @Override
    public void asegurarModelo(String marca, String modelo) {
        jdbc.update("INSERT INTO catalogo_modelo(marca,modelo) VALUES (?,?) ON CONFLICT DO NOTHING", marca, modelo);
    }

    @Override
    public Optional<Opcion> cambiarEstado(long id, boolean activo, String usuario) {
        return jdbc.query("UPDATE catalogo_motocicleta SET activo=?, actualizado_en=CURRENT_TIMESTAMP, " +
            "id_actualizador=(SELECT id_usuario FROM usuario WHERE nombre_usuario=?) WHERE id_catalogo=? " +
            "RETURNING id_catalogo,marca,modelo,color,activo",
            (rs,n) -> new Opcion(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),
            activo, usuario, id).stream().findFirst();
    }

    @Override
    public Referencias referenciasEmpresa() {
        return empresa;
    }

    @Override
    public void enUso(Consumer<String[]> combinacion) {
        // Los ejemplos demo siguen consultables por chasis, pero no contaminan las sugerencias de trabajo.
        jdbc.query("SELECT c.marca,c.modelo,c.color FROM catalogo_motocicleta c WHERE c.activo AND lower(c.marca)<>'demo' " +
            "AND NOT EXISTS (SELECT 1 FROM motocicleta m WHERE m.chasis_completo LIKE 'IND-DEMO-%' AND lower(m.marca)=lower(c.marca) AND lower(m.modelo)=lower(c.modelo) AND lower(m.color)=lower(c.color)) " +
            "UNION SELECT marca,modelo,color FROM motocicleta WHERE chasis_completo NOT LIKE 'IND-DEMO-%'",
            (RowCallbackHandler) rs -> combinacion.accept(new String[]{rs.getString(1), rs.getString(2), rs.getString(3)}));
    }
}
