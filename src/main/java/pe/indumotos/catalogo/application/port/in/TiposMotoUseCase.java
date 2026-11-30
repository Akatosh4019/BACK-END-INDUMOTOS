package pe.indumotos.catalogo.application.port.in;

import java.util.List;

/** Caso de uso: tipos de moto (Lineal, Scooter, Todo terreno…) que el cliente administra sin tocar el código. */
public interface TiposMotoUseCase {
    record Tipo(long id, String nombre, String icono, int orden, boolean activo, long modelos) {}
    record Datos(String nombre, String icono, Integer orden, Boolean activo) {}

    List<Tipo> listar(boolean incluirInactivos);

    Tipo crear(Datos datos);

    Tipo actualizar(long id, Datos datos);
}
