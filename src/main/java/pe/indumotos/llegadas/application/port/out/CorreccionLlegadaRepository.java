package pe.indumotos.llegadas.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.EnPapelera;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.Evento;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase.RetiroHistorico;

/** Puerto de salida: papelera, fotos y eventos de las guías de llegada. */
public interface CorreccionLlegadaRepository {
    record GuiaRetirada(String numeroGuia, OffsetDateTime eliminadoEn) {}
    record GuiaVencida(long id, String numeroGuia) {}

    /** Bloquea la guía si está activa y pendiente; devuelve su número o null. */
    String bloquearPendiente(long id);

    /** Tiene motos o borradores vinculados. */
    boolean tieneDependencias(long id);

    int retirar(long id, String motivo, String usuario);

    /** Bloquea la guía (esté o no en papelera); null si no existe. */
    GuiaRetirada bloquear(long id);

    /** @return 0 si ya hay otra guía activa con el mismo número. */
    int restaurar(long id, String numeroGuia);

    void quitarFotos(long id);

    void agregarFoto(long id, int orden, String nombreArchivo, String tipoMime, byte[] contenido);

    List<EnPapelera> papelera();

    List<Evento> historial(long id);

    List<RetiroHistorico> retiros(int limite, int desde);

    List<GuiaVencida> bloquearVencidasConFotos();

    void registrarEvento(long id, String numeroGuia, String accion, String usuario, String motivo);
}
