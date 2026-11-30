package pe.indumotos.seguridad.application.port.in;

import java.util.List;
import pe.indumotos.seguridad.domain.PoliticaPermisos;
import pe.indumotos.trabajadores.domain.PoliticaSedes;

/** Puerto de entrada: permisos efectivos de cada cuenta, su rol y sus excepciones. */
public interface PermisosUseCase {
    record PermisoEfectivo(String codigo, boolean porRol, String excepcion, boolean permitido) {}

    /**
     * Permisos efectivos de una cuenta. {@code modo} dice cómo se usa la sesión: TRABAJADOR (sistema normal)
     * o PANTALLA (Vitrina: sin menú, sin aviso de inactividad). Lo decide {@link PoliticaPermisos#modoSesion}.
     * {@code avisoSede}: motivo por el que la sede de la cuenta no cumple {@link PoliticaSedes} (null si la cumple).
     */
    record Accesos(long usuarioId, String nombreUsuario, String rolCodigo,
        List<PermisoEfectivo> permisos, String modo, String avisoSede) {
        public Accesos(long usuarioId, String nombreUsuario, String rolCodigo, List<PermisoEfectivo> permisos) {
            this(usuarioId, nombreUsuario, rolCodigo, permisos, PoliticaPermisos.modoSesion(rolCodigo), null);
        }
    }

    boolean permitido(String nombreUsuario, String codigo);

    Accesos consultar(long usuarioId);

    Accesos consultarPropios(String nombreUsuario);

    Accesos cambiarRol(long usuarioId, String rolCodigo);

    Accesos guardarExcepcion(long usuarioId, String permisoCodigo, String decision);

    Accesos retirarExcepcion(long usuarioId, String permisoCodigo);

    Accesos cambiarRol(long usuarioId, String rolCodigo, String actor);

    Accesos guardarExcepcion(long usuarioId, String permisoCodigo, String decision, String actor);

    Accesos retirarExcepcion(long usuarioId, String permisoCodigo, String actor);
}
