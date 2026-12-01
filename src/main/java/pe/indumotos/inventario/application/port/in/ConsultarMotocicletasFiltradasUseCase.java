package pe.indumotos.inventario.application.port.in;

import pe.indumotos.inventario.domain.PaginaMotocicletas;

/** Puerto de entrada: casos de uso que ofrece ConsultarMotocicletasFiltradas. */
public interface ConsultarMotocicletasFiltradasUseCase {
    PaginaMotocicletas consultar(String marca, String modelo, String color, String chasis,
            Long ubicacionId, Long llegadaId, int pagina, int tamano);
}
