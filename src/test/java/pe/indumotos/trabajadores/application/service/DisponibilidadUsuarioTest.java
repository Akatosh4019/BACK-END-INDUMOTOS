package pe.indumotos.trabajadores.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase;
import pe.indumotos.trabajadores.application.port.out.TrabajadoresRepository;

class DisponibilidadUsuarioTest {
    private final TrabajadoresRepository trabajadores = mock(TrabajadoresRepository.class);
    private final RegistroTrabajadores servicio = new RegistroTrabajadores(trabajadores,
        mock(SedesTrabajadorUseCase.class), mock(AuditoriaPort.class), mock(PasswordEncoder.class));

    @Test
    void avisaSiElUsuarioYaEstaOcupadoSinImportarMayusculas() {
        when(trabajadores.existeUsuario("jsanchez")).thenReturn(true);
        var respuesta = servicio.disponibilidad("  JSanchez ");
        assertEquals("jsanchez", respuesta.nombreUsuario());
        assertFalse(respuesta.disponible());
    }

    @Test
    void unUsuarioNuevoEstaDisponible() {
        when(trabajadores.existeUsuario("mlopez")).thenReturn(false);
        assertTrue(servicio.disponibilidad("mlopez").disponible());
    }
}
