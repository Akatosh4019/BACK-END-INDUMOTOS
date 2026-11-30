package pe.indumotos.seguridad.application.service;

import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.seguridad.application.port.out.PermisoRepository;
import pe.indumotos.seguridad.domain.PoliticaPermisos;

@Service
public class PermisoService {
    private final PermisoRepository repository;

    public PermisoService(PermisoRepository repository) { this.repository = repository; }

    public record PermisoEfectivo(String codigo, boolean porRol, String excepcion, boolean permitido) {}
    /**
     * Permisos efectivos de una cuenta. {@code modo} dice cómo se usa la sesión: TRABAJADOR (sistema normal)
     * o PANTALLA (Vitrina: sin menú, sin aviso de inactividad). Lo decide {@link PoliticaPermisos#modoSesion}.
     * {@code avisoSede}: motivo por el que la sede de la cuenta no cumple {@link PoliticaSedes} (null si la cumple).
     */
    public record Accesos(long usuarioId, String nombreUsuario, String rolCodigo,
        List<PermisoEfectivo> permisos, String modo, String avisoSede) {
        public Accesos(long usuarioId, String nombreUsuario, String rolCodigo, List<PermisoEfectivo> permisos) {
            this(usuarioId, nombreUsuario, rolCodigo, permisos, PoliticaPermisos.modoSesion(rolCodigo), null);
        }
    }

    public boolean permitido(String nombreUsuario, String codigo) {
        var cuenta = repository.buscarPorNombre(nombreUsuario);
        if (cuenta == null || !activa(cuenta)) return false;
        if ("ADMIN".equals(cuenta.rolCodigo())) return repository.existePermiso(codigo);
        return repository.asignaciones(cuenta.id()).stream()
            .filter(p -> p.codigo().equals(codigo))
            .findFirst().map(p -> efectivo(cuenta, p)).orElse(false);
    }

    public Accesos consultar(long usuarioId) {
        var cuenta = cuenta(usuarioId);
        return new Accesos(cuenta.id(), cuenta.nombreUsuario(), cuenta.rolCodigo(),
            repository.asignaciones(usuarioId).stream()
                .map(p -> new PermisoEfectivo(p.codigo(),
                    "ADMIN".equals(cuenta.rolCodigo()) || p.porRol(), p.excepcion(),
                    efectivo(cuenta, p))).toList(),
            PoliticaPermisos.modoSesion(cuenta.rolCodigo()),
            PoliticaSedes.validar(cuenta.rolCodigo(), repository.tiposSede(usuarioId)));
    }

    public Accesos consultarPropios(String nombreUsuario) {
        var cuenta = repository.buscarPorNombre(nombreUsuario);
        if (cuenta == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no encontrada");
        return consultar(cuenta.id());
    }

    @Transactional
    public Accesos cambiarRol(long usuarioId, String rolCodigo) {
        cuenta(usuarioId);
        String codigo = codigo(rolCodigo);
        if (!repository.existeRolActivo(codigo))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rol no válido o inactivo");
        // La sede actual debe cumplir la regla del rol nuevo (p. ej. Comercial: una tienda).
        String sedes = PoliticaSedes.validar(codigo, repository.tiposSede(usuarioId));
        if (sedes != null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, sedes + ". Ajusta su sede antes de cambiar el rol.");
        repository.cambiarRol(usuarioId, codigo);
        return consultar(usuarioId);
    }

    @Transactional
    public Accesos guardarExcepcion(long usuarioId, String permisoCodigo, String decision) {
        var cuenta = cuenta(usuarioId);
        String codigo = permiso(permisoCodigo);
        String valor = codigo(decision);
        if (!valor.equals("PERMITIR") && !valor.equals("DENEGAR"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Decisión no válida");
        if (valor.equals("DENEGAR") && cuenta.rolCodigo().equals("ADMIN"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El administrador conserva todos los permisos");
        // Las excepciones por cuenta siguen las mismas reglas que los roles (reservados, Vitrina fija…).
        String bloqueo = PoliticaPermisos.motivoBloqueo(cuenta.rolCodigo(), codigo);
        if (valor.equals("PERMITIR") && bloqueo != null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, bloqueo);
        repository.guardarExcepcion(usuarioId, codigo, valor);
        return consultar(usuarioId);
    }

    @Transactional
    public Accesos retirarExcepcion(long usuarioId, String permisoCodigo) {
        cuenta(usuarioId);
        repository.retirarExcepcion(usuarioId, permiso(permisoCodigo));
        return consultar(usuarioId);
    }

    private PermisoRepository.Cuenta cuenta(long id) {
        var cuenta = repository.buscarPorId(id);
        if (cuenta == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no encontrada");
        return cuenta;
    }

    private String permiso(String valor) {
        String codigo = codigo(valor);
        if (!repository.existePermiso(codigo))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso no válido");
        return codigo;
    }

    private String codigo(String valor) {
        if (valor == null || valor.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código obligatorio");
        return valor.trim().toUpperCase(Locale.ROOT);
    }

    private boolean efectivo(PermisoRepository.Cuenta cuenta, PermisoRepository.Asignacion p) {
        if (!activa(cuenta)) return false;
        if ("ADMIN".equals(cuenta.rolCodigo())) return true;
        if ("DENEGAR".equals(p.excepcion())) return false;
        // Defensa en profundidad: aunque una regla o un dato viejo lo asigne, lo bloqueado no se concede.
        if (PoliticaPermisos.motivoBloqueo(cuenta.rolCodigo(), p.codigo()) != null) return false;
        return "PERMITIR".equals(p.excepcion()) || p.porRol();
    }

    private boolean activa(PermisoRepository.Cuenta cuenta) {
        return "ACTIVO".equals(cuenta.estado()) && "ACTIVO".equals(cuenta.rolEstado());
    }

}
