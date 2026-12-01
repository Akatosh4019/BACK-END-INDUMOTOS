package pe.indumotos.llegadas.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pe.indumotos.llegadas.application.port.in.ExtraerBorradoresGuiaUseCase.Sugerencia;
import pe.indumotos.llegadas.application.port.out.LecturasGuiaRepository;

@Repository
public class JdbcLecturasGuiaRepository implements LecturasGuiaRepository {
    private final JdbcTemplate jdbc;

    public JdbcLecturasGuiaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public Optional<Integer> fotosAnalizadas(long llegadaId) {
        return jdbc.query(
                "SELECT fotos_analizadas FROM ocr_lectura_guia WHERE id_llegada=?",
                (rs, n) -> rs.getInt(1),
                llegadaId).stream().findFirst();
    }

    @Override
    public List<Sugerencia> sugerencias(long llegadaId) {
        return jdbc.query(
                "SELECT pagina,marca,modelo,color,chasis_completo,numero_motor,dua,item_dua " +
                "FROM ocr_sugerencia_guia WHERE id_llegada=? ORDER BY posicion",
                (rs, n) -> new Sugerencia(
                        rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8)),
                llegadaId);
    }

    @Override
    public void guardar(long llegadaId, int fotosAnalizadas, List<Sugerencia> sugerencias) {
        jdbc.update(
                "INSERT INTO ocr_lectura_guia(id_llegada,fotos_analizadas) VALUES (?,?)",
                llegadaId, fotosAnalizadas);
        for (int i = 0; i < sugerencias.size(); i++) {
            var s = sugerencias.get(i);
            jdbc.update(
                    "INSERT INTO ocr_sugerencia_guia" +
                    "(id_llegada,posicion,pagina,marca,modelo,color," +
                    "chasis_completo,numero_motor,dua,item_dua) VALUES (?,?,?,?,?,?,?,?,?,?)",
                    llegadaId, i + 1, s.pagina(), s.marca(), s.modelo(), s.color(),
                    s.chasisCompleto(), s.numeroMotor(), s.dua(), s.itemDua());
        }
    }
}
