package pe.indumotos.llegadas.application.service;

import pe.indumotos.llegadas.application.port.in.RegistrarLlegadaUseCase;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import pe.indumotos.llegadas.domain.Llegada;
import pe.indumotos.llegadas.application.port.out.LlegadaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class RegistrarLlegada implements RegistrarLlegadaUseCase {
    private final LlegadaRepository repository;

    public RegistrarLlegada(LlegadaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Llegada ejecutar(String numeroGuia, String receptorUsuario, int cantidadDeclarada,
            int cantidadRecibida, String observacion) {
        Map<String, String> errores = new LinkedHashMap<>();
        if (numeroGuia == null || numeroGuia.isBlank())
            errores.put("numeroGuia", "Ingresa el número de guía.");
        if (receptorUsuario == null || receptorUsuario.isBlank())
            errores.put("usuarioReceptor", "Inicia sesión para registrar la llegada.");
        if (cantidadDeclarada <= 0)
            errores.put("cantidadDeclarada", "Ingresa una cantidad declarada mayor que cero.");
        if (cantidadRecibida <= 0)
            errores.put("cantidadRecibida", "Ingresa una cantidad recibida mayor que cero.");
        if (!errores.isEmpty()) throw new DatosInvalidos(errores);
        return repository.guardar(
                numeroGuia.trim(),
                receptorUsuario,
                cantidadDeclarada,
                cantidadRecibida,
                observacion == null || observacion.isBlank() ? null : observacion.trim());
    }

    @Override
    public Llegada consultar(long id) {
        return repository.buscarPorId(id);
    }

    @Override
    public List<Llegada> buscarPorGuia(String numeroGuia) {
        if (numeroGuia == null || numeroGuia.isBlank() || numeroGuia.length() > 120)
            throw new DatosInvalidos(Map.of("numeroGuia", "Ingresa un número de guía válido."));
        return repository.buscarPorGuia(numeroGuia.trim());
    }

    @Override
    public PaginaLlegadas listar(String numeroGuia, int pagina) {
        return listar(numeroGuia, pagina, "");
    }

    @Override
    public PaginaLlegadas listar(String numeroGuia, int pagina, String estado) {
        return listar(numeroGuia, pagina, estado, null, null, "");
    }

    @Override
    public PaginaLlegadas listar(String numeroGuia, int pagina, String estado,
            LocalDate fecha, Integer cantidad, String receptor) {
        String filtro = numeroGuia == null ? "" : numeroGuia.trim();
        String usuario = receptor == null ? "" : receptor.trim();
        if (filtro.length() > 120 || pagina < 0 || (long) pagina * 10 > Integer.MAX_VALUE)
            throw ReglaNegocioException.invalido("Filtro o página no válidos");
        if (usuario.length() > 120 || (cantidad != null && cantidad <= 0))
            throw ReglaNegocioException.invalido("Responsable o cantidad no válidos");
        String estadoSeguro = estado == null
                ? ""
                : estado.trim().toUpperCase(java.util.Locale.ROOT);
        if (!estadoSeguro.isEmpty() && !estadoSeguro.equals("PENDIENTE")
                && !estadoSeguro.equals("CONFIRMADA"))
            throw ReglaNegocioException.invalido("Estado de guía no válido");
        boolean filtrosAdicionales = fecha != null || cantidad != null || !usuario.isEmpty();

        long total = filtrosAdicionales
                ? repository.contarFiltradas(filtro, estadoSeguro, fecha, cantidad, usuario)
                : estadoSeguro.isEmpty()
                        ? repository.contar(filtro)
                        : repository.contarPorEstado(filtro, estadoSeguro);

        List<Llegada> items = filtrosAdicionales
                ? repository.listarFiltradas(
                        filtro, estadoSeguro, fecha, cantidad, usuario, 10, (long) pagina * 10)
                : estadoSeguro.isEmpty()
                        ? repository.listar(filtro, 10, (long) pagina * 10)
                        : repository.listarPorEstado(filtro, estadoSeguro, 10, (long) pagina * 10);

        return new PaginaLlegadas(items, pagina, 10, total, (total + 9) / 10);
    }
}
