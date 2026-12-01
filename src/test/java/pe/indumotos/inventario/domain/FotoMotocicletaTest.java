package pe.indumotos.inventario.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import pe.indumotos.shared.domain.ReglaNegocioException;

public class FotoMotocicletaTest {

    public static byte[] imagen(String formato, int ancho, int alto) throws Exception {
        var img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < ancho; x += 10) img.setRGB(x, x % alto, 0xffffff);
        var salida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, salida);
        return salida.toByteArray();
    }

    @Test
    void aceptaJpgYPngRealesYDevuelveSuTipo() throws Exception {
        assertEquals("image/jpeg", FotoMotocicleta.validar("image/jpeg", imagen("jpg", 640, 480)));
        assertEquals("image/png", FotoMotocicleta.validar("IMAGE/PNG", imagen("png", 300, 300)));
        // Sin tipo declarado se usa el real.
        assertEquals("image/png", FotoMotocicleta.validar(null, imagen("png", 300, 300)));
    }

    @Test
    void rechazaTipoFalsoDanadaVaciaOMedidasFueraDeRango() throws Exception {
        byte[] png = imagen("png", 300, 300);
        assertThrows(ReglaNegocioException.class, () -> FotoMotocicleta.validar("image/jpeg", png));
        assertThrows(ReglaNegocioException.class, () -> FotoMotocicleta.validar("image/gif", "GIF89a....".getBytes()));
        assertThrows(ReglaNegocioException.class, () -> FotoMotocicleta.validar("image/png", new byte[0]));
        assertThrows(ReglaNegocioException.class, () -> FotoMotocicleta.validar("image/png", Arrays.copyOf(png, 60)));
        var pequena = assertThrows(ReglaNegocioException.class, () -> FotoMotocicleta.validar("image/png", imagen("png", 100, 300)));
        assertTrue(pequena.getMessage().contains("200"));
        assertThrows(ReglaNegocioException.class,
            () -> FotoMotocicleta.validar("image/jpeg", new byte[FotoMotocicleta.MAX_BYTES + 1]));
    }

    @Test
    void laMismaImagenTieneLaMismaHuella() throws Exception {
        byte[] a = imagen("png", 300, 300);
        assertEquals(FotoMotocicleta.huella(a), FotoMotocicleta.huella(a.clone()));
        assertNotEquals(FotoMotocicleta.huella(a), FotoMotocicleta.huella(imagen("png", 301, 300)));
        assertEquals(64, FotoMotocicleta.huella(a).length());
    }
}
