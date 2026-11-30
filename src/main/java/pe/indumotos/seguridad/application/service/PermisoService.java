package pe.indumotos.seguridad.application.service;

import pe.indumotos.seguridad.application.port.in.PermisosUseCase;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.trabajadores.domain.PoliticaSedes;
import pe.indumotos.seguridad.application.port.out.PermisoRepository;
import pe.indumotos.seguridad.domain.PoliticaPermisos;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class PermisoService implements PermisosUseCase {
    private final PermisoRepository repository;
    private final AuditoriaPort auditoria;

    public PermisoService(PermisoRepository repository, AuditoriaPort auditoria) {
        this.repository = repository;
        this.auditoria = auditoria;
    }

    @Override
    public boolean permitido(String nombreUsuario, String codigo) {
        var cuenta = repository.buscarPorNombre(nombreUsuario);
        if (cuenta == null || !activa(cuenta)) return false;
        if ("ADMIN".equals(cuenta.rolCodigo())) return repository.existePermiso(codigo);
        return repository.asignaciones(cuenta.id()).stream()
            .filter(p -> p.codigo().equals(codigo))
            .findFirst().map(p -> efectivo(cuenta, p)).orElse(false);
    }

    @Override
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

    @Override
    public Accesos consultarPropios(String nombreUsuario) {
        var cuenta = repository.buscarPorNombre(nombreUsuario);
        if (cuenta == null) throw ReglaNegocioException.noEncontrado("Cuenta no encontrada");
        return consultar(cuenta.id());
    }

    @Transactional
    @Override
    public Accesos cambiarRol(long usuarioId, String rolCodigo) {
        cuenta(usuarioId);
        String codigo = codigo(rolCodigo);
        if (!repository.existeRolActivo(codigo))
            throw ReglaNegocioException.invalido("Rol no válido o inactivo");
        // La sede actual debe cumplir la regla del rol nuevo (p. ej. Comercial: una tienda).
        String sedes = PoliticaSedes.validar(codigo, repository.tiposSede(usuarioId));
        if (sedes != null)
            throw ReglaNegocioException.invalido(sedes + ". Ajusta su sede antes de cambiar el rol.");
        repository.cambiarRol(usuarioId, codigo);
        return consultar(usuarioId);
    }

    @Transactional
    @Override
    public Accesos guardarExcepcion(long usuarioId, String permisoCodigo, String decision) {
        var cuenta = cuenta(usuarioId);
        String codigo = permiso(permisoCodigo);
        String valor = codigo(decision);
        if (!valor.equals("PERMITIR") && !valor.equals("DENEGAR"))
            throw ReglaNegocioException.invalido("Decisión no válida");
        if (valor.equals("DENEGAR") && cuenta.rolCodigo().equals("ADMIN"))
            throw ReglaNegocioException.invalido("El administrador conserva todos los permisos");
        // Las excepciones por cuenta siguen las mismas reglas que los roles (reservados, Vitrina fija…).
        String bloqueo = PoliticaPermisos.motivoBloqueo(cuenta.rolCodigo(), codigo);
        if (valor.equals("PERMITIR") && bloqueo != null)
            throw ReglaNegocioException.prohibido(bloqueo);
        repository.guardarExcepcion(usuarioId, codigo, valor);
        return consultar(usuarioId);
    }

    @Transactional
    @Override
    public Accesos retirarExcepcion(long usuarioId, String permisoCodigo) {
        cuenta(usuarioId);
        repository.retirarExcepcion(usuarioId, permiso(permisoCodigo));
        return consultar(usuarioId);
    }

    /** Cambio hecho por Administración: queda en la bitácora con su nombre. */
    @Transactional
    @Override
    public Accesos cambiarRol(long usuarioId, String rolCodigo, String actor) {
        auditoria.registrarActor(actor);
        return cambiarRol(usuarioId, rolCodigo);
    }

    @Transactional
    @Override
    public Accesos guardarExcepcion(long usuarioId, String permisoCodigo, String decision, String actor) {
        auditoria.registrarActor(actor);
        return guardarExcepcion(usuarioId, permisoCodigo, decision);
    }

    @Transactional
    @Override
    public Accesos retirarExcepcion(long usuarioId, String permisoCodigo, String actor) {
        auditoria.registrarActor(actor);
        return retirarExcepcion(usuarioId, permisoCodigo);
    }

    private PermisoRepository.Cuenta cuenta(long id) {
        var cuenta = repository.buscarPorId(id);
        if (cuenta == null) throw ReglaNegocioException.noEncontrado("Cuenta no encontrada");
        return cuenta;
    }

    private String permiso(String valor) {
        String codigo = codigo(valor);
        if (!repository.existePermiso(codigo))
            throw ReglaNegocioException.invalido("Permiso no válido");
        return codigo;
    }

    private String codigo(String valor) {
        if (valor == null || valor.isBlank())
            throw ReglaNegocioException.invalido("Código obligatorio");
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
