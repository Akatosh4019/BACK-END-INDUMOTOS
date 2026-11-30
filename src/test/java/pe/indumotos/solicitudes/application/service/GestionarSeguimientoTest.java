package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.service.PreparacionMotos;
import java.util.List;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class GestionarSeguimientoTest {
    private final SeguimientoRepository repo=mock(SeguimientoRepository.class);
    private final PreparacionMotos preparacion=mock(PreparacionMotos.class);
    private final GestionarSeguimiento servicio=new GestionarSeguimiento(repo,preparacion);
    { when(repo.enviadaAlmacen(5)).thenReturn(true); } // por defecto Facturación ya envió la reposición

    @Test
    void almacenNoPreparaSinEnvioDeFacturacion() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"PENDIENTE","comercial",null,null));
        when(repo.enviadaAlmacen(5)).thenReturn(false);
        var error=assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"EN_PREPARACION",null,"moises"));
        assertEquals(Motivo.CONFLICTO,error.motivo());
        assertEquals("Facturación debe enviar primero la reposición a Almacén",error.getMessage());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test
    void noActualizaSolicitudInexistente() {
        var error=assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje"));
        assertEquals(Motivo.NO_ENCONTRADO,error.motivo());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test
    void soloPermiteTransicionValida() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"PENDIENTE","comercial",null,null));
        var error=assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"ATENDIDA",null,"ensamblaje"));
        assertEquals(Motivo.CONFLICTO,error.motivo());
        servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje");
        verify(repo).agregar(5,"EN_PREPARACION",null,"ensamblaje");
    }

    @Test
    void rechazoExigeMotivo() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","ensamblaje",null,null));
        var error=assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"RECHAZADA"," ","ensamblaje"));
        assertEquals(Motivo.INVALIDO,error.motivo());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test
    void noConfirmaPreparacionIncompleta() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","almacen",null,null));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"ATENDIDA",null,"almacen")).motivo());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
        when(repo.unidadesCompletas(5)).thenReturn(true);
        servicio.avanzar(5,"ATENDIDA",null,"almacen");
        verify(repo).agregar(5,"ATENDIDA",null,"almacen");
    }

    @Test
    void alAtenderLasMotosAsignadasQuedanArmadas() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","almacen",null,null));
        when(repo.unidadesCompletas(5)).thenReturn(true);
        when(repo.unidadesAsignadas(5)).thenReturn(List.of(11L,12L));
        servicio.avanzar(5,"ATENDIDA",null,"moises");
        verify(preparacion).registrarVarias(List.of(11L,12L),"ARMADA","Solicitud de ensamblaje #5 atendida","moises");
    }

    @Test
    void rechazarNoCambiaLaPreparacion() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","almacen",null,null));
        servicio.avanzar(5,"RECHAZADA","Sin stock","moises");
        verify(preparacion,never()).registrarVarias(any(),any(),any(),any());
    }

    @Test
    void noPuedeAvanzarEstadoTerminal() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"ATENDIDA","ensamblaje",null,null));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje")).motivo());
    }

    @Test
    void rechazoLiberaUnidadesAntesDeRegistrarEvento() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new GestionarSeguimientoUseCase.Evento(1,"EN_PREPARACION","ensamblaje",null,null));
        servicio.avanzar(5,"RECHAZADA","  Sin stock  ","ensamblaje");
        var orden=inOrder(repo);
        orden.verify(repo).liberarUnidades(5,"Sin stock","ensamblaje");
        orden.verify(repo).agregar(5,"RECHAZADA","Sin stock","ensamblaje");
    }
}
