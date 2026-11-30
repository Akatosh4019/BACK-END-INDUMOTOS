package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.domain.FiltroMotocicletas;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.inventario.domain.MotocicletaResumen;
import pe.indumotos.inventario.domain.PaginaMotocicletas;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class ConsultarMotocicletasFiltradasTest {
    private final DisponibilidadService disponibilidad = mock(DisponibilidadService.class);

    @Test
    void normalizaLosFiltrosAntesDeConsultar() {
        var repository = mock(MotocicletaRepository.class);
        var service = new ConsultarMotocicletasFiltradas(repository, disponibilidad);
        var filtro = new FiltroMotocicletas("RONCO", null, "ROJO", null, null, null, 0, 20);
        when(repository.buscarPorFiltros(filtro)).thenReturn(new PaginaMotocicletas(
            List.of(), 0, 20, 0, 0));

        service.consultar(" RONCO ", "  ", " ROJO ", null, null, null, 0, 20);

        verify(repository).buscarPorFiltros(filtro);
    }

    @Test
    void rechazaParametrosDePaginacionFueraDeRango() {
        var service = new ConsultarMotocicletasFiltradas(mock(MotocicletaRepository.class), disponibilidad);

        var paginaInvalida = assertThrows(ReglaNegocioException.class,
            () -> service.consultar(null, null, null, null, null, null, -1, 20));
        var tamanoInvalido = assertThrows(ReglaNegocioException.class,
            () -> service.consultar(null, null, null, null, null, null, 0, 101));
        var ubicacionInvalida = assertThrows(ReglaNegocioException.class,
            () -> service.consultar(null, null, null, null, 0L, null, 0, 20));

        assertEquals(Motivo.INVALIDO, paginaInvalida.motivo());
        assertEquals(Motivo.INVALIDO, tamanoInvalido.motivo());
        assertEquals(Motivo.INVALIDO, ubicacionInvalida.motivo());
    }

    @Test
    void permiteChasisCompletoOSufijoYRechazaBusquedaMuyCorta() {
        var repository = mock(MotocicletaRepository.class);
        var service = new ConsultarMotocicletasFiltradas(repository, disponibilidad);
        service.consultar(null, null, null, " DEMO-A-0042 ", null, null, 0, 20);
        service.consultar("RONCO", null, null, "0042", null, null, 0, 20);
        verify(repository).buscarPorFiltros(new FiltroMotocicletas(
            null, null, null, "DEMO-A-0042", null, null, 0, 20));
        verify(repository).buscarPorFiltros(new FiltroMotocicletas(
            "RONCO", null, null, "0042", null, null, 0, 20));
        var error = assertThrows(ReglaNegocioException.class,
            () -> service.consultar(null, null, null, "042", null, null, 0, 20));
        assertEquals(Motivo.INVALIDO, error.motivo());
    }

    @Test
    void filtraPorGuiaYUbicacionYCompletaElEstadoDeCadaMoto() {
        var repository = mock(MotocicletaRepository.class);
        var service = new ConsultarMotocicletasFiltradas(repository, disponibilidad);
        var filtro = new FiltroMotocicletas(null, null, null, null, 3L, 7L, 0, 10);
        when(repository.buscarPorFiltros(filtro)).thenReturn(new PaginaMotocicletas(List.of(
            new MotocicletaResumen(8L, "RONCO", "RZ 250", "ROJO", "**** 0042", 7L, "TG01-0007"),
            new MotocicletaResumen(9L, "RONCO", "RZ 250", "NEGRO", "**** 0043", 7L, "TG01-0007")),
            0, 10, 2, 1));
        when(disponibilidad.consultar(8L)).thenReturn(new DisponibilidadService.Unidad(8L, "DEMO-A-0042",
            "RONCO", "RZ 250", "ROJO", "Almacén central", "DISPONIBLE", "Sin bloqueo registrado",
            null, null, true));
        when(disponibilidad.consultar(9L)).thenReturn(new DisponibilidadService.Unidad(9L, "DEMO-A-0043",
            "RONCO", "RZ 250", "NEGRO", "Almacén central", "BLOQUEADA", "Golpe en el tanque",
            null, null, false));

        var pagina = service.consultar(null, null, null, null, 3L, 7L, 0, 10);

        verify(repository).buscarPorFiltros(filtro);
        assertEquals("DISPONIBLE", pagina.items().get(0).estado());
        assertTrue(pagina.items().get(0).puedeOfrecerse());
        assertEquals("Almacén central", pagina.items().get(0).ubicacion());
        assertEquals("BLOQUEADA", pagina.items().get(1).estado());
        assertFalse(pagina.items().get(1).puedeOfrecerse());
        assertEquals("**** 0043", pagina.items().get(1).chasisVista());
        assertEquals("TG01-0007", pagina.items().get(1).numeroGuia());
    }
}
