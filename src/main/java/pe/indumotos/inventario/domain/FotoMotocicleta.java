package pe.indumotos.inventario.domain;

import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Reglas de una fotografía propia de la motocicleta: JPG o PNG reales, completos y legibles,
 * de hasta 5 MB y entre 200 y 6000 px por lado. Cada moto admite hasta {@link #MAXIMO} fotos vigentes.
 */
public final class FotoMotocicleta {
    public static final int MAXIMO = 3;
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int MIN_LADO = 200;
    private static final int MAX_LADO = 6000;

    private FotoMotocicleta() {}

    /** Valida la imagen y devuelve su tipo real ("image/jpeg" o "image/png"). */
    public static String validar(String mime, byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES)
            throw invalida("La foto debe pesar como máximo 5 MB.");
        boolean jpeg = bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff;
        boolean png = bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
        String real = jpeg ? "image/jpeg" : png ? "image/png" : null;
        if (real == null || (mime != null && !mime.isBlank() && !real.equals(mime.trim().toLowerCase(java.util.Locale.ROOT))))
            throw invalida("Usa una foto JPG o PNG.");
        try (var entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var lectores = entrada == null ? null : ImageIO.getImageReaders(entrada);
            if (lectores == null || !lectores.hasNext()) throw ilegible();
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                int ancho = lector.getWidth(0), alto = lector.getHeight(0);
                if (ancho < MIN_LADO || alto < MIN_LADO || ancho > MAX_LADO || alto > MAX_LADO)
                    throw invalida("La foto debe medir entre " + MIN_LADO + " y " + MAX_LADO + " px por lado.");
                // Se decodifica reducida para comprobar que está completa sin ocupar mucha memoria.
                ImageReadParam muestra = lector.getDefaultReadParam();
                int paso = Math.max(1, Math.max(ancho, alto) / 400);
                muestra.setSourceSubsampling(paso, paso, 0, 0);
                if (lector.read(0, muestra) == null) throw ilegible();
            } finally {
                lector.dispose();
            }
        } catch (ReglaNegocioException e) {
            throw e;
        } catch (Exception e) {
            throw ilegible();
        }
        return real;
    }

    /** Huella SHA-256 para no adjuntar dos veces la misma imagen. */
    public static String huella(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ReglaNegocioException ilegible() { return invalida("La foto está dañada o no se puede leer."); }

    private static ReglaNegocioException invalida(String mensaje) { return ReglaNegocioException.invalido(mensaje); }
}
