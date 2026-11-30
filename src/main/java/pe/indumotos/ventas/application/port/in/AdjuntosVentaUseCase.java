package pe.indumotos.ventas.application.port.in;

import java.util.List;

/** Puerto de entrada: comprobantes adjuntos a un registro de venta (hasta 4 archivos PDF, JPG o PNG de 5 MB). */
public interface AdjuntosVentaUseCase {
    int MAXIMO = 4;
    long TAMANO_MAXIMO = 5L * 1024 * 1024;

    record Adjunto(long id, String nombre, String tipo, long tamano) {}

    record Archivo(String nombre, String tipo, byte[] contenido) {}

    record ArchivoRecibido(String nombre, String tipo, byte[] contenido) {}

    List<Adjunto> listar(long id, String actor);

    Archivo descargar(long registro, long adjunto, String actor);

    /** Guarda el registro y sus adjuntos: conserva los indicados en {@code conservar} y agrega {@code archivos}. */
    RegistroVentasUseCase.Registro guardar(Long id, RegistroVentasUseCase.Entrada entrada, List<Long> conservar,
        List<ArchivoRecibido> archivos, String actor);
}
