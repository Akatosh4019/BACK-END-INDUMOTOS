package pe.indumotos.application.catalogo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Reglas comunes para imágenes del catálogo: JPG o PNG, hasta 3 MB y entre 200 y 5000 px por lado. */
public final class ValidadorImagen {
    public static final long TAMANO_MAXIMO = 3L * 1024 * 1024;

    private ValidadorImagen() {}

    public static void validar(String mime, long tamano, byte[] contenido) {
        if (!"image/jpeg".equals(mime) && !"image/png".equals(mime))
            throw invalida("Usa una imagen JPG o PNG");
        if (tamano < 1 || tamano > TAMANO_MAXIMO || contenido == null || contenido.length == 0)
            throw invalida("La imagen debe pesar como máximo 3 MB");
        try {
            var lectura = ImageIO.read(new ByteArrayInputStream(contenido));
            if (lectura == null || lectura.getWidth() < 200 || lectura.getHeight() < 200
                || lectura.getWidth() > 5000 || lectura.getHeight() > 5000)
                throw invalida("La imagen no es legible o tiene dimensiones inválidas");
        } catch (IOException e) {
            throw invalida("La imagen no es legible o tiene dimensiones inválidas");
        }
    }

    private static ResponseStatusException invalida(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
