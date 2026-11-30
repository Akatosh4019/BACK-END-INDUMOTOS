package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase.Ficha;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FichaAmpliadaServiceTest {
    private final FichaAmpliadaRepository fichas = mock(FichaAmpliadaRepository.class);
    private final FichaAmpliadaService servicio = new FichaAmpliadaService(fichas);

    @Test
    void unaMotoSinFichaDevuelveLaFichaVaciaEnVersionCero() {
        when(fichas.existeMotocicleta(7, false)).thenReturn(true);
        when(fichas.buscar(7)).thenReturn(Optional.empty());
        var ficha = servicio.consultar(7);
        assertEquals(FichaAmpliada.vacia(), ficha.datos());
        assertNull(ficha.actualizadoPor());
    }

    @Test
    void unaMotoInexistenteResponde404() {
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.consultar(99));
        assertEquals(ReglaNegocioException.Motivo.NO_ENCONTRADO, error.motivo());
        verify(fichas, never()).buscar(anyLong());
    }

    @Test
    void guardaLimpioYSubeLaVersion() {
        when(fichas.existeMotocicleta(eq(7L), anyBoolean())).thenReturn(true);
        var guardada = new Ficha(new FichaAmpliada(2026, 150, "Manual", "Gasolina", null, 1), "Rosa Huamán Torres",
            OffsetDateTime.parse("2026-11-30T10:00:00-05:00"));
        when(fichas.buscar(7)).thenReturn(Optional.empty(), Optional.of(guardada));

        var resultado = servicio.guardar(7, new FichaAmpliada(2026, 150, "manual", "gasolina", " ", 0), "rhuaman");

        verify(fichas).existeMotocicleta(7, true);
        verify(fichas).guardar(7, new FichaAmpliada(2026, 150, "Manual", "Gasolina", null, 1), "rhuaman");
        assertEquals(guardada, resultado);
    }

    @Test
    void siOtraPersonaGuardoAntesRespondeConflictoYNoGuarda() {
        when(fichas.existeMotocicleta(eq(7L), anyBoolean())).thenReturn(true);
        when(fichas.buscar(7)).thenReturn(Optional.of(new Ficha(new FichaAmpliada(2025, null, null, null, null, 2),
            "Otra persona", OffsetDateTime.now())));

        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.guardar(7, new FichaAmpliada(2026, null, null, null, null, 1), "rhuaman"));

        assertEquals(ReglaNegocioException.Motivo.CONFLICTO, error.motivo());
        verify(fichas, never()).guardar(anyLong(), any(), any());
    }

    @Test
    void datosInvalidosNoTocanLaBase() {
        assertThrows(ReglaNegocioException.class,
            () -> servicio.guardar(7, new FichaAmpliada(1800, null, null, null, null, 0), "rhuaman"));
        assertThrows(ReglaNegocioException.class, () -> servicio.guardar(7, null, "rhuaman"));
        verifyNoInteractions(fichas);
    }
}
