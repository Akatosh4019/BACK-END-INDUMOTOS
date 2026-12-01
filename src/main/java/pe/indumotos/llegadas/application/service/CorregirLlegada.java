package pe.indumotos.llegadas.application.service;

import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase.ImagenNueva;
import pe.indumotos.llegadas.application.port.out.CorreccionLlegadaRepository;
import pe.indumotos.llegadas.domain.FotoGuia;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class CorregirLlegada implements CorregirLlegadaUseCase {
    private static final int DIAS_PAPELERA = 30;
    private static final int TAMANO = 10;

    private final CorreccionLlegadaRepository guias;

    public CorregirLlegada(CorreccionLlegadaRepository guias) {
        this.guias = guias;
    }

    @Override
    @Transactional
    public void retirar(long id, String motivo, String usuario) {
        if (motivo == null || motivo.trim().length() < 10 || motivo.trim().length() > 500)
            throw ReglaNegocioException.invalido("Explica el motivo en 10 a 500 caracteres.");
        String numero = bloquearPendiente(id);
        if (guias.tieneDependencias(id))
            throw ReglaNegocioException.conflicto(
                    "Esta guía tiene motos o borradores vinculados y no se puede retirar.");
        if (guias.retirar(id, motivo.trim(), usuario) != 1)
            throw ReglaNegocioException.conflicto("La guía ya fue retirada.");
        guias.registrarEvento(id, numero, "RETIRADA", usuario, motivo.trim());
    }

    @Override
    @Transactional
    public void restaurar(long id, String usuario) {
        var guia = guias.bloquear(id);
        if (guia == null) throw ReglaNegocioException.noEncontrado("Guía no encontrada.");
        OffsetDateTime eliminado = guia.eliminadoEn();
        if (eliminado == null)
            throw ReglaNegocioException.conflicto("La guía no está en papelera.");
        if (!eliminado.plusDays(DIAS_PAPELERA).isAfter(OffsetDateTime.now()))
            throw ReglaNegocioException.conflicto("La guía superó los 30 días de recuperación.");
        if (guias.restaurar(id, guia.numeroGuia()) != 1)
            throw ReglaNegocioException.conflicto(
                    "Ya existe una guía activa con ese número. " +
                    "Resuelve el duplicado antes de restaurar.");
        guias.registrarEvento(id, guia.numeroGuia(), "RESTAURADA", usuario, null);
    }

    @Override
    @Transactional
    public void reemplazarFotos(long id, List<ImagenNueva> fotos, String usuario) {
        if (fotos == null || fotos.isEmpty()
                || fotos.size() > RegistrarGuiaLlegadaUseCase.MAX_IMAGENES)
            throw ReglaNegocioException.invalido("Adjunta entre una y tres fotos de la guía.");
        for (var foto : fotos) FotoGuia.validar(foto.tipoMime(), foto.contenido());
        String numero = bloquearPendiente(id);
        if (guias.tieneDependencias(id))
            throw ReglaNegocioException.conflicto(
                    "La guía ya tiene trabajo de inventario; " +
                    "resuélvelo antes de cambiar sus fotos.");
        guias.quitarFotos(id);
        for (int i = 0; i < fotos.size(); i++) {
            var foto = fotos.get(i);
            guias.agregarFoto(
                    id,
                    i + 1,
                    FotoGuia.nombreSeguro(foto.nombreArchivo(), foto.tipoMime(), i + 1),
                    foto.tipoMime(),
                    foto.contenido());
        }
        guias.registrarEvento(
                id, numero, "FOTOS_REEMPLAZADAS", usuario, "Fotos corregidas: " + fotos.size());
    }

    @Override
    public List<EnPapelera> papelera() {
        return guias.papelera();
    }

    @Override
    public List<Evento> historial(long id) {
        return guias.historial(id);
    }

    @Override
    public List<RetiroHistorico> retiros(int pagina) {
        if (pagina < 0 || pagina > 100000)
            throw ReglaNegocioException.invalido("Página no válida.");
        return guias.retiros(TAMANO, pagina * TAMANO);
    }

    @Override
    @Transactional
    public int purgarVencidas() {
        var vencidas = guias.bloquearVencidasConFotos();
        for (var guia : vencidas) {
            guias.quitarFotos(guia.id());
            guias.registrarEvento(
                    guia.id(), guia.numeroGuia(), "FOTOS_PURGADAS", null,
                    "Finalizó el plazo de recuperación de 30 días.");
        }
        return vencidas.size();
    }

    private String bloquearPendiente(long id) {
        String numero = guias.bloquearPendiente(id);
        if (numero == null)
            throw ReglaNegocioException.conflicto(
                    "Solo se puede corregir una guía activa y pendiente.");
        return numero;
    }
}
