package pe.indumotos.llegadas.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase.ImagenNueva;

/**
 * Caso de uso: retirar una guía por error (papelera de 30 días), restaurarla o corregir sus fotos.
 */
public interface CorregirLlegadaUseCase {
    record EnPapelera(long id, String numeroGuia, OffsetDateTime eliminadoEn,
        String eliminadoPor, String motivo, OffsetDateTime venceEn) {}
    record Evento(String accion, String usuario, OffsetDateTime ocurridoEn, String motivo) {}
    record RetiroHistorico(long llegadaId, String numeroGuia, String usuario,
        OffsetDateTime ocurridoEn, String motivo) {}

    void retirar(long id, String motivo, String usuario);

    void restaurar(long id, String usuario);

    void reemplazarFotos(long id, List<ImagenNueva> fotos, String usuario);

    List<EnPapelera> papelera();

    List<Evento> historial(long id);

    List<RetiroHistorico> retiros(int pagina);

    /**
     * Borra las fotos de las guías que pasaron los 30 días en papelera; devuelve cuántas guías
     * limpió.
     */
    int purgarVencidas();
}
