package pe.indumotos.inventario.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import pe.indumotos.inventario.application.port.in.PreparacionMotosUseCase;
import pe.indumotos.inventario.application.port.out.PreparacionRepository;
import pe.indumotos.inventario.domain.EtapaPreparacion;

/**
 * Preparación física de cada moto (en caja, en espera, en ensamblaje, armada). Es un dato de la
 * moto,
 * no de una solicitud: fuente única en preparacion_motocicleta_evento (V45).
 *
 * <p>La escriben las Solicitudes de ensamblaje (al atenderse, sus motos quedan armadas) y las
 * Solicitudes de venta (cuando un cliente pide una moto concreta). Ubicación y preparación son
 * dimensiones distintas (revisión con Cristian, 28/10).</p>
 */
@Service
public class PreparacionMotos implements PreparacionMotosUseCase {
    private final PreparacionRepository eventos;

    public PreparacionMotos(PreparacionRepository eventos) { this.eventos = eventos; }

    public static void validar(String etapa) { EtapaPreparacion.validar(etapa); }

    @Override
    public void registrar(long motoId, String etapa, String motivo, long actorId) {
        validar(etapa);
        eventos.registrar(motoId, etapa, motivo, actorId);
    }

    @Override
    public int registrarVarias(List<Long> motoIds, String etapa, String motivo, String usuario) {
        validar(etapa);
        int cambiadas = 0;
        for (Long motoId : motoIds)
            cambiadas += eventos.registrarSiCambia(motoId, etapa, motivo, usuario);
        return cambiadas;
    }
}
