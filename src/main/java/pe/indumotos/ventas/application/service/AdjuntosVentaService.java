package pe.indumotos.ventas.application.service;

import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase;
import pe.indumotos.ventas.application.port.out.AdjuntoVentaRepository;
import pe.indumotos.ventas.application.port.out.ArchivosPort;

/**
 * Comprobantes adjuntos al registro de venta. Quien puede ver el registro puede ver sus adjuntos; guardar el registro
 * y sus archivos ocurre en una sola transacción.
 */
@Service
public class AdjuntosVentaService implements AdjuntosVentaUseCase {
    private final AdjuntoVentaRepository adjuntos;
    private final ArchivosPort archivos;
    private final RegistroVentasUseCase registros;

    public AdjuntosVentaService(AdjuntoVentaRepository adjuntos, ArchivosPort archivos, RegistroVentasUseCase registros) {
        this.adjuntos = adjuntos;
        this.archivos = archivos;
        this.registros = registros;
    }

    @Override
    public List<Adjunto> listar(long id, String actor) {
        registros.detalle(id, actor);
        return adjuntos.listar(id);
    }

    @Override
    public Archivo descargar(long registro, long adjunto, String actor) {
        registros.detalle(registro, actor);
        return adjuntos.archivo(registro, adjunto).orElseThrow(() -> ReglaNegocioException.noEncontrado("Archivo no encontrado."));
    }

    @Override
    @Transactional
    public RegistroVentasUseCase.Registro guardar(Long id, RegistroVentasUseCase.Entrada entrada, List<Long> conservar,
                                                  List<ArchivoRecibido> recibidos, String actor) {
        var retenidos = conservar == null ? List.<Long>of() : conservar;
        var nuevos = recibidos == null ? List.<ArchivoRecibido>of() : recibidos;
        if (retenidos.size() + nuevos.size() > MAXIMO || new HashSet<>(retenidos).size() != retenidos.size())
            throw ReglaNegocioException.invalido("Puedes adjuntar como máximo 4 archivos.");
        if (id == null && !retenidos.isEmpty()) throw ReglaNegocioException.invalido("Los adjuntos no pertenecen a este registro.");
        if (id != null) {
            registros.detalle(id, actor);
            adjuntos.bloquearRegistro(id);
            var existentes = adjuntos.listar(id).stream().map(Adjunto::id).toList();
            if (!existentes.containsAll(retenidos)) throw ReglaNegocioException.invalido("Los adjuntos no pertenecen a este registro.");
        }
        var validados = nuevos.stream().map(archivos::normalizar).toList();
        var registro = registros.guardar(id, entrada, actor);
        var actuales = adjuntos.listar(registro.id());
        // Reintentar el mismo envío conserva los adjuntos ya guardados y evita duplicarlos.
        if (id == null && !actuales.isEmpty()) return registro;
        for (var actual : actuales) if (!retenidos.contains(actual.id())) adjuntos.eliminar(registro.id(), actual.id());
        for (var archivo : validados) adjuntos.agregar(registro.id(), archivo);
        return registro;
    }
}
