package pe.indumotos.solicitudes.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class GestionarEnviosTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final UbicacionRepository ubicaciones = mock(UbicacionRepository.class);
    private final GestionarEnvios servicio = new GestionarEnvios(new pe.indumotos.solicitudes.adapter.out.persistence.JdbcEnvioRepository(jdbc),ubicaciones);

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void soloElSolicitanteOAdminPuedeConfirmarRecepcion() {
        when(jdbc.query(anyString(), (RowMapper) org.mockito.ArgumentMatchers.any(RowMapper.class),
            eq(12L))).thenReturn(List.of(3L));
        when(jdbc.queryForObject(anyString(),eq(Boolean.class),eq("otro"),eq(12L)))
            .thenReturn(false);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.recibir(12L,9L,"otro"));
        assertEquals(Motivo.PROHIBIDO,error.motivo());
        verifyNoInteractions(ubicaciones);
    }
}
