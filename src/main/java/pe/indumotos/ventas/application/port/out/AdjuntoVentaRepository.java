package pe.indumotos.ventas.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Adjunto;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Archivo;

/** Puerto de salida: archivos adjuntos a un registro de venta. */
public interface AdjuntoVentaRepository {
    List<Adjunto> listar(long registroId);

    Optional<Archivo> archivo(long registroId, long adjuntoId);

    void bloquearRegistro(long registroId);

    void eliminar(long registroId, long adjuntoId);

    void agregar(long registroId, Archivo archivo);
}
