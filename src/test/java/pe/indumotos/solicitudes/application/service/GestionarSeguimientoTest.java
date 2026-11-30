package pe.indumotos.solicitudes.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.inventario.application.service.PreparacionMotos;
import java.util.List;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;

class GestionarSeguimientoTest {
    private final SeguimientoRepository repo=mock(SeguimientoRepository.class);
    private final PreparacionMotos preparacion=mock(PreparacionMotos.class);
    private final GestionarSeguimiento servicio=new GestionarSeguimiento(repo,preparacion);

    @Test
    void noActualizaSolicitudInexistente() {
        var error=assertThrows(ResponseStatusException.class,
            () -> servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje"));
        assertEquals(HttpStatus.NOT_FOUND,error.getStatusCode());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test
    void soloPermiteTransicionValida() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"PENDIENTE","comercial",null,null));
        var error=assertThrows(ResponseStatusException.class,
            () -> servicio.avanzar(5,"ATENDIDA",null,"ensamblaje"));
        assertEquals(HttpStatus.CONFLICT,error.getStatusCode());
        servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje");
        verify(repo).agregar(5,"EN_PREPARACION",null,"ensamblaje");
    }

    @Test
    void rechazoExigeMotivo() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"EN_PREPARACION","ensamblaje",null,null));
        var error=assertThrows(ResponseStatusException.class,
            () -> servicio.avanzar(5,"RECHAZADA"," ","ensamblaje"));
        assertEquals(HttpStatus.BAD_REQUEST,error.getStatusCode());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
    }

    @Test
    void noConfirmaPreparacionIncompleta() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"EN_PREPARACION","almacen",null,null));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            () -> servicio.avanzar(5,"ATENDIDA",null,"almacen")).getStatusCode());
        verify(repo,never()).agregar(anyLong(),any(),any(),any());
        when(repo.unidadesCompletas(5)).thenReturn(true);
        servicio.avanzar(5,"ATENDIDA",null,"almacen");
        verify(repo).agregar(5,"ATENDIDA",null,"almacen");
    }

    @Test
    void alAtenderLasMotosAsignadasQuedanArmadas() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"EN_PREPARACION","almacen",null,null));
        when(repo.unidadesCompletas(5)).thenReturn(true);
        when(repo.unidadesAsignadas(5)).thenReturn(List.of(11L,12L));
        servicio.avanzar(5,"ATENDIDA",null,"moises");
        verify(preparacion).registrarVarias(List.of(11L,12L),"ARMADA","Solicitud de ensamblaje #5 atendida","moises");
    }

    @Test
    void rechazarNoCambiaLaPreparacion() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"EN_PREPARACION","almacen",null,null));
        servicio.avanzar(5,"RECHAZADA","Sin stock","moises");
        verify(preparacion,never()).registrarVarias(any(),any(),any(),any());
    }

    @Test
    void noPuedeAvanzarEstadoTerminal() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"ATENDIDA","ensamblaje",null,null));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
            () -> servicio.avanzar(5,"EN_PREPARACION",null,"ensamblaje")).getStatusCode());
    }

    @Test
    void rechazoLiberaUnidadesAntesDeRegistrarEvento() {
        when(repo.bloquearSolicitud(5)).thenReturn(true);
        when(repo.estado(5)).thenReturn(new SeguimientoRepository.Evento(1,"EN_PREPARACION","ensamblaje",null,null));
        servicio.avanzar(5,"RECHAZADA","  Sin stock  ","ensamblaje");
        var orden=inOrder(repo);
        orden.verify(repo).liberarUnidades(5,"Sin stock","ensamblaje");
        orden.verify(repo).agregar(5,"RECHAZADA","Sin stock","ensamblaje");
    }
}
