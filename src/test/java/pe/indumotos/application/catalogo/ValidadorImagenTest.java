package pe.indumotos.application.catalogo;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ValidadorImagenTest {
    private static byte[] png(int ancho, int alto) throws Exception {
        var salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB), "png", salida);
        return salida.toByteArray();
    }

    @Test
    void aceptaUnaImagenPngValida() throws Exception {
        byte[] imagen = png(400, 300);
        assertDoesNotThrow(() -> ValidadorImagen.validar("image/png", imagen.length, imagen));
    }

    @Test
    void rechazaFormatoTamanoYDimensionesInvalidas() throws Exception {
        byte[] imagen = png(400, 300);
        assertThrows(ResponseStatusException.class, () -> ValidadorImagen.validar("image/gif", imagen.length, imagen));
        assertThrows(ResponseStatusException.class,
            () -> ValidadorImagen.validar("image/png", ValidadorImagen.TAMANO_MAXIMO + 1, imagen));
        byte[] pequena = png(120, 120);
        var error = assertThrows(ResponseStatusException.class,
            () -> ValidadorImagen.validar("image/png", pequena.length, pequena));
        assertEquals(400, error.getStatusCode().value());
        byte[] basura = "no es una imagen".getBytes();
        assertThrows(ResponseStatusException.class, () -> ValidadorImagen.validar("image/jpeg", basura.length, basura));
    }
}
