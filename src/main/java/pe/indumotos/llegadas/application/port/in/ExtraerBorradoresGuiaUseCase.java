package pe.indumotos.llegadas.application.port.in;

import java.util.List;

/**
 * Caso de uso: leer las fotos de la guía (OCR) y sugerir los datos de cada moto, sin registrarlas.
 */
public interface ExtraerBorradoresGuiaUseCase {
    record Sugerencia(int pagina, String marca, String modelo, String color,
        String chasisCompleto, String numeroMotor, String dua, String itemDua) {}
    record Resultado(int fotosAnalizadas, List<Sugerencia> sugerencias) {}

    Resultado extraer(long llegadaId);
}
