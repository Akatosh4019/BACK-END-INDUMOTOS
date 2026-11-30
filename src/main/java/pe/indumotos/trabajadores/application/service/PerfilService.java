package pe.indumotos.trabajadores.application.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.seguridad.application.port.in.SesionesUseCase;
import pe.indumotos.seguridad.domain.PoliticaClave;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.shared.security.IntentosLogin;
import pe.indumotos.trabajadores.application.port.in.PerfilUseCase;
import pe.indumotos.trabajadores.application.port.out.PerfilRepository;
import pe.indumotos.trabajadores.application.port.out.PerfilRepository.CuentaClave;
import pe.indumotos.trabajadores.domain.DatosTrabajador;

/**
 * "Mi perfil": datos de la propia cuenta, teléfono y contraseña.
 * Los datos de identidad (nombre, documento, correo, usuario, rol y tienda) los gestiona Administración
 * desde Trabajadores; aquí la persona solo actualiza su teléfono y su contraseña.
 */
@Service
public class PerfilService implements PerfilUseCase {
    private final PerfilRepository cuentas;
    private final AuditoriaPort auditoria;
    private final SesionesUseCase sesiones;
    private final PasswordEncoder encoder;
    /** Mismo límite de intentos que el inicio de sesión: protege la contraseña actual aunque haya una sesión abierta. */
    private IntentosLogin intentos = new IntentosLogin();

    public PerfilService(PerfilRepository cuentas, AuditoriaPort auditoria, SesionesUseCase sesiones,
                         PasswordEncoder encoder) {
        this.cuentas = cuentas;
        this.auditoria = auditoria;
        this.sesiones = sesiones;
        this.encoder = encoder;
    }

    @Autowired(required = false)
    void setIntentos(IntentosLogin intentos) { this.intentos = intentos; }

    @Override
    @Transactional(readOnly = true)
    public Perfil consultar(String actor) {
        return cuentas.perfil(actor).orElseThrow(() -> ReglaNegocioException.noEncontrado("Cuenta no disponible"));
    }

    /** Rol de la cuenta activa que hace la petición (404 si ya no está disponible). */
    String rolDe(String actor) {
        String rol = cuentas.rolActivo(actor);
        if (rol == null) throw ReglaNegocioException.noEncontrado("Cuenta no disponible");
        return rol;
    }

    @Override
    public boolean esCuentaCompartida(String actor) {
        return PoliticaClave.esCuentaCompartida(rolDe(actor));
    }

    /**
     * Cambia la propia contraseña (también reemplaza la temporal o inicial que entregó Administración).
     * Exige la política única, que no contenga el nombre ni el usuario y que sea distinta de la actual.
     * Queda en la bitácora sin guardar la contraseña y cierra las sesiones abiertas.
     */
    @Override
    @Transactional
    public void cambiarClave(String actor, String claveActual, String claveNueva) {
        // La cuenta compartida de Vitrina no tiene dueño: si cualquiera la cambiara, dejaría fuera a toda la tienda.
        if (PoliticaClave.esCuentaCompartida(rolDe(actor)))
            throw ReglaNegocioException.prohibido("La contraseña de una cuenta compartida la cambia Administración desde Trabajadores");
        CuentaClave cuenta = verificarClave(actor, claveActual);
        if (cuenta.debeCambiarClave() && PoliticaClave.vencida(cuenta.claveTemporalVence()))
            throw ReglaNegocioException.prohibido(PoliticaClave.MENSAJE_VENCIDA);
        PoliticaClave.validar(claveNueva, cuenta.nombreUsuario(), cuenta.nombreCompleto());
        if (encoder.matches(claveNueva, cuenta.claveHash()))
            throw ReglaNegocioException.invalido("La contraseña nueva debe ser distinta de la actual");
        cuentas.guardarClave(cuenta.id(), encoder.encode(claveNueva));
        cuentas.registrarCambioDeClave(cuenta.id(), actor);
    }

    /**
     * El teléfono es un dato de contacto que no otorga permisos: se actualiza con la sesión vigente,
     * sin pedir la contraseña. El cambio queda en la bitácora (trigger de V34) con su autor.
     */
    @Override
    @Transactional
    public Perfil cambiarTelefono(String actor, String telefono) {
        long id = cuentas.bloquear(actor).orElseThrow(() -> ReglaNegocioException.noEncontrado("Cuenta no disponible"));
        auditoria.registrarActor(actor);
        cuentas.guardarTelefono(id, celularPeruano(telefono));
        return consultar(actor);
    }

    @Override
    public int cerrarOtrasSesiones(String actor, String sesionActual) {
        if (esCuentaCompartida(actor))
            throw ReglaNegocioException.prohibido("Las sesiones de una cuenta compartida las gestiona Administración");
        return sesiones.cerrarOtras(actor, sesionActual);
    }

    /** Misma regla que Trabajadores (DatosTrabajador.telefonoObligatorio): celular peruano; se puede cambiar, pero no quitar. */
    static String celularPeruano(String telefono) { return DatosTrabajador.telefonoObligatorio(telefono); }

    private CuentaClave verificarClave(String actor, String claveActual) {
        if (claveActual == null || claveActual.isBlank())
            throw ReglaNegocioException.invalido("Escribe tu contraseña actual");
        intentos.comprobar(actor, null);
        CuentaClave cuenta = cuentas.bloquearParaClave(actor)
            .orElseThrow(() -> ReglaNegocioException.noEncontrado("Cuenta no disponible"));
        if (!encoder.matches(claveActual, cuenta.claveHash())) {
            intentos.registrarFallo(actor, null);
            throw ReglaNegocioException.invalido("La contraseña actual no coincide");
        }
        intentos.registrarExito(actor);
        return cuenta;
    }
}
