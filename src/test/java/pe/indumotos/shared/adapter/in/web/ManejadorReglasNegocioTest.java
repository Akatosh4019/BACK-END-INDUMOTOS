package pe.indumotos.shared.adapter.in.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import pe.indumotos.shared.domain.ReglaNegocioException;

class ManejadorReglasNegocioTest {
    private final ManejadorReglasNegocio manejador = new ManejadorReglasNegocio();

    @Test
    void traduceCadaMotivoAlCodigoHttpConElMensaje() {
        var r = manejador.regla(ReglaNegocioException.invalido("La contraseña es corta"));
        assertEquals(HttpStatus.BAD_REQUEST, r.getStatusCode());
        assertEquals(Map.of("error", "La contraseña es corta"), r.getBody());
        assertEquals(HttpStatus.FORBIDDEN, manejador.regla(ReglaNegocioException.prohibido("x")).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, manejador.regla(ReglaNegocioException.noEncontrado("x")).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, manejador.regla(ReglaNegocioException.conflicto("x")).getStatusCode());
    }
}
