package pe.indumotos.trabajadores.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.FichaTrabajador;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.UsuarioListado;

/** Puerto de salida: cuentas de los trabajadores. */
public interface TrabajadoresRepository {
    boolean existeUsuario(String nombreUsuario);

    record RolActivo(String codigo, String nombre, String descripcion) {}
    record Filtro(String texto, String rol, String estado, long sede) {}
    record CuentaClave(String nombreUsuario, String rolCodigo, String nombreCompleto) {}
    record Alta(long rolId, String nombreCompleto, String nombreUsuario, String claveHash, String tipoDocumento,
        String documento, String telefono, String correo, String creador, boolean debeCambiarClave,
        OffsetDateTime claveTemporalVence) {}
    /** Registro de la bitácora antes de deducir su origen. */
    record CambioClave(OffsetDateTime fecha, String actor, String origen) {}

    List<RolActivo> rolesActivos();

    Long idRolActivo(String codigo);

    long contar(Filtro filtro);

    List<UsuarioListado> listar(Filtro filtro, int limite, long desde);

    /** @return id de la cuenta nueva; conflicto si el usuario o el documento ya existen. */
    long crear(Alta alta);

    CuentaClave bloquearParaClave(long id);

    void asignarClaveTemporal(long id, String claveHash, boolean debeCambiar, OffsetDateTime vence);

    void registrarClaveDeAdministracion(long id, String actor);

    String nombreUsuario(long id);

    List<CambioClave> cambiosDeClave(long id, int limite);

    FichaTrabajador ficha(long id);

    /** Bloquea la cuenta y devuelve su usuario actual, o null. */
    String bloquearUsuario(long id);

    /** @param cerrarSesiones si cambió el nombre de usuario. Conflicto si el usuario o el documento ya existen. */
    void actualizarDatos(long id, String nombreCompleto, String nombreUsuario, String tipoDocumento, String documento,
                         String telefono, String correo, boolean cerrarSesiones);
}
