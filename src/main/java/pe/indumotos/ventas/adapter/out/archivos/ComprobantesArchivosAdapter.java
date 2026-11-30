package pe.indumotos.ventas.adapter.out.archivos;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Component;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Archivo;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.ArchivoRecibido;
import pe.indumotos.ventas.application.port.out.ArchivosPort;

/**
 * Adaptador de salida: revisa el contenido real de los comprobantes. Un PDF debe empezar con "%PDF-"; una imagen se
 * decodifica y se vuelve a codificar (JPG o PNG, hasta 20 megapíxeles), lo que descarta datos ocultos.
 */
@Component
public class ComprobantesArchivosAdapter implements ArchivosPort {
    private static final String INVALIDO = "Sube imágenes JPG, PNG o documentos PDF válidos, de hasta 5 MB.";

    @Override
    public Archivo normalizar(ArchivoRecibido f) {
        if (f == null || f.contenido() == null || f.contenido().length == 0 || f.contenido().length > AdjuntosVentaUseCase.TAMANO_MAXIMO)
            throw ReglaNegocioException.invalido("Cada archivo debe pesar como máximo 5 MB y no estar vacío.");
        String nombre = Optional.ofNullable(f.nombre()).orElse("comprobante").replaceAll("[\\\\/\\p{Cntrl}]", "_");
        if (nombre.length() > 180) nombre = nombre.substring(nombre.length() - 180);
        byte[] bytes = f.contenido();
        if ("application/pdf".equals(f.tipo()) && bytes.length > 5
            && new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-"))
            return new Archivo(nombre, "application/pdf", bytes);
        try {
            return reescribirImagen(nombre, bytes);
        } catch (IOException | RuntimeException e) {
            throw ReglaNegocioException.invalido(INVALIDO);
        }
    }

    private static Archivo reescribirImagen(String nombre, byte[] bytes) throws IOException {
        try (var flujo = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var lectores = ImageIO.getImageReaders(flujo);
            if (!lectores.hasNext()) throw new IOException("Formato desconocido");
            var lector = lectores.next();
            try {
                lector.setInput(flujo);
                String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("png", "jpeg", "jpg").contains(formato) || (long) lector.getWidth(0) * lector.getHeight(0) > 20_000_000)
                    throw new IOException("Imagen no admitida");
                boolean png = formato.equals("png");
                var salida = new ByteArrayOutputStream();
                ImageIO.write(lector.read(0), png ? "png" : "jpg", salida);
                byte[] limpia = salida.toByteArray();
                if (limpia.length > AdjuntosVentaUseCase.TAMANO_MAXIMO) throw new IOException("Imagen muy pesada");
                return new Archivo(nombre, png ? "image/png" : "image/jpeg", limpia);
            } finally {
                lector.dispose();
            }
        }
    }
}
