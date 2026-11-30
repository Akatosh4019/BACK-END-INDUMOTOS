package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import pe.indumotos.inventario.domain.FichaAmpliada;

/** Caso de uso: consultar y corregir la ficha ampliada de una motocicleta (web y móvil). */
public interface FichaAmpliadaUseCase {

    /** La ficha con quién la actualizó por última vez (ambos null si aún no se registró). */
    record Ficha(FichaAmpliada datos, String actualizadoPor, OffsetDateTime actualizadoEn) {}

    Ficha consultar(long motocicletaId);

    /** Guarda si {@code datos.version()} es la vigente; si otra persona guardó antes, responde conflicto. */
    Ficha guardar(long motocicletaId, FichaAmpliada datos, String actor);
}
