package pe.indumotos.catalogo.application.service;

import java.util.List;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import pe.indumotos.catalogo.application.port.in.ReferenciasMotocicletasUseCase;
import pe.indumotos.catalogo.application.port.out.CombinacionesRepository;

/** Sugerencias transcritas de las hojas de la empresa. No representan existencias ni relaciones entre marcas y modelos. */
@Service
public class ReferenciasMotocicletas implements ReferenciasMotocicletasUseCase {
    private final CombinacionesRepository combinaciones;

    public ReferenciasMotocicletas(CombinacionesRepository combinaciones) { this.combinaciones = combinaciones; }

    @Override
    public Referencias listar() {
        var base = combinaciones.referenciasEmpresa();
        var marcas = conjunto(base.marcas());
        var modelos = conjunto(base.modelos());
        var colores = conjunto(base.colores());
        combinaciones.enUso(c -> { marcas.add(c[0]); modelos.add(c[1]); colores.add(c[2]); });
        return new Referencias(List.copyOf(marcas), List.copyOf(modelos), List.copyOf(colores));
    }

    private static TreeSet<String> conjunto(List<String> valores) {
        var conjunto = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        conjunto.addAll(valores);
        return conjunto;
    }
}
