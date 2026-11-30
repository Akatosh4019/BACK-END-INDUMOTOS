package pe.indumotos.catalogo.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import pe.indumotos.catalogo.application.port.in.CatalogoMotocicletasUseCase.Opcion;
import pe.indumotos.catalogo.application.port.in.ReferenciasMotocicletasUseCase.Referencias;

/** Puerto de salida: combinaciones marca–modelo–color (catalogo_motocicleta) y referencias de la empresa. */
public interface CombinacionesRepository {
    List<Opcion> listarDeModelosActivos();

    /** @return id de la combinación nueva, o vacío si ya existía. */
    Optional<Long> agregar(String marca, String modelo, String color, String usuario);

    void asegurarModelo(String marca, String modelo);

    Optional<Opcion> cambiarEstado(long id, boolean activo, String usuario);

    /** Referencias transcritas de las hojas de la empresa. */
    Referencias referenciasEmpresa();

    /** Marca, modelo y color de las combinaciones activas y de las motos reales (sin los ejemplos demo). */
    void enUso(Consumer<String[]> combinacion);
}
