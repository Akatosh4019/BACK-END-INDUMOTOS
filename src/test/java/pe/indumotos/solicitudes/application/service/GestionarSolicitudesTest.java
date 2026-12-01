package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import pe.indumotos.solicitudes.application.port.out.SolicitudRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class GestionarSolicitudesTest {
    private final SolicitudRepository repository = mock(SolicitudRepository.class);
    private final GestionarSolicitudes servicio = new GestionarSolicitudes(repository);

    @Test
    void noPermiteSolicitudSinRenglones() {
        when(repository.destinoActivo(1)).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.crear(1, null, List.of(), "comercial"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verify(repository, never()).guardar(anyLong(), any(), anyString(), anyList());
    }

    @Test
    void rechazaCantidadNoPositiva() {
        when(repository.destinoActivo(1)).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.crear(1, null, List.of(new GestionarSolicitudesUseCase.NuevaLinea("Marca","Modelo","Azul",0)),
                "comercial"));
        assertEquals(Motivo.INVALIDO, error.motivo());
    }

    @Test
    void rechazaDestinoInactivo() {
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.crear(1, null, List.of(new GestionarSolicitudesUseCase.NuevaLinea("Marca","Modelo","Azul",1)),
                "comercial"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verify(repository, never()).guardar(anyLong(), any(), anyString(), anyList());
    }

    @Test
    void aceptaVariosRenglonesYNormalizaDatos() {
        when(repository.destinoActivo(1)).thenReturn(true);
        when(repository.combinacionRegistrada(anyString(),anyString(),anyString())).thenReturn(true);
        servicio.crear(1, " urgente ", List.of(
            new GestionarSolicitudesUseCase.NuevaLinea(" M "," X "," Rojo ",2),
            new GestionarSolicitudesUseCase.NuevaLinea("N","Y","Azul",1)), "comercial");
        verify(repository).guardar(eq(1L), eq("urgente"), eq("comercial"),
            eq(List.of(new GestionarSolicitudesUseCase.NuevaLinea("M","X","Rojo",2),
                new GestionarSolicitudesUseCase.NuevaLinea("N","Y","Azul",1))));
    }

    @Test
    void rechazaCombinacionQueNoExisteEnFichas() {
        when(repository.destinoActivo(1)).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.crear(1, null, List.of(new GestionarSolicitudesUseCase.NuevaLinea("Marca","Modelo","Azul",1)), "comercial"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verify(repository, never()).guardar(anyLong(), any(), anyString(), anyList());
    }

    private final List<GestionarSolicitudesUseCase.NuevaLinea> lineas =
        List.of(new GestionarSolicitudesUseCase.NuevaLinea(" Honda ", "CB 190R", "Rojo", 2));

    @Test
    void soloSeEditaUnaSolicitudPendiente() {
        when(repository.bloquear(5)).thenReturn(new SolicitudRepository.Bloqueada("EN_PREPARACION", "comercial", 1));
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.editar(5, 1, null, lineas, "comercial"));
        assertEquals(Motivo.CONFLICTO, error.motivo());
        verify(repository, never()).reemplazar(anyLong(), anyLong(), any(), anyList());
    }

    @Test
    void otraCuentaNoAdministradoraNoPuedeEditar() {
        when(repository.bloquear(5)).thenReturn(new SolicitudRepository.Bloqueada("PENDIENTE", "comercial", 1));
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.editar(5, 1, null, lineas, "otra"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
        verify(repository, never()).registrarEdicion(anyLong(), anyString());
    }

    @Test
    void editarGuardaLoAnteriorAntesDeReemplazar() {
        when(repository.bloquear(5)).thenReturn(new SolicitudRepository.Bloqueada("PENDIENTE", "comercial", 1));
        when(repository.destinoActivo(2)).thenReturn(true);
        when(repository.combinacionRegistrada("Honda", "CB 190R", "Rojo")).thenReturn(true);
        servicio.editar(5, 2, "  ", lineas, "COMERCIAL");
        var orden = inOrder(repository);
        orden.verify(repository).registrarEdicion(5, "COMERCIAL");
        orden.verify(repository).reemplazar(5, 2, null,
            List.of(new GestionarSolicitudesUseCase.NuevaLinea("Honda", "CB 190R", "Rojo", 2)));
    }

    @Test
    void administracionPuedeEditarSolicitudAjena() {
        when(repository.bloquear(5)).thenReturn(new SolicitudRepository.Bloqueada("PENDIENTE", "comercial", 1));
        when(repository.esAdministrador("admin")).thenReturn(true);
        when(repository.destinoActivo(1)).thenReturn(true);
        when(repository.combinacionRegistrada(anyString(), anyString(), anyString())).thenReturn(true);
        servicio.editar(5, 1, "Cambio de color", lineas, "admin");
        verify(repository).registrarEdicion(5, "admin");
    }

    @Test
    void combinacionInactivaNoSePuedeSolicitar() {
        when(repository.destinoActivo(1)).thenReturn(true);
        when(repository.combinacionRegistrada(anyString(), anyString(), anyString())).thenReturn(false);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.crear(1, null, lineas, "comercial"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        assertTrue(error.getMessage().contains("registradas y disponibles"));
    }

    @Test
    void busquedaRechazaEstadoDesconocido() {
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.buscar("", "PERDIDA", 0, 10));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verify(repository, never()).filtrar(any(), any(), anyInt(), anyInt());
    }

    @Test
    void busquedaDevuelveElementosYTotal() {
        when(repository.contar("honda", "PENDIENTE")).thenReturn(12L);
        var pagina = servicio.buscar("honda", "pendiente", 1, 10);
        assertEquals(12, pagina.total());
        verify(repository).filtrar("honda", "PENDIENTE", 10, 10);
    }
}
