package pe.indumotos.ventas.application.port.out;

import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.Archivo;
import pe.indumotos.ventas.application.port.in.AdjuntosVentaUseCase.ArchivoRecibido;

/**
 * Puerto de salida: revisa el contenido real de un archivo subido. Acepta PDF, JPG o PNG; las imágenes se vuelven a
 * codificar para descartar contenido oculto. Rechaza con una regla de negocio si no es válido.
 */
public interface ArchivosPort {
    Archivo normalizar(ArchivoRecibido archivo);
}
