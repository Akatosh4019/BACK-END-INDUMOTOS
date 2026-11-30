package pe.indumotos.seguridad.application.service;

import org.springframework.stereotype.Service;
import pe.indumotos.seguridad.application.port.in.AccesoCuentaUseCase;
import pe.indumotos.seguridad.application.port.out.CuentaAccesoRepository;
import pe.indumotos.seguridad.domain.PoliticaClave;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class AccesoCuenta implements AccesoCuentaUseCase {
    private final CuentaAccesoRepository cuentas;

    public AccesoCuenta(CuentaAccesoRepository cuentas) { this.cuentas = cuentas; }

    @Override
    public Long confirmarIngreso(String nombreUsuario) {
        // La contraseña inicial o temporal que entregó Administración deja de servir si venció sin reemplazarse.
        cuentas.estadoClave(nombreUsuario).ifPresent(estado -> {
            if (PoliticaClave.cambioPendiente(estado.debeCambiar(), estado.rolCodigo()) && PoliticaClave.vencida(estado.vence()))
                throw ReglaNegocioException.prohibido(PoliticaClave.MENSAJE_VENCIDA);
        });
        return cuentas.versionSesion(nombreUsuario);
    }
}
