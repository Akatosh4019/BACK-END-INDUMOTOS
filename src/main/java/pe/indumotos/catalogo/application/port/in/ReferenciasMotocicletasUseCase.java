package pe.indumotos.catalogo.application.port.in;

import java.util.List;

/** Caso de uso: sugerencias de marcas, modelos y colores para escribir más rápido (no son existencias). */
public interface ReferenciasMotocicletasUseCase {
    record Referencias(List<String> marcas, List<String> modelos, List<String> colores) {}

    Referencias listar();
}
