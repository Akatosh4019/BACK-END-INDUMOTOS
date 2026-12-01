package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase.Borrador;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.inventario.application.port.out.RegistroGuiaRepository;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;

/** Un número de motor pertenece a una sola moto: en borradores, al registrar y al editar. */
class MotorUnicoTest {

    @Test
    void alRegistrarNoAceptaUnMotorYaRegistrado() {
        var repo = mock(MotocicletaRepository.class);
        when(repo.existeLlegada(2L)).thenReturn(true);
        when(repo.combinacionRegistrada(any(), any(), any())).thenReturn(true);
        when(repo.buscarIdPorMotor("MOTOR-0001")).thenReturn(Optional.of(9L));
        var error = assertThrows(RegistrarMotocicletaUseCase.DatosInvalidos.class,
            () -> new RegistrarMotocicleta(repo).ejecutar(2L, "RONCO", "RZ 250", "ROJO", "CH-NUEVO",
                " MOTOR-0001 ", "DUA", "1", "inventarios"));
        assertTrue(error.errores().get("numeroMotor").contains("ya está registrado"));
        verify(repo, never()).guardar(anyLong(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void alEditarPermiteConservarSuPropioMotorPeroNoTomarElDeOtra() {
        var repo = mock(MotocicletaRepository.class);
        var ficha = new Motocicleta(5L, 2L, "Honda", "XR", "Rojo", "CH-5", "MOTOR-5", "DUA", "1", "admin", OffsetDateTime.now());
        when(repo.buscarPorId(5L)).thenReturn(ficha);
        when(repo.buscarIdPorMotor("MOTOR-5")).thenReturn(Optional.of(5L));
        when(repo.buscarIdPorMotor("MOTOR-9")).thenReturn(Optional.of(9L));
        when(repo.actualizar(anyLong(), any(), any(), any(), any(), any(), any(), any())).thenReturn(ficha);
        var editar = new EditarMotocicleta(repo);
        assertDoesNotThrow(() -> editar.ejecutar(5L, "Honda", "XR", "Rojo", "CH-5", "MOTOR-5", "DUA", "1"));
        var error = assertThrows(RegistrarMotocicletaUseCase.DatosInvalidos.class,
            () -> editar.ejecutar(5L, "Honda", "XR", "Rojo", "CH-5", "MOTOR-9", "DUA", "1"));
        assertTrue(error.errores().containsKey("numeroMotor"));
    }

    @Test
    void enLosBorradoresNoSeRepiteElMotor() {
        var guias = mock(RegistroGuiaRepository.class);
        when(guias.recibidas(5L)).thenReturn(2);
        when(guias.bloquear(5L)).thenReturn(2);
        when(guias.borradores(5L)).thenReturn(List.of());
        when(guias.motorEnUso(5L, 2, "MOT-1")).thenReturn(true);
        var servicio = new RegistroGuia(guias, mock(RegistrarMotocicletaUseCase.class), mock(UbicacionRepository.class));
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.guardar(5, 2,
            new Borrador(2, "Honda", "CB 190R", "Rojo", "CH-2", " MOT-1 ", "DUA", "1"), "rhuaman", null));
        assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
        assertEquals("El número de motor ya figura en otra ficha o borrador.", error.getMessage());
        verify(guias, never()).guardarBorrador(anyLong(), any(), any());
    }
}
