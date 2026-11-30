package pe.indumotos.ventas.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;
import pe.indumotos.ventas.application.port.in.VentasTiendaUseCase;
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.PreparacionPort;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;

/** El caso de uso se prueba con sus puertos simulados: reglas de permisos y alcance sin base de datos. */
class SolicitudesVentaServiceTest {
    private final SolicitudVentaRepository repositorio = mock(SolicitudVentaRepository.class);
    private final PermisosPort permisos = mock(PermisosPort.class);
    private final PreparacionPort preparacion = mock(PreparacionPort.class);
    private final SolicitudesVentaService servicio = new SolicitudesVentaService(repositorio,
        mock(DisponibilidadMotosPort.class), permisos, preparacion, mock(VentasTiendaUseCase.class));

    @Test
    void sinPermisosNoSeVeLaBandejaDelEquipo() {
        when(repositorio.cuenta("sixto")).thenReturn(Optional.of(new CuentaVentas(1, "COMERCIAL")));
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.listar("equipo", "", 0, "sixto"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
    }

    @Test
    void laBandejaDeFacturacionSeLimitaASuTienda() {
        when(repositorio.cuenta("lucia")).thenReturn(Optional.of(new CuentaVentas(5, "FACTURACION")));
        when(permisos.permitido("lucia", "VENTA_ATENDER")).thenReturn(true);
        when(repositorio.listar(any(), anyString(), eq(10), eq(0L))).thenReturn(List.of());
        servicio.listar("equipo", "", 0, "lucia");
        verify(repositorio).listar(Alcance.equipo(5, false, true, false), "", 10, 0L);
    }

    @Test
    void administracionVeTodasLasTiendas() {
        when(repositorio.cuenta("admin")).thenReturn(Optional.of(new CuentaVentas(1, "ADMIN")));
        when(permisos.permitido("admin", "VENTA_ATENDER")).thenReturn(true);
        when(permisos.permitido("admin", "PREPARACION_ACTUALIZAR")).thenReturn(true);
        servicio.listar("equipo", "", 0, "admin");
        verify(repositorio).listar(Alcance.equipo(1, true, true, true), "", 10, 0L);
    }

    @Test
    void elVendedorSoloCancelaSusSolicitudes() {
        when(repositorio.bloquear(7L)).thenReturn(Optional.of(new CabeceraSolicitud(7, 3, 99, "PENDIENTE")));
        when(repositorio.cuenta("sixto")).thenReturn(Optional.of(new CuentaVentas(1, "COMERCIAL")));
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.cancelar(7L, "Ya no", "sixto"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
        verify(repositorio, never()).cambiarEstado(anyLong(), anyString());
    }

    @Test
    void unMecanicoFueraDeLaSedeNoPrepara() {
        when(permisos.permitido("jair", "PREPARACION_ACTUALIZAR")).thenReturn(true);
        when(repositorio.bloquear(7L)).thenReturn(Optional.of(new CabeceraSolicitud(7, 3, 99, "EN_ATENCION")));
        when(repositorio.cuenta("jair")).thenReturn(Optional.of(new CuentaVentas(8, "ENSAMBLAJE")));
        when(repositorio.enAlcance(eq(7L), any())).thenReturn(false);
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.preparar(7L, "ARMADA", "Lista", "jair"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
        verify(preparacion, never()).registrar(anyLong(), anyString(), anyString(), anyLong());
    }
}
