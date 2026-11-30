package pe.indumotos.solicitudes.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: despachar las motos preparadas a la tienda y confirmar su recepción. */
public interface GestionarEnviosUseCase {
    record Envio(long motocicletaId, String chasis, String origen, String destino,
        String estado, OffsetDateTime despachadoEn, OffsetDateTime recibidoEn) {}

    List<Envio> listar(long solicitudId);

    /** Envío en tránsito de la moto, o null. */
    Envio activoDeMotocicleta(long motocicletaId);

    List<Envio> despachar(long solicitudId, String usuario);

    List<Envio> recibir(long solicitudId, long motocicletaId, String usuario);
}
