package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.inventario.domain.ReferenciaCatalogo;

/** Caso de uso: consultar y corregir la ficha ampliada de una motocicleta (web y móvil). */
public interface FichaAmpliadaUseCase {

    /**
     * La ficha de la unidad, lo que el catálogo define para su modelo, sus fotos vigentes y quién la actualizó por última vez.
     * {@code aviso} explica si lo guardado ya no coincide con el catálogo (p. ej. tras cambiar el modelo).
     */
    record Ficha(FichaAmpliada datos, ReferenciaCatalogo catalogo, List<FotosMotocicletaUseCase.Foto> fotos,
                 String actualizadoPor, OffsetDateTime actualizadoEn, String aviso) {}

    /** Un guardado de la ficha: cómo quedó, quién lo hizo y cuándo. */
    record Cambio(FichaAmpliada datos, String actor, OffsetDateTime fecha) {}

    Ficha consultar(long motocicletaId);

    /** Guarda si {@code datos.version()} es la vigente; si otra persona guardó antes, responde conflicto. */
    Ficha guardar(long motocicletaId, FichaAmpliada datos, String actor);

    /** Guardados de la ficha, del más reciente al más antiguo. */
    List<Cambio> historial(long motocicletaId);
}
