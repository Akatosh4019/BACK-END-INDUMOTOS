package pe.indumotos.catalogo.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase.Datos;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase.Tipo;

/** Puerto de salida: tipos de moto. Crear y actualizar dan conflicto si el nombre ya existe. */
public interface TiposMotoRepository {
    List<Tipo> listar(boolean incluirInactivos);

    Optional<Tipo> buscar(long id);

    long crear(Datos datos);

    int actualizar(long id, Datos datos);
}
