package pe.indumotos.shared.application.port.out;

/**
 * Puerto de salida común: deja constancia de quién hace el cambio en curso.
 * Los triggers de bitácora de la base de datos leen este dato dentro de la misma transacción.
 */
public interface AuditoriaPort {
    void registrarActor(String actor);
}
