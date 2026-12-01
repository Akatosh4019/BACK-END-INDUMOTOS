package pe.indumotos.llegadas.adapter.out.ocr;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;
import pe.indumotos.llegadas.application.port.out.LectorTextoGuia;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Lector OCR con Tesseract (español), instalado en el contenedor del backend. */
@Component
public class TesseractLectorGuia implements LectorTextoGuia {
    @Override
    public String leer(String tipoMime, byte[] contenido) {
        Path temporal = null;
        Process proceso = null;
        try {
            temporal = Files.createTempFile(
                    "indumotos-guia-", "." + ("image/png".equals(tipoMime) ? "png" : "jpg"));
            Files.write(temporal, contenido);
            proceso = new ProcessBuilder("tesseract", temporal.toString(), "stdout", "-l", "spa")
                    .redirectErrorStream(true)
                    .start();
            if (!proceso.waitFor(30, TimeUnit.SECONDS)) {
                proceso.destroyForcibly();
                throw ReglaNegocioException.noDisponible(
                        "La lectura de la guía tardó demasiado. Inténtalo de nuevo.");
            }
            byte[] salida = proceso.getInputStream().readNBytes(1_000_001);
            if (proceso.exitValue() != 0 || salida.length > 1_000_000)
                throw ReglaNegocioException.noProcesable(
                        "No se pudo leer el texto de una foto de la guía.");
            return new String(salida, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw ReglaNegocioException.noDisponible(
                    "El lector de guías no está disponible.", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw ReglaNegocioException.noDisponible("Se interrumpió la lectura de la guía.", ex);
        } finally {
            if (proceso != null && proceso.isAlive()) proceso.destroyForcibly();
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
