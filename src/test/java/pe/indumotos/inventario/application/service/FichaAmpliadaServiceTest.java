package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase.Cambio;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository;
import pe.indumotos.inventario.application.port.out.FichaAmpliadaRepository.Guardada;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.inventario.domain.ReferenciaCatalogo;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FichaAmpliadaServiceTest {
    private static final ReferenciaCatalogo CB190 = ReferenciaCatalogo.de("COMBUSTION", 184, "Mecánica de 5 velocidades");
    private final FichaAmpliadaRepository fichas = mock(FichaAmpliadaRepository.class);
    private final pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository fotos =
        mock(pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository.class);
    private final FichaAmpliadaService servicio = new FichaAmpliadaService(fichas, fotos,
        Clock.fixed(Instant.parse("2026-11-30T15:00:00Z"), ZoneId.of("America/Lima")));

    private void existe(ReferenciaCatalogo referencia) {
        when(fichas.existeMotocicleta(eq(7L), anyBoolean())).thenReturn(true);
        when(fichas.referencia(7)).thenReturn(referencia);
    }

    @Test
    void unaMotoSinFichaDevuelveLaFichaVaciaConLaReferenciaDelCatalogo() {
        existe(CB190);
        when(fichas.buscar(7)).thenReturn(Optional.empty());
        var ficha = servicio.consultar(7);
        assertEquals(FichaAmpliada.vacia(), ficha.datos());
        assertEquals(184, ficha.catalogo().cilindrada());
        assertNull(ficha.actualizadoPor());
        assertNull(ficha.aviso());
    }

    @Test
    void unaMotoInexistenteResponde404() {
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.consultar(99));
        assertEquals(ReglaNegocioException.Motivo.NO_ENCONTRADO, error.motivo());
        assertThrows(ReglaNegocioException.class, () -> servicio.historial(99));
        verify(fichas, never()).buscar(anyLong());
    }

    @Test
    void avisaSiLoGuardadoYaNoCoincideConElCatalogo() {
        existe(CB190);
        when(fichas.buscar(7)).thenReturn(Optional.of(new Guardada(new FichaAmpliada(2026, 150, null, null, null, 1),
            "Rosa Huamán Torres", OffsetDateTime.now())));
        assertTrue(servicio.consultar(7).aviso().contains("184 cc"));
    }

    @Test
    void guardaLimpioYSubeLaVersion() {
        existe(CB190);
        var guardada = new Guardada(new FichaAmpliada(2026, 184, "Manual", "Gasolina", null, 1), "Rosa Huamán Torres",
            OffsetDateTime.parse("2026-11-30T10:00:00-05:00"));
        when(fichas.buscar(7)).thenReturn(Optional.empty(), Optional.of(guardada));

        var resultado = servicio.guardar(7, new FichaAmpliada(2026, 184, "manual", "gasolina", " ", 0), "rhuaman");

        verify(fichas).existeMotocicleta(7, true);
        verify(fichas).guardar(7, new FichaAmpliada(2026, 184, "Manual", "Gasolina", null, 1), "rhuaman");
        assertEquals(guardada.datos(), resultado.datos());
        assertEquals("Rosa Huamán Torres", resultado.actualizadoPor());
    }

    @Test
    void noGuardaLoQueContradiceAlCatalogo() {
        existe(CB190);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.guardar(7, new FichaAmpliada(null, 150, null, null, null, 0), "rhuaman"));
        assertEquals(ReglaNegocioException.Motivo.INVALIDO, error.motivo());
        assertTrue(error.getMessage().contains("184 cc"));
        verify(fichas, never()).guardar(anyLong(), any(), any());
    }

    @Test
    void elAnioMaximoEsElSiguienteAlActual() {
        existe(ReferenciaCatalogo.vacia());
        when(fichas.buscar(7)).thenReturn(Optional.empty());
        assertThrows(ReglaNegocioException.class,
            () -> servicio.guardar(7, new FichaAmpliada(2028, null, null, null, null, 0), "rhuaman"));
        assertDoesNotThrow(() -> servicio.guardar(7, new FichaAmpliada(2027, null, null, null, null, 0), "rhuaman"));
    }

    @Test
    void siOtraPersonaGuardoAntesRespondeConflictoYNoGuarda() {
        existe(ReferenciaCatalogo.vacia());
        when(fichas.buscar(7)).thenReturn(Optional.of(new Guardada(new FichaAmpliada(2025, null, null, null, null, 2),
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

    @Test
    void entregaElHistorialConUnLimite() {
        existe(CB190);
        var cambio = new Cambio(new FichaAmpliada(2026, null, null, null, null, 1), "Rosa Huamán Torres", OffsetDateTime.now());
        when(fichas.historial(7, 50)).thenReturn(List.of(cambio));
        assertEquals(List.of(cambio), servicio.historial(7));
    }
}
