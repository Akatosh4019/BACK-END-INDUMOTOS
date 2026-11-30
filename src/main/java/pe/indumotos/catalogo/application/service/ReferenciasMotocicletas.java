package pe.indumotos.catalogo.application.service;

import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Sugerencias transcritas de las hojas de la empresa. No representan existencias ni relaciones entre marcas y modelos. */
@Service
public class ReferenciasMotocicletas {
    public record Referencias(List<String> marcas, List<String> modelos, List<String> colores) {}
    private final JdbcTemplate jdbc;
    private final Referencias base;
    public ReferenciasMotocicletas(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        try (var archivo = new ClassPathResource("catalogo/referencias_empresa.json").getInputStream()) {
            base = new ObjectMapper().readValue(archivo, Referencias.class);
        } catch (java.io.IOException e) { throw new IllegalStateException("No se pudieron leer las referencias del catálogo", e); }
    }
    public Referencias listar() {
        var marcas = conjunto(base.marcas()); var modelos = conjunto(base.modelos()); var colores = conjunto(base.colores());
        // Los ejemplos demo siguen consultables por chasis, pero no contaminan las sugerencias de trabajo.
        jdbc.query("SELECT c.marca,c.modelo,c.color FROM catalogo_motocicleta c WHERE c.activo AND lower(c.marca)<>'demo' " +
            "AND NOT EXISTS (SELECT 1 FROM motocicleta m WHERE m.chasis_completo LIKE 'IND-DEMO-%' AND lower(m.marca)=lower(c.marca) AND lower(m.modelo)=lower(c.modelo) AND lower(m.color)=lower(c.color)) " +
            "UNION SELECT marca,modelo,color FROM motocicleta WHERE chasis_completo NOT LIKE 'IND-DEMO-%'",
            (org.springframework.jdbc.core.RowCallbackHandler) rs -> { marcas.add(rs.getString(1)); modelos.add(rs.getString(2)); colores.add(rs.getString(3)); });
        return new Referencias(List.copyOf(marcas),List.copyOf(modelos),List.copyOf(colores));
    }
    private static TreeSet<String> conjunto(List<String> valores) {
        var conjunto = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER); conjunto.addAll(valores); return conjunto;
    }
}
