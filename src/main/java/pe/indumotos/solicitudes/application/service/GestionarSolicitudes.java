package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.solicitudes.application.port.out.SolicitudRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class GestionarSolicitudes implements GestionarSolicitudesUseCase {
    private static final Set<String> ESTADOS = Set.of("PENDIENTE", "EN_PREPARACION", "ATENDIDA", "RECHAZADA", "ANULADA");
    private final SolicitudRepository repository;

    public GestionarSolicitudes(SolicitudRepository repository) { this.repository = repository; }

    @Transactional
    @Override
    public GestionarSolicitudesUseCase.Solicitud crear(long destinoId, String observacion,
        List<GestionarSolicitudesUseCase.NuevaLinea> lineas, String usuario) {
        var normalizadas = validar(destinoId, observacion, lineas);
        return repository.guardar(destinoId, limpiar(observacion), usuario, normalizadas);
    }

    /**
     * Solo una solicitud PENDIENTE puede corregirse: todavía nadie preparó unidades para ella.
     * Lo que se pidió antes queda guardado en el historial de ediciones.
     */
    @Transactional
    @Override
    public GestionarSolicitudesUseCase.Solicitud editar(long id, long destinoId, String observacion,
        List<GestionarSolicitudesUseCase.NuevaLinea> lineas, String usuario) {
        var actual = id <= 0 ? null : repository.bloquear(id);
        if (actual == null) throw ReglaNegocioException.noEncontrado("Solicitud no encontrada");
        if (!"PENDIENTE".equals(actual.estado()))
            throw ReglaNegocioException.conflicto("Solo se puede editar una solicitud pendiente; Almacén ya empezó a atenderla");
        if (!actual.solicitante().equalsIgnoreCase(usuario) && !repository.esAdministrador(usuario))
            throw ReglaNegocioException.prohibido("Solo quien registró la solicitud o Administración puede editarla");
        if (repository.tieneUnidadesAsignadas(id))
            throw ReglaNegocioException.conflicto("La solicitud ya tiene motos asignadas");
        var normalizadas = validar(destinoId, observacion, lineas);
        repository.registrarEdicion(id, usuario);
        return repository.reemplazar(id, destinoId, limpiar(observacion), normalizadas);
    }

    @Override
    public List<GestionarSolicitudesUseCase.Edicion> ediciones(long id) {
        consultar(id);
        return repository.ediciones(id);
    }

    @Override
    public List<GestionarSolicitudesUseCase.OpcionMotocicleta> opcionesMotocicleta() {
        return repository.opcionesMotocicleta();
    }

    @Override
    public GestionarSolicitudesUseCase.Solicitud consultar(long id) {
        var solicitud = id <= 0 ? null : repository.buscar(id);
        if (solicitud == null) throw ReglaNegocioException.noEncontrado("Solicitud no encontrada");
        return solicitud;
    }

    @Override
    public List<GestionarSolicitudesUseCase.Solicitud> listar(int pagina, int tamano) {
        validarPagina(pagina, tamano);
        return repository.listar(tamano, pagina * tamano);
    }

    /** Búsqueda por número, sede, solicitante, marca, modelo o color, con filtro opcional de estado. */
    @Override
    public Pagina buscar(String texto, String estado, int pagina, int tamano) {
        validarPagina(pagina, tamano);
        String estadoLimpio = estado == null || estado.isBlank() ? null : estado.trim().toUpperCase(java.util.Locale.ROOT);
        if (estadoLimpio != null && !ESTADOS.contains(estadoLimpio))
            throw ReglaNegocioException.invalido("Estado de solicitud no válido");
        if (texto != null && texto.length() > 120)
            throw ReglaNegocioException.invalido("La búsqueda es demasiado larga");
        return new Pagina(repository.filtrar(texto, estadoLimpio, tamano, pagina * tamano),
            repository.contar(texto, estadoLimpio));
    }

    private List<GestionarSolicitudesUseCase.NuevaLinea> validar(long destinoId, String observacion,
        List<GestionarSolicitudesUseCase.NuevaLinea> lineas) {
        if (destinoId <= 0 || !repository.destinoActivo(destinoId))
            throw ReglaNegocioException.invalido("Destino inexistente o inactivo");
        if (lineas == null || lineas.isEmpty() || lineas.stream().anyMatch(l -> l == null ||
            vacio(l.marca()) || vacio(l.modelo()) || vacio(l.color()) || l.cantidad() <= 0 ||
            l.marca().length() > 120 || l.modelo().length() > 120 || l.color().length() > 120))
            throw ReglaNegocioException.invalido("Se requiere una o más líneas completas con cantidad positiva");
        if (observacion != null && observacion.length() > 1000)
            throw ReglaNegocioException.invalido("Observación demasiado larga");
        var normalizadas = lineas.stream().map(l -> new GestionarSolicitudesUseCase.NuevaLinea(
            l.marca().trim(), l.modelo().trim(), l.color().trim(), l.cantidad())).toList();
        if (normalizadas.stream().anyMatch(l -> !repository.combinacionRegistrada(l.marca(), l.modelo(), l.color())))
            throw ReglaNegocioException.invalido("La marca, modelo y color deben corresponder a una combinación activa del catálogo");
        return normalizadas;
    }

    private void validarPagina(int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > 100 || (long) pagina * tamano > Integer.MAX_VALUE)
            throw ReglaNegocioException.invalido("Paginación no válida");
    }

    private String limpiar(String observacion) {
        return observacion == null || observacion.isBlank() ? null : observacion.trim();
    }

    private boolean vacio(String valor) { return valor == null || valor.isBlank(); }
}
