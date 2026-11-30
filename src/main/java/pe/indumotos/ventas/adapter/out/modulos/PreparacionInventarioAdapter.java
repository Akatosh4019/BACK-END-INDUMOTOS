package pe.indumotos.ventas.adapter.out.modulos;

import org.springframework.stereotype.Component;
import pe.indumotos.inventario.application.port.in.PreparacionMotosUseCase;
import pe.indumotos.ventas.application.port.out.PreparacionPort;

/** Adaptador de salida hacia el módulo de inventario: la preparación es un dato único de la moto. */
@Component
public class PreparacionInventarioAdapter implements PreparacionPort {
    private final PreparacionMotosUseCase preparacion;

    public PreparacionInventarioAdapter(PreparacionMotosUseCase preparacion) { this.preparacion = preparacion; }

    @Override
    public void registrar(long motoId, String etapa, String motivo, long actorId) { preparacion.registrar(motoId, etapa, motivo, actorId); }
}
