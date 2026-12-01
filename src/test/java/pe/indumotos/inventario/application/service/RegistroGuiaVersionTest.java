package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.adapter.in.web.RegistroGuiaControllerSoporte;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase.Borrador;
import pe.indumotos.inventario.application.port.out.RegistroGuiaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;

/** Control de versión de borradores (If-Match): nadie sobrescribe sin saberlo el trabajo de otro dispositivo. */
class RegistroGuiaVersionTest {
    private final RegistroGuiaRepository guias = mock(RegistroGuiaRepository.class);
    private final RegistroGuia servicio = new RegistroGuia(guias, mock(RegistrarMotocicletaUseCase.class),
        mock(UbicacionRepository.class));
    private final List<Borrador> guardados = new ArrayList<>();

    private static Borrador borrador(int posicion, String chasis) {
        return new Borrador(posicion, "Honda", "CB 190R", "Rojo", chasis, "MOT-" + chasis, "118-2026", "1");
    }

    @BeforeEach
    void guiaConDosMotosPendientes() {
        when(guias.recibidas(5L)).thenReturn(2);
        when(guias.bloquear(5L)).thenReturn(2);
        when(guias.registradas(5L)).thenReturn(0);
        when(guias.borradores(5L)).thenAnswer(i -> List.copyOf(guardados));
        doAnswer(i -> {
            Borrador b = i.getArgument(1);
            guardados.removeIf(g -> g.posicion() == b.posicion());
            guardados.add(b);
            return null;
        }).when(guias).guardarBorrador(eq(5L), any(), any());
    }

    @Test
    void laVersionCambiaAlGuardarYSeMantieneSiNadieGuarda() {
        String inicial = servicio.consultar(5).version();
        assertEquals(64, inicial.length());
        assertEquals(inicial, servicio.consultar(5).version());
        String despues = servicio.guardar(5, 1, borrador(1, "CH-1"), "rquispe", inicial).version();
        assertNotEquals(inicial, despues);
    }

    @Test
    void conLaVersionVigenteGuarda() {
        String vigente = servicio.consultar(5).version();
        var estado = servicio.guardar(5, 1, borrador(1, "CH-1"), "rquispe", vigente);
        assertEquals("CH-1", estado.borradores().getFirst().chasisCompleto());
    }

    @Test
    void conUnaVersionVencidaNoSobrescribe() {
        String vista = servicio.consultar(5).version();
        // Otro dispositivo guarda primero.
        servicio.guardar(5, 1, borrador(1, "CH-WEB"), "rhuaman", vista);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.guardar(5, 1, borrador(1, "CH-MOVIL"), "rquispe", vista));
        assertEquals(ReglaNegocioException.Motivo.CONFLICTO, error.motivo());
        assertTrue(error.getMessage().contains("otro dispositivo"));
        assertEquals("CH-WEB", guardados.getFirst().chasisCompleto());
        verify(guias, times(1)).guardarBorrador(eq(5L), any(), any());
    }

    @Test
    void sinIfMatchSeGuardaComoAntes() {
        assertDoesNotThrow(() -> servicio.guardar(5, 2, borrador(2, "CH-2"), "rquispe", null));
    }

    @Test
    void leeElEncabezadoIfMatchEnSusFormas() {
        assertEquals("abc", RegistroGuiaControllerSoporte.versionEsperada("\"abc\""));
        assertEquals("abc", RegistroGuiaControllerSoporte.versionEsperada("W/\"abc\""));
        assertEquals("abc", RegistroGuiaControllerSoporte.versionEsperada(" abc "));
        assertNull(RegistroGuiaControllerSoporte.versionEsperada("*"));
        assertNull(RegistroGuiaControllerSoporte.versionEsperada(null));
        assertNull(RegistroGuiaControllerSoporte.versionEsperada(""));
    }
}
