package pe.indumotos.ventas.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;
import pe.indumotos.ventas.application.port.out.VentaRepository;
import pe.indumotos.ventas.application.port.out.VentaRepository.CuentaTienda;

/** El caso de uso se prueba con el puerto simulado: sin base de datos ni SQL. */
class VentasTiendaServiceTest {
    private final VentaRepository repositorio = mock(VentaRepository.class);
    private final VentasTiendaService ventas = new VentasTiendaService(repositorio);

    private void cuenta(String usuario, String rol, Long tienda) {
        when(repositorio.cuentaTienda(usuario)).thenReturn(Optional.of(new CuentaTienda(rol, tienda)));
        when(repositorio.tiendaActiva(anyLong())).thenReturn(true);
    }

    @Test
    void trabajadorNoPuedeConsultarOtraTienda() {
        cuenta("vendedor", "COMERCIAL", 4L);
        var error = assertThrows(ReglaNegocioException.class, () -> ventas.tienda("vendedor", 7L));
        assertEquals(Motivo.PROHIBIDO, error.motivo());
    }

    @Test
    void cuentaSinTiendaNoPuedeRegistrarVenta() {
        cuenta("vendedor", "COMERCIAL", null);
        var error = assertThrows(ReglaNegocioException.class,
            () -> ventas.registrar("vendedor", null, 1L, "PAGO-1", "F001-1", BigDecimal.ONE));
        assertEquals(Motivo.CONFLICTO, error.motivo());
    }

    @Test
    void motoFueraDeLaTiendaNoSeVende() {
        cuenta("facturador", "FACTURACION", 4L);
        when(repositorio.bloquearMoto(8L)).thenReturn(true);
        when(repositorio.disponibleEn(8L, 4L)).thenReturn(false);
        var error = assertThrows(ReglaNegocioException.class,
            () -> ventas.registrar("facturador", null, 8L, "PAGO-8", "F001-8", BigDecimal.TEN));
        assertEquals(Motivo.CONFLICTO, error.motivo());
        verify(repositorio, never()).insertarVenta(anyLong(), anyLong(), anyString(), anyString(), any(), anyString());
    }

    @Test
    void motoConDiferenciaPendienteNoSeVende() {
        cuenta("facturador", "FACTURACION", 4L);
        when(repositorio.bloquearMoto(8L)).thenReturn(true);
        when(repositorio.diferenciaPendiente(8L)).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class,
            () -> ventas.registrar("facturador", null, 8L, "PAGO-8", "F001-8", BigDecimal.TEN));
        assertEquals("La moto tiene una diferencia de datos en revisión", error.getMessage());
    }

    @Test
    void ventaValidaSeRegistraYCierraLasSolicitudes() {
        cuenta("facturador", "FACTURACION", 4L);
        when(repositorio.bloquearMoto(8L)).thenReturn(true);
        when(repositorio.disponibleEn(8L, 4L)).thenReturn(true);
        ventas.registrarDesdeSolicitud("facturador", null, 8L, " PAGO-8 ", "F001-8", BigDecimal.TEN, 3L);
        verify(repositorio).insertarVenta(8L, 4L, "PAGO-8", "F001-8", BigDecimal.TEN, "facturador");
        verify(repositorio).cerrarSolicitudes(8L, 3L, "facturador");
    }

    @Test
    void soloLosRolesDeTiendaRecibenTienda() {
        when(repositorio.tiendaActiva(4L)).thenReturn(true);
        when(repositorio.rolBloqueado(9L)).thenReturn("ALMACEN");
        var error = assertThrows(ReglaNegocioException.class, () -> ventas.asignar(9L, 4L, "admin"));
        assertEquals(Motivo.INVALIDO, error.motivo());
        verify(repositorio, never()).asignarTienda(anyLong(), anyLong(), anyString());
    }
}
