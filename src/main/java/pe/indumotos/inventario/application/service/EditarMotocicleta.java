package pe.indumotos.inventario.application.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.EditarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import pe.indumotos.shared.application.port.out.AuditoriaPort;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;

@Service
public class EditarMotocicleta implements EditarMotocicletaUseCase {
    private final MotocicletaRepository repository;
    private final AuditoriaPort auditoria;

    public EditarMotocicleta(MotocicletaRepository repository) {
        this(repository, actor -> {});
    }

    @Autowired
    public EditarMotocicleta(MotocicletaRepository repository, AuditoriaPort auditoria) {
        this.repository = repository;
        this.auditoria = auditoria;
    }

    @Override
    @Transactional
    public Motocicleta ejecutar(long id, String marca, String modelo, String color,
            String chasisCompleto, String numeroMotor, String dua, String itemDua, String actor) {
        // El contexto dura solo esta transacción; el disparador lo añade a la bitácora.
        auditoria.registrarActor(actor);
        return ejecutar(id, marca, modelo, color, chasisCompleto, numeroMotor, dua, itemDua);
    }

    @Override
    public Motocicleta ejecutar(long id, String marca, String modelo, String color,
            String chasisCompleto, String numeroMotor, String dua, String itemDua) {
        var actual = repository.buscarPorId(id);
        Map<String, String> errores = new LinkedHashMap<>();
        obligatorio(errores, "marca", marca);
        obligatorio(errores, "modelo", modelo);
        obligatorio(errores, "color", color);
        obligatorio(errores, "chasisCompleto", chasisCompleto);
        obligatorio(errores, "numeroMotor", numeroMotor);
        obligatorio(errores, "dua", dua);
        obligatorio(errores, "itemDua", itemDua);
        if (!errores.isEmpty()) throw new RegistrarMotocicletaUseCase.DatosInvalidos(errores);
        String chasis = chasisCompleto.trim();
        repository.buscarIdPorChasis(chasis)
                .filter(otroId -> otroId != id)
                .ifPresent(otroId -> {
                    throw new RegistrarMotocicletaUseCase.ChasisDuplicado(otroId);
                });

        if (repository.buscarIdPorMotor(numeroMotor.trim()).filter(otroId -> otroId != id).isPresent()) {
            throw new RegistrarMotocicletaUseCase.DatosInvalidos(
                    Map.of("numeroMotor", "Este número de motor ya está registrado en otra moto."));
        }
        boolean conservaCombinacion = actual.marca().equalsIgnoreCase(marca.trim())
                && actual.modelo().equalsIgnoreCase(modelo.trim())
                && actual.color().equalsIgnoreCase(color.trim());
        if (!conservaCombinacion
                && !repository.combinacionRegistrada(marca.trim(), modelo.trim(), color.trim()))
            throw new RegistrarMotocicletaUseCase.DatosInvalidos(Map.of(
                    "modelo", "Selecciona una combinación registrada en el catálogo."));

        return repository.actualizar(
                id, marca.trim(), modelo.trim(), color.trim(),
                chasis, numeroMotor.trim(), dua.trim(), itemDua.trim());
    }

    private void obligatorio(Map<String, String> errores, String campo, String valor) {
        if (valor == null || valor.isBlank()) errores.put(campo, "Este campo es obligatorio.");
    }
}
