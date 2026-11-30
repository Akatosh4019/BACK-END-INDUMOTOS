package pe.indumotos.trabajadores.application.port.out;

import java.util.List;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase.Sede;

/** Puerto de salida: sede del trabajador (usuario_sede) y tienda de venta (usuario_tienda). */
public interface SedesRepository {
    List<Sede> sedes(long usuarioId);

    boolean existeUsuario(long usuarioId);

    /** Bloquea al trabajador activo y devuelve su rol, o null. */
    String bloquearRol(long usuarioId);

    /** Tipo de la ubicación activa, o null si no existe o está inactiva. */
    String tipoDeSede(long sedeId);

    void quitarSedes(long usuarioId);

    void quitarTienda(long usuarioId);

    void asignarSede(long usuarioId, long sedeId, String actor);

    void asignarTienda(long usuarioId, long tiendaId, String actor);
}
