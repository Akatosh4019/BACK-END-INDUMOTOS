package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: reportar una diferencia entre la moto y su ficha, y que Inventarios la resuelva. */
public interface DiferenciasUseCase {
    record Caso(long id, long motocicletaId, String chasis, String campo, String valorObservado,
        String descripcion, String estado, String reportante, OffsetDateTime reportadaEn,
        String valorAnterior, String valorCorregido, String fuente, String resolucion,
        String resolutor, OffsetDateTime resueltaEn) {}
    record Pagina(List<Caso> items, int pagina, long totalElementos) {}

    /**
     * @param estado PENDIENTE, RESUELTA o TODAS; quien no es de Inventarios solo ve los que
     * reportó.
     */
    Pagina listar(String actor, String estado, int pagina);

    void reportar(long motoId, String campo, String observado, String descripcion, String actor);

    void resolver(long casoId, String corregido, String fuente, String resolucion, String actor);
}
