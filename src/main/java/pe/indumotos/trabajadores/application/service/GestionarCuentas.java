package pe.indumotos.trabajadores.application.service;

import pe.indumotos.trabajadores.application.port.in.GestionarCuentasUseCase;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.seguridad.application.port.in.PermisosUseCase;
import pe.indumotos.trabajadores.application.port.out.CuentaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * HU-16: desactivar o reactivar cuentas sin borrar su historial.
 * HU-17: consultar una cuenta con su estado, rol, permisos efectivos y cambios de estado.
 */
@Service
public class GestionarCuentas implements GestionarCuentasUseCase {
    public static final String ACTIVO = "ACTIVO";
    public static final String INACTIVO = "INACTIVO";
    private static final int MAX_MOTIVO = 500;

    private final CuentaRepository cuentas;
    private final PermisosUseCase permisos;

    public GestionarCuentas(CuentaRepository cuentas, PermisosUseCase permisos) {
        this.cuentas = cuentas;
        this.permisos = permisos;
    }

    @Override
    public Detalle consultar(long id) {
        var cuenta = cuentas.buscar(id);
        if (cuenta == null) throw ReglaNegocioException.noEncontrado("Cuenta no encontrada");
        var accesos = permisos.consultar(id).permisos();
        var historial = cuentas.historial(id);
        return new Detalle(cuenta.id(), cuenta.nombreCompleto(), cuenta.nombreUsuario(), cuenta.rolCodigo(),
            cuenta.rolNombre(), cuenta.estado(), cuenta.tiendaNombre(), cuenta.creadoEn(), cuenta.actualizadoEn(),
            accesos.stream().filter(PermisosUseCase.PermisoEfectivo::permitido)
                .map(PermisosUseCase.PermisoEfectivo::codigo).toList(),
            accesos.stream().filter(p -> p.excepcion() != null).toList(),
            historial.isEmpty() ? null : historial.getFirst());
    }

    @Override
    public List<GestionarCuentasUseCase.EventoEstado> historial(long id) {
        if (cuentas.buscar(id) == null) throw ReglaNegocioException.noEncontrado("Cuenta no encontrada");
        return cuentas.historial(id);
    }

    @Transactional
    @Override
    public Detalle cambiarEstado(long id, String estadoSolicitado, String motivo, String actor) {
        String estado = estado(estadoSolicitado);
        String razon = motivo(motivo);
        Long actorId = cuentas.idActivoPorNombre(actor);
        if (actorId == null) throw ReglaNegocioException.prohibido("Cuenta del administrador inactiva");
        var cuenta = cuentas.bloquear(id);
        if (cuenta == null) throw ReglaNegocioException.noEncontrado("Cuenta no encontrada");
        if (cuenta.estado().equals(estado))
            throw ReglaNegocioException.conflicto(estado.equals(ACTIVO) ? "La cuenta ya está activa" : "La cuenta ya está inactiva");
        if (estado.equals(INACTIVO)) {
            if (actorId == cuenta.id())
                throw ReglaNegocioException.conflicto("No puedes desactivar tu propia cuenta");
            if ("ADMIN".equals(cuenta.rolCodigo()) && cuentas.administradoresActivos() <= 1)
                throw ReglaNegocioException.conflicto("Debe quedar al menos un administrador activo");
        }
        cuentas.cambiarEstado(id, estado);
        cuentas.registrarEvento(id, cuenta.estado(), estado, razon, actorId);
        return consultar(id);
    }

    private String estado(String valor) {
        String estado = valor == null ? "" : valor.trim().toUpperCase(Locale.ROOT);
        if (!estado.equals(ACTIVO) && !estado.equals(INACTIVO))
            throw ReglaNegocioException.invalido("Estado no válido: usa ACTIVO o INACTIVO");
        return estado;
    }

    private String motivo(String valor) {
        if (valor == null || valor.isBlank())
            throw ReglaNegocioException.invalido("Escribe el motivo del cambio");
        String motivo = valor.trim();
        if (motivo.length() > MAX_MOTIVO)
            throw ReglaNegocioException.invalido("El motivo admite hasta 500 caracteres");
        return motivo;
    }
}
