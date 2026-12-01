package pe.indumotos.llegadas.application.service;

import pe.indumotos.llegadas.domain.FotoGuia;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase;
import pe.indumotos.llegadas.application.port.in.RegistrarLlegadaUseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.llegadas.domain.Llegada;
import pe.indumotos.llegadas.application.port.out.GuiaLlegadaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class RegistrarGuiaLlegada implements RegistrarGuiaLlegadaUseCase {

    private final RegistrarLlegadaUseCase llegadas;
    private final GuiaLlegadaRepository imagenes;

    public RegistrarGuiaLlegada(RegistrarLlegadaUseCase llegadas, GuiaLlegadaRepository imagenes) {
        this.llegadas = llegadas;
        this.imagenes = imagenes;
    }

    @Override
    @Transactional
    public Llegada registrar(String numeroGuia, String receptor, int declarada, int recibida,
            String observacion, List<ImagenNueva> archivos) {
        if (archivos == null || archivos.isEmpty() || archivos.size() > MAX_IMAGENES)
            throw invalido("Adjunta entre una y tres fotos de la guía.");
        if (numeroGuia == null || numeroGuia.isBlank() || numeroGuia.trim().length() > 120)
            throw invalido("El número de guía debe tener entre 1 y 120 caracteres.");
        if (observacion != null && observacion.trim().length() > 1000)
            throw invalido("La observación no puede superar 1000 caracteres.");
        for (ImagenNueva archivo : archivos) validar(archivo);
        Llegada llegada = llegadas.ejecutar(numeroGuia, receptor, declarada, recibida, observacion);
        for (int i = 0; i < archivos.size(); i++) {
            ImagenNueva archivo = archivos.get(i);
            imagenes.guardar(
                    llegada.id(),
                    i + 1,
                    nombreSeguro(archivo, i + 1),
                    archivo.tipoMime(),
                    archivo.contenido());
        }
        return llegada;
    }

    @Override
    public List<Resumen> listar(long llegadaId) {
        llegadas.consultar(llegadaId);
        return imagenes.listar(llegadaId);
    }

    @Override
    public Imagen consultar(long llegadaId, long imagenId) {
        llegadas.consultar(llegadaId);
        return imagenes.buscar(llegadaId, imagenId);
    }

    void validar(ImagenNueva archivo) {
        if (archivo == null) throw invalido("Cada foto debe pesar entre 1 byte y 5 MB.");
        FotoGuia.validar(archivo.tipoMime(), archivo.contenido());
    }

    String nombreSeguro(ImagenNueva archivo, int orden) {
        return FotoGuia.nombreSeguro(archivo.nombreArchivo(), archivo.tipoMime(), orden);
    }

    private ReglaNegocioException invalido(String mensaje) {
        return ReglaNegocioException.invalido(mensaje);
    }
}
