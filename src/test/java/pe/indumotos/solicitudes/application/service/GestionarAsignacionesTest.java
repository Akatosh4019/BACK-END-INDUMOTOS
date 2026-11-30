package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarAsignacionesUseCase;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import pe.indumotos.solicitudes.application.port.out.AsignacionRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.domain.ReglaNegocioException.Motivo;

class GestionarAsignacionesTest {
    private final AsignacionRepository repo=mock(AsignacionRepository.class);
    private final GestionarAsignaciones servicio=new GestionarAsignaciones(repo);
    private AsignacionRepository.Linea linea(String estado,int asignadas) {
        return new AsignacionRepository.Linea(1,2,"M","X","Rojo",2,estado,asignadas);
    }

    @Test
    void noPermiteAsignarMasQueLaCantidadSolicitada() {
        when(repo.bloquearLinea(1,2)).thenReturn(linea("EN_PREPARACION",2));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.asociar(1,2,3,"ensamblaje")).motivo());
        verify(repo,never()).asociar(anyLong(),anyLong(),anyString());
    }

    @Test
    void noPermiteAsignarEnEstadoTerminal() {
        when(repo.bloquearLinea(1,2)).thenReturn(linea("ATENDIDA",0));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.asociar(1,2,3,"ensamblaje")).motivo());
    }

    @Test
    void compruebaDisponibilidadYModelo() {
        when(repo.bloquearLinea(1,2)).thenReturn(linea("EN_PREPARACION",0));
        when(repo.bloquearMotocicleta(3)).thenReturn(true);
        when(repo.candidata(3)).thenReturn(new GestionarAsignacionesUseCase.Candidata(3,"CHASIS","M","OTRO","Rojo"));
        assertEquals(Motivo.CONFLICTO,assertThrows(ReglaNegocioException.class,
            () -> servicio.asociar(1,2,3,"ensamblaje")).motivo());
        verify(repo,never()).asociar(anyLong(),anyLong(),anyString());
    }

    @Test
    void permiteAsociarUnidadCompatible() {
        when(repo.bloquearLinea(1,2)).thenReturn(linea("EN_PREPARACION",1));
        when(repo.bloquearMotocicleta(3)).thenReturn(true);
        when(repo.candidata(3)).thenReturn(new GestionarAsignacionesUseCase.Candidata(3,"CHASIS","M","X","Rojo"));
        servicio.asociar(1,2,3,"ensamblaje");
        verify(repo).asociar(2,3,"ensamblaje");
    }

    @Test
    void retirarExigeMotivo() {
        when(repo.bloquearLinea(1,2)).thenReturn(linea("EN_PREPARACION",1));
        assertEquals(Motivo.INVALIDO,assertThrows(ReglaNegocioException.class,
            () -> servicio.retirar(1,2,3,"  ","ensamblaje")).motivo());
    }
}
