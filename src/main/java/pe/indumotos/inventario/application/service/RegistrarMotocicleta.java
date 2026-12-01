package pe.indumotos.inventario.application.service;

import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class RegistrarMotocicleta implements RegistrarMotocicletaUseCase {
    private final MotocicletaRepository repository;

    public RegistrarMotocicleta(MotocicletaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public Motocicleta ejecutar(long llegadaId, String marca, String modelo, String color,
            String chasisCompleto, String numeroMotor, String dua, String itemDua,
            String creadorUsuario) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (llegadaId <= 0) errores.put("llegadaId", "Selecciona una llegada válida.");
        campoObligatorio(errores, "marca", marca, "Ingresa la marca.");
        campoObligatorio(errores, "modelo", modelo, "Ingresa el modelo.");
        campoObligatorio(errores, "color", color, "Ingresa el color.");
        campoObligatorio(errores, "chasisCompleto", chasisCompleto, "Ingresa el chasis completo.");
        campoObligatorio(errores, "numeroMotor", numeroMotor, "Ingresa el número de motor.");
        campoObligatorio(errores, "dua", dua, "Ingresa la DUA.");
        campoObligatorio(errores, "itemDua", itemDua, "Ingresa el ítem de DUA.");
        if (creadorUsuario == null || creadorUsuario.isBlank())
            errores.put("creadorUsuario", "Inicia sesión para registrar la ficha.");
        if (!errores.isEmpty()) throw new DatosInvalidos(errores);
        if (!repository.existeLlegada(llegadaId)) {
            throw ReglaNegocioException.noEncontrado("Llegada no encontrada");
        }
        repository.bloquearLlegada(llegadaId);
        if (repository.registroTerminado(llegadaId))
            throw ReglaNegocioException.conflicto("El registro de esta guía ya terminó.");
        String chasis = chasisCompleto.trim();
        repository.buscarIdPorChasis(chasis).ifPresent(id -> { throw new ChasisDuplicado(id); });
        if (repository.buscarIdPorMotor(numeroMotor.trim()).isPresent()) {
            throw new DatosInvalidos(Map.of("numeroMotor", "Este número de motor ya está registrado en otra moto."));
        }
        if (!repository.combinacionRegistrada(marca.trim(), modelo.trim(), color.trim()))
            throw new DatosInvalidos(
                    Map.of("modelo", "Selecciona una combinación registrada en el catálogo."));
        // Si otra persona registra el mismo chasis a la vez,
        // el repositorio responde ChasisDuplicado.
        return repository.guardar(
                llegadaId, marca.trim(), modelo.trim(), color.trim(),
                chasis, numeroMotor.trim(), dua.trim(), itemDua.trim(), creadorUsuario);
    }

    private void campoObligatorio(Map<String, String> errores, String codigo, String valor,
            String mensaje) {
        if (valor == null || valor.isBlank()) errores.put(codigo, mensaje);
    }

    @Override
    public Motocicleta consultar(long id) {
        return repository.buscarPorId(id);
    }
}
