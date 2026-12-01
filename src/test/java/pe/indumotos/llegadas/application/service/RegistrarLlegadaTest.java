package pe.indumotos.llegadas.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import pe.indumotos.llegadas.application.port.out.LlegadaRepository;

class RegistrarLlegadaTest {
    private final LlegadaRepository repository = mock(LlegadaRepository.class);
    private final RegistrarLlegada servicio = new RegistrarLlegada(repository);

    @Test
    void rechazaDatosIncompletosSinPersistir() {
        var error = assertThrows(RegistrarLlegada.DatosInvalidos.class,
            () -> servicio.ejecutar("  ", "almacen", 0, -1, null));
        assertEquals(3, error.errores().size());
        assertTrue(error.errores().containsKey("numeroGuia"));
        assertTrue(error.errores().containsKey("cantidadDeclarada"));
        assertTrue(error.errores().containsKey("cantidadRecibida"));
        verifyNoInteractions(repository);
    }

    @Test
    void rechazaGuiaNulaYReceptorAusenteSinPersistir() {
        var error = assertThrows(RegistrarLlegada.DatosInvalidos.class,
            () -> servicio.ejecutar(null, " ", 2, 2, null));
        assertTrue(error.errores().containsKey("numeroGuia"));
        assertTrue(error.errores().containsKey("usuarioReceptor"));
        verifyNoInteractions(repository);
    }

    @Test
    void normalizaLaGuiaSunatYLaObservacionOpcional() {
        servicio.ejecutar(" t001-12345 ", "almacen", 2, 1, " ");
        verify(repository).guardar("T001-00012345", "almacen", 2, 1, null);
    }

    @Test
    void rechazaGuiasSinFormatoSunatSinPersistir() {
        for (String guia : new String[] {"GR-PRUEBA-001", "T01-123", "T001-", "T001-000000000", "T001-0", "T001 123"}) {
            var error = assertThrows(RegistrarLlegada.DatosInvalidos.class,
                () -> servicio.ejecutar(guia, "almacen", 2, 2, null), guia);
            assertEquals(pe.indumotos.llegadas.domain.NumeroGuiaSunat.MENSAJE, error.errores().get("numeroGuia"));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void buscaLlegadasPorNumeroDeGuiaNormalizado() {
        servicio.buscarPorGuia(" GR-PRUEBA ");
        verify(repository).buscarPorGuia("GR-PRUEBA");
    }

    @Test
    void rechazaBusquedaSinGuia() {
        assertThrows(RegistrarLlegada.DatosInvalidos.class, () -> servicio.buscarPorGuia(" "));
        verifyNoInteractions(repository);
    }
}
