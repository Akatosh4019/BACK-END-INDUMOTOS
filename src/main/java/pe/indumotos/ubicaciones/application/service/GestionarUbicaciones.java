package pe.indumotos.ubicaciones.application.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;

@Service
public class GestionarUbicaciones {
    private final UbicacionRepository repository;

    public GestionarUbicaciones(UbicacionRepository repository) {
        this.repository = repository;
    }

    public List<UbicacionRepository.Sede> sedes() { return repository.sedes(); }

    private static final java.util.Set<String> TIPOS = java.util.Set.of("ALMACEN", "TIENDA", "TALLER", "DESPACHO");

    public List<UbicacionRepository.SedeDetalle> todasLasSedes() { return repository.todasLasSedes(); }

    public UbicacionRepository.Sede crearSede(String codigo, String nombre, String tipo) {
        return crearSede(codigo, nombre, tipo, null);
    }

    public UbicacionRepository.Sede crearSede(String codigo, String nombre, String tipo, String referencia) {
        if (codigo == null || codigo.isBlank() || nombre == null || nombre.isBlank() ||
            tipo == null || !TIPOS.contains(tipo) || (referencia != null && referencia.length() > 300))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de ubicación no válidos");
        return repository.crearSede(codigo.trim(), nombre.trim(), tipo, limpiar(referencia));
    }

    /** El código no cambia porque identifica a la sede; el tipo solo cambia si la sede aún no se usó. */
    @Transactional
    public UbicacionRepository.SedeDetalle editarSede(long id, String nombre, String tipo, String referencia) {
        if (nombre == null || nombre.isBlank() || nombre.length() > 120 || tipo == null || !TIPOS.contains(tipo)
            || (referencia != null && referencia.length() > 300))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Datos de ubicación no válidos");
        var actual = repository.bloquearSede(id);
        if (actual == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ubicación no encontrada");
        if (!actual.tipo().equals(tipo) && repository.tieneHistorial(id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "No se puede cambiar el tipo de una sede que ya tiene movimientos, solicitudes o cuentas");
        return repository.actualizarSede(id, nombre.trim(), tipo, limpiar(referencia));
    }

    @Transactional
    public UbicacionRepository.SedeDetalle cambiarEstadoSede(long id, boolean activo) {
        var actual = repository.bloquearSede(id);
        if (actual == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ubicación no encontrada");
        if (actual.activo() == activo) return actual;
        if (!activo) {
            String uso = repository.usoVigente(id);
            if (uso != null) throw new ResponseStatusException(HttpStatus.CONFLICT, uso);
        }
        return repository.cambiarEstadoSede(id, activo);
    }

    private String limpiar(String texto) { return texto == null || texto.isBlank() ? null : texto.trim(); }

    public UbicacionRepository.Movimiento actual(long motocicletaId) {
        verificarMotocicleta(motocicletaId);
        return repository.actual(motocicletaId);
    }

    public List<UbicacionRepository.Movimiento> historial(long motocicletaId) {
        verificarMotocicleta(motocicletaId);
        return repository.historial(motocicletaId);
    }

    @Transactional
    public UbicacionRepository.Movimiento registrar(long motocicletaId, long destinoId, String usuario) {
        verificarMotocicleta(motocicletaId);
        repository.bloquearMotocicleta(motocicletaId);
        if (repository.vendida(motocicletaId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"La motocicleta ya fue vendida");
        if (repository.enTransito(motocicletaId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "La moto está en tránsito; confirma su recepción desde la solicitud.");
        var sede = repository.sede(destinoId);
        if (sede == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ubicación inexistente o inactiva");
        var actual = repository.actual(motocicletaId);
        if (actual != null) throw new ResponseStatusException(HttpStatus.CONFLICT,
            "La motocicleta ya tiene ubicación; registre un traslado para conservar su recorrido");
        return repository.registrar(motocicletaId, destinoId, usuario);
    }

    @Transactional
    public UbicacionRepository.Movimiento trasladar(long motocicletaId, long destinoId, String usuario) {
        verificarMotocicleta(motocicletaId);
        repository.bloquearMotocicleta(motocicletaId);
        if (repository.vendida(motocicletaId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"La motocicleta ya fue vendida");
        if (repository.enTransito(motocicletaId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "La moto está en tránsito; confirma su recepción desde la solicitud.");
        var anterior=repository.actual(motocicletaId);
        if (repository.reservadaSinEntrega(motocicletaId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "La moto está asignada a una solicitud; registra su salida desde esa solicitud.");
        if (anterior == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Registre primero la ubicación conocida");
        var destino=repository.sede(destinoId);
        if (destino == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"El destino debe ser una ubicación activa");
        if (anterior.destinoId() == destinoId)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"La motocicleta ya está en ese destino");
        return repository.trasladar(motocicletaId,anterior.destinoId(),destinoId,usuario);
    }

    private void verificarMotocicleta(long id) {
        if (id <= 0 || !repository.existeMotocicleta(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Motocicleta no encontrada");
    }
}
