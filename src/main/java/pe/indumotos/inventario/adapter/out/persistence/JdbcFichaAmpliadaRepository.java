package pe.indumotos.inventario.adapter.out.persistence;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase.Ficha;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Repository
public class JdbcFichaAmpliadaRepository implements FichaAmpliadaRepository {
    private final JdbcTemplate jdbc;

    public JdbcFichaAmpliadaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existeMotocicleta(long motocicletaId, boolean bloquear) {
        return !jdbc.queryForList("SELECT id_motocicleta FROM motocicleta WHERE id_motocicleta=?"
            + (bloquear ? " FOR UPDATE" : ""), Long.class, motocicletaId).isEmpty();
    }

    @Override
    public Optional<Ficha> buscar(long motocicletaId) {
        return jdbc.query("SELECT f.anio, f.cilindrada, f.transmision, f.combustible, f.descripcion, f.version, "
                + "u.nombre_completo, f.actualizada_en FROM motocicleta_ficha f "
                + "JOIN usuario u ON u.id_usuario=f.id_editor WHERE f.id_motocicleta=?",
            (rs, n) -> new Ficha(new FichaAmpliada(rs.getObject(1, Integer.class), rs.getObject(2, Integer.class),
                rs.getString(3), rs.getString(4), rs.getString(5), rs.getLong(6)),
                rs.getString(7), rs.getObject(8, OffsetDateTime.class)), motocicletaId).stream().findFirst();
    }

    @Override
    public void guardar(long motocicletaId, FichaAmpliada d, String actor) {
        Long editor = jdbc.queryForList("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND estado='ACTIVO'",
            Long.class, actor).stream().findFirst()
            .orElseThrow(() -> ReglaNegocioException.prohibido("Tu cuenta no está activa"));
        jdbc.update("INSERT INTO motocicleta_ficha(id_motocicleta, anio, cilindrada, transmision, combustible, descripcion, "
                + "version, id_editor, actualizada_en) VALUES (?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP) "
                + "ON CONFLICT (id_motocicleta) DO UPDATE SET anio=EXCLUDED.anio, cilindrada=EXCLUDED.cilindrada, "
                + "transmision=EXCLUDED.transmision, combustible=EXCLUDED.combustible, descripcion=EXCLUDED.descripcion, "
                + "version=EXCLUDED.version, id_editor=EXCLUDED.id_editor, actualizada_en=EXCLUDED.actualizada_en",
            motocicletaId, d.anio(), d.cilindrada(), d.transmision(), d.combustible(), d.descripcion(), d.version(), editor);
        jdbc.update("INSERT INTO motocicleta_ficha_evento(id_motocicleta, datos, id_actor) "
                + "SELECT id_motocicleta, to_jsonb(f) - 'id_editor', ? FROM motocicleta_ficha f WHERE id_motocicleta=?",
            editor, motocicletaId);
    }
}
