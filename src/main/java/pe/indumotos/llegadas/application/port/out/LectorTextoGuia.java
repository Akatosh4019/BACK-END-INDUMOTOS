package pe.indumotos.llegadas.application.port.out;

/** Puerto de salida: reconocimiento de texto (OCR) de una foto de la guía. */
public interface LectorTextoGuia {
    /** Texto reconocido; no disponible o no procesable si el lector falla. */
    String leer(String tipoMime, byte[] contenido);
}
