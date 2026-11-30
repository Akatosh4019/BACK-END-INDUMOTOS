package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class AnularSolicitudTest {
    private final SeguimientoRepository repo=mock(SeguimientoRepository.class);
    private final AnularSolicitud servicio=new AnularSolicitud(repo);

    @Test void inexistente() {
        assertEquals(Motivo.NO_ENCONTRADO,assertThrows(ReglaNegocioException.class,
            () -> servicio.anular(8,"error","comercial")).motivo());
    }

    @Test void noAnulaLuegoDeEmpezarPreparacion() {
        when(repo.bloquearSolicitud(8)).thenReturn(true);
        when(repo.estado(8)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","comercial",null,null));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.anular(8,"error","comercial")).motivo());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test void exigeMotivo() {
        when(repo.bloquearSolicitud(8)).thenReturn(true);
        when(repo.estado(8)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"PENDIENTE","comercial",null,null));
        assertEquals(Motivo.INVALIDO,assertThrows(ReglaNegocioException.class,
            () -> servicio.anular(8," ","comercial")).motivo());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test void registraEventoSinBorrarHistorial() {
        when(repo.bloquearSolicitud(8)).thenReturn(true);
        when(repo.estado(8)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"PENDIENTE","comercial",null,null));
        servicio.anular(8,"  Pedido duplicado  ","roberto");
        verify(repo).agregar(8,"ANULADA","Pedido duplicado","roberto");
    }
}
