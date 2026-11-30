package pe.indumotos.catalogo.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase.Datos;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase.Tipo;
import pe.indumotos.catalogo.application.port.out.TiposMotoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Repository
public class JdbcTiposMotoRepository implements TiposMotoRepository {
    private static final String SELECT = "SELECT t.id_tipo,t.nombre,t.icono,t.orden,t.activo," +
        "(SELECT count(*) FROM catalogo_modelo m WHERE m.id_tipo=t.id_tipo) FROM catalogo_tipo t ";
    private static final RowMapper<Tipo> TIPO = (rs, n) -> new Tipo(rs.getLong(1), rs.getString(2), rs.getString(3),
        rs.getInt(4), rs.getBoolean(5), rs.getLong(6));

    private final JdbcTemplate jdbc;

    public JdbcTiposMotoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public List<Tipo> listar(boolean incluirInactivos) {
        return jdbc.query(SELECT + (incluirInactivos ? "" : "WHERE t.activo ") + "ORDER BY t.orden,t.nombre", TIPO);
    }

    @Override
    public Optional<Tipo> buscar(long id) {
        return jdbc.query(SELECT + "WHERE t.id_tipo=?", TIPO, id).stream().findFirst();
    }

    @Override
    public long crear(Datos d) {
        try {
            Long id = jdbc.queryForObject("INSERT INTO catalogo_tipo(nombre,icono,orden,activo) " +
                "VALUES (?,?,?,?) RETURNING id_tipo", Long.class, d.nombre(), d.icono(), d.orden(), d.activo());
            return id == null ? 0 : id;
        } catch (DuplicateKeyException e) {
            throw ReglaNegocioException.conflicto("Ya existe un tipo con ese nombre");
        }
    }

    @Override
    public int actualizar(long id, Datos d) {
        try {
            return jdbc.update("UPDATE catalogo_tipo SET nombre=?,icono=?,orden=?,activo=?," +
                "actualizado_en=CURRENT_TIMESTAMP WHERE id_tipo=?", d.nombre(), d.icono(), d.orden(), d.activo(), id);
        } catch (DuplicateKeyException e) {
            throw ReglaNegocioException.conflicto("Ya existe un tipo con ese nombre");
        }
    }
}
