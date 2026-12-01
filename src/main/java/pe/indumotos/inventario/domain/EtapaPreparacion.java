package pe.indumotos.inventario.domain;

import java.util.List;
import pe.indumotos.shared.domain.ReglaNegocioException;

/** Etapas de preparación física de una moto (dato de la moto, no de una solicitud). */
public final class EtapaPreparacion {
    public static final String ARMADA = "ARMADA";
    public static final List<String> ETAPAS = List.of("EN_CAJA", "EN_ESPERA", "EN_ENSAMBLAJE",
            ARMADA);

    private EtapaPreparacion() {}

    public static void validar(String etapa) {
        if (etapa == null || !ETAPAS.contains(etapa))
            throw ReglaNegocioException.invalido("Preparación no válida.");
    }
}
