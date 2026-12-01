package pe.indumotos.inventario.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.inventario.domain.FiltroMotocicletas;
import pe.indumotos.inventario.domain.PaginaMotocicletas;

public interface MotocicletaRepository {
    boolean existeLlegada(long llegadaId);
    void bloquearLlegada(long llegadaId);
    boolean registroTerminado(long llegadaId);
    boolean combinacionRegistrada(String marca, String modelo, String color);
    Optional<Long> buscarIdPorChasis(String chasisCompleto);
    /** Moto que ya tiene ese número de motor (sin distinguir mayúsculas ni espacios). */
    Optional<Long> buscarIdPorMotor(String numeroMotor);
    Motocicleta guardar(long llegadaId, String marca, String modelo, String color,
        String chasisCompleto, String numeroMotor, String dua, String itemDua,
        String creadorUsuario);
    Motocicleta buscarPorId(long id);
    Motocicleta actualizar(long id, String marca, String modelo, String color,
        String chasisCompleto, String numeroMotor, String dua, String itemDua);
    List<Motocicleta> listarPorLlegada(long llegadaId);
    PaginaMotocicletas buscarPorFiltros(FiltroMotocicletas filtro);
}
