package pe.indumotos.inventario.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase.Foto;
import pe.indumotos.inventario.application.port.out.FotosMotocicletaRepository;
import pe.indumotos.inventario.domain.FotoMotocicleta;
import pe.indumotos.inventario.domain.FotoMotocicletaTest;
import pe.indumotos.shared.domain.ReglaNegocioException;

class FotosMotocicletaServiceTest {
    private final FotosMotocicletaRepository fotos = mock(FotosMotocicletaRepository.class);
    private final FotosMotocicletaService servicio = new FotosMotocicletaService(fotos);

    private static Foto foto(long id) { return new Foto(id, "image/jpeg", 1000, OffsetDateTime.now(), "Rosa Huamán Torres"); }

    @Test
    void adjuntaLaFotoConSuTipoRealYSuHuella() throws Exception {
        byte[] png = FotoMotocicletaTest.imagen("png", 300, 300);
        when(fotos.existeMotocicleta(7, true)).thenReturn(true);
        when(fotos.listar(7)).thenReturn(List.of(foto(1)));
        servicio.agregar(7, "image/png", png, "rhuaman");
        verify(fotos).guardar(7, "image/png", png, FotoMotocicleta.huella(png), "rhuaman");
    }

    @Test
    void noPasaDeTresFotos() throws Exception {
        when(fotos.existeMotocicleta(7, true)).thenReturn(true);
        when(fotos.listar(7)).thenReturn(List.of(foto(1), foto(2), foto(3)));
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.agregar(7, "image/png", FotoMotocicletaTest.imagen("png", 300, 300), "rhuaman"));
        assertEquals(ReglaNegocioException.Motivo.CONFLICTO, error.motivo());
        assertTrue(error.getMessage().contains("3 fotos"));
        verify(fotos, never()).guardar(anyLong(), any(), any(), any(), any());
    }

    @Test
    void noAdjuntaDosVecesLaMismaImagen() throws Exception {
        when(fotos.existeMotocicleta(7, true)).thenReturn(true);
        when(fotos.listar(7)).thenReturn(List.of());
        when(fotos.existeHuella(eq(7L), any())).thenReturn(true);
        var error = assertThrows(ReglaNegocioException.class,
            () -> servicio.agregar(7, "image/png", FotoMotocicletaTest.imagen("png", 300, 300), "rhuaman"));
        assertEquals("Esta foto ya está adjunta a la moto.", error.getMessage());
        verify(fotos, never()).guardar(anyLong(), any(), any(), any(), any());
    }

    @Test
    void unaImagenInvalidaNoTocaLaBase() {
        assertThrows(ReglaNegocioException.class, () -> servicio.agregar(7, "image/png", new byte[] {1, 2, 3}, "rhuaman"));
        verifyNoInteractions(fotos);
    }

    @Test
    void quitarUnaFotoInexistenteResponde404() {
        when(fotos.existeMotocicleta(7, true)).thenReturn(true);
        when(fotos.quitar(7, 9, "rhuaman")).thenReturn(false);
        var error = assertThrows(ReglaNegocioException.class, () -> servicio.quitar(7, 9, "rhuaman"));
        assertEquals(ReglaNegocioException.Motivo.NO_ENCONTRADO, error.motivo());
        assertThrows(ReglaNegocioException.class, () -> servicio.quitar(8, 1, "rhuaman")); // moto inexistente
    }

    @Test
    void entregaElContenidoOResponde404() {
        when(fotos.contenido(7, 1)).thenReturn(Optional.of(new pe.indumotos.inventario.application.port.in
            .FotosMotocicletaUseCase.Contenido("image/png", new byte[] {1})));
        assertEquals("image/png", servicio.contenido(7, 1).mime());
        assertThrows(ReglaNegocioException.class, () -> servicio.contenido(7, 2));
    }
}
