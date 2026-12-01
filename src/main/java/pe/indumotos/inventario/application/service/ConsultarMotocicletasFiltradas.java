package pe.indumotos.inventario.application.service;

import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase;
import pe.indumotos.inventario.application.port.in.ConsultarMotocicletasFiltradasUseCase;
import org.springframework.stereotype.Service;
import pe.indumotos.inventario.domain.FiltroMotocicletas;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.inventario.domain.PaginaMotocicletas;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class ConsultarMotocicletasFiltradas implements ConsultarMotocicletasFiltradasUseCase {
    private static final int TAMANO_MAXIMO = 100;
    private final MotocicletaRepository repository;
    private final DisponibilidadUseCase disponibilidad;

    public ConsultarMotocicletasFiltradas(MotocicletaRepository repository,
            DisponibilidadUseCase disponibilidad) {
        this.repository = repository;
        this.disponibilidad = disponibilidad;
    }

    @Override
    public PaginaMotocicletas consultar(String marca, String modelo, String color, String chasis,
            Long ubicacionId, Long llegadaId, int pagina, int tamano) {
        if (pagina < 0) throw ReglaNegocioException.invalido("La página no puede ser negativa");
        if (tamano < 1 || tamano > TAMANO_MAXIMO)
            throw ReglaNegocioException.invalido("El tamaño debe estar entre 1 y " + TAMANO_MAXIMO);
        if ((ubicacionId != null && ubicacionId <= 0) || (llegadaId != null && llegadaId <= 0))
            throw ReglaNegocioException.invalido(
                    "La ubicación y la guía deben ser identificadores válidos");
        String chasisNormalizado = normalizar(chasis);
        if (chasisNormalizado != null && chasisNormalizado.length() < 4)
            throw ReglaNegocioException.invalido(
                    "Ingresa el chasis completo o sus últimos cuatro dígitos");
        if (chasisNormalizado != null && chasisNormalizado.length() == 4
                && !chasisNormalizado.matches("\\d{4}"))
            throw ReglaNegocioException.invalido("Los últimos cuatro caracteres deben ser dígitos");
        PaginaMotocicletas resultado = repository.buscarPorFiltros(new FiltroMotocicletas(
                normalizar(marca), normalizar(modelo), normalizar(color), chasisNormalizado,
                ubicacionId, llegadaId, pagina, tamano));
        return completarEstado(resultado);
    }

    /**
     * Añade a cada fila el estado y la ubicación con las mismas reglas de HU-22
     * ({@link DisponibilidadService#consultar}), para que la web no muestre dos verdades distintas.
     */
    private PaginaMotocicletas completarEstado(PaginaMotocicletas pagina) {
        if (pagina == null || pagina.items().isEmpty()) return pagina;
        var items = pagina.items().stream().map(item -> {
            var unidad = disponibilidad.consultar(item.id());
            return unidad == null
                    ? item
                    : item.conEstado(unidad.ubicacion(), unidad.estado(), unidad.puedeOfrecerse());
        }).toList();
        return new PaginaMotocicletas(
                items, pagina.pagina(), pagina.tamano(),
                pagina.totalElementos(), pagina.totalPaginas());
    }

    private String normalizar(String valor) {
        if (valor == null || valor.isBlank()) return null;
        return valor.trim();
    }
}
