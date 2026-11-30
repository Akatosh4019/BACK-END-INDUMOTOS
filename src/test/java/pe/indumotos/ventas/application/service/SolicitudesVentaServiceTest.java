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
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.application.port.out.PermisosPort;
import pe.indumotos.ventas.application.port.out.SolicitudVentaRepository;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;

/** El caso de uso se prueba con sus puertos simulados: reglas de permisos y alcance sin base de datos. */
class SolicitudesVentaServiceTest {
    private final SolicitudVentaRepository repositorio = mock(SolicitudVentaRepository.class);
    private final PermisosPort permisos = mock(PermisosPort.class);
    private final SolicitudesVentaService servicio = new SolicitudesVentaService(repositorio,
        mock(DisponibilidadMotosPort.class), permisos);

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
        servicio.listar("equipo", "", 0, "admin");
        verify(repositorio).listar(Alcance.equipo(1, true, true, false), "", 10, 0L);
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
    void losMecanicosNoVenLaBandejaDeSolicitudes() {
        when(repositorio.cuenta("jair")).thenReturn(Optional.of(new CuentaVentas(8, "ENSAMBLAJE")));
        when(permisos.permitido("jair", "PREPARACION_ACTUALIZAR")).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.listar("equipo", "", 0, "jair"));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
    }

    @Test
    void soloSeEditaConLaVersionVistaYMientrasEstaPendiente() {
        var version = java.time.OffsetDateTime.parse("2026-11-30T10:00:00Z");
        when(repositorio.cuenta("sixto")).thenReturn(Optional.of(new CuentaVentas(1, "COMERCIAL")));
        when(repositorio.bloquear(7L)).thenReturn(Optional.of(new CabeceraSolicitud(7, 3, 1, "PENDIENTE")));
        when(repositorio.filas(List.of(7L))).thenReturn(java.util.Map.of(7L, new SolicitudVentaRepository.Fila(7, 3, "sixto",
            null, null, "PENDIENTE", false, null, version, version, null, null)));
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.editar(7L, true, "Armada", "Cliente pidió", version.plusSeconds(1), "sixto"));
        assertEquals(Motivo.CONFLICTO, error.motivo());
        when(repositorio.bloquear(7L)).thenReturn(Optional.of(new CabeceraSolicitud(7, 3, 1, "EN_ATENCION")));
        assertEquals(Motivo.CONFLICTO, assertThrows(ReglaNegocioException.class,
            () -> servicio.editar(7L, true, "Armada", "Cliente pidió", version, "sixto")).motivo());
        verify(repositorio, never()).editar(anyLong(), org.mockito.ArgumentMatchers.anyBoolean(), any());
    }

    @Test
    void laPrimeraLecturaDeFacturacionAbreLaAtencion() {
        when(permisos.permitido("lucia", "VENTA_ATENDER")).thenReturn(true);
        when(repositorio.cuenta("lucia")).thenReturn(Optional.of(new CuentaVentas(5, "FACTURACION")));
        when(repositorio.bloquear(7L)).thenReturn(Optional.of(new CabeceraSolicitud(7, 3, 1, "PENDIENTE")));
        when(repositorio.enAlcance(eq(7L), any())).thenReturn(true);
        when(repositorio.marcarVista(7L, 5)).thenReturn(true);
        when(repositorio.filas(List.of(7L))).thenReturn(java.util.Map.of(7L, new SolicitudVentaRepository.Fila(7, 3, "sixto",
            null, null, "EN_ATENCION", false, null, null, null, "lucia", null)));
        servicio.marcarVista(7L, "lucia");
        verify(repositorio).asignarResponsableSiFalta(7L, 5);
        verify(repositorio).cambiarEstado(7L, "EN_ATENCION");
    }
}
