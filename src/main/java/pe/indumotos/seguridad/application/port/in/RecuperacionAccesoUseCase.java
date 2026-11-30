package pe.indumotos.seguridad.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: recuperar el acceso con aprobación de Administración y contraseña temporal. */
public interface RecuperacionAccesoUseCase {
    record Pendiente(long id, String nombreCompleto, String nombreUsuario, String rolCodigo, OffsetDateTime solicitadaEn) {}
    /** Contraseña temporal para entregar en persona. */
    record Aprobacion(String claveTemporal) {}

    /** Demasiadas solicitudes desde esa cuenta o equipo en la última hora. */
    class DemasiadasSolicitudes extends RuntimeException {
        public DemasiadasSolicitudes() { super("Demasiadas solicitudes"); }
    }

    /** "¿Olvidaste tu contraseña?". No revela si la cuenta existe: siempre termina igual. */
    void solicitar(String usuario, String documento, String ip);

    List<Pendiente> pendientes();

    Aprobacion aprobar(long idSolicitud, String actor);

    void rechazar(long idSolicitud, String actor, String motivo);
}
