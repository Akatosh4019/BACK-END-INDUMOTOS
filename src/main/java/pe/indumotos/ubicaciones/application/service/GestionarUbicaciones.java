package pe.indumotos.ubicaciones.application.service;

import pe.indumotos.ubicaciones.application.port.in.GestionarUbicacionesUseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class GestionarUbicaciones implements GestionarUbicacionesUseCase {
    private final UbicacionRepository repository;

    public GestionarUbicaciones(UbicacionRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<GestionarUbicacionesUseCase.Sede> sedes() { return repository.sedes(); }

    private static final java.util.Set<String> TIPOS = java.util.Set.of("ALMACEN", "TIENDA", "TALLER", "DESPACHO");

    @Override
    public List<GestionarUbicacionesUseCase.SedeDetalle> todasLasSedes() { return repository.todasLasSedes(); }

    @Override
    public GestionarUbicacionesUseCase.Sede crearSede(String codigo, String nombre, String tipo) {
        return crearSede(codigo, nombre, tipo, null);
    }

    @Override
    public GestionarUbicacionesUseCase.Sede crearSede(String codigo, String nombre, String tipo, String referencia) {
        if (codigo == null || codigo.isBlank() || nombre == null || nombre.isBlank() ||
            tipo == null || !TIPOS.contains(tipo) || (referencia != null && referencia.length() > 300))
            throw ReglaNegocioException.invalido("Datos de ubicación no válidos");
        return repository.crearSede(codigo.trim(), nombre.trim(), tipo, limpiar(referencia));
    }

    /** El código no cambia porque identifica a la sede; el tipo solo cambia si la sede aún no se usó. */
    @Transactional
    @Override
    public GestionarUbicacionesUseCase.SedeDetalle editarSede(long id, String nombre, String tipo, String referencia) {
        if (nombre == null || nombre.isBlank() || nombre.length() > 120 || tipo == null || !TIPOS.contains(tipo)
            || (referencia != null && referencia.length() > 300))
            throw ReglaNegocioException.invalido("Datos de ubicación no válidos");
        var actual = repository.bloquearSede(id);
        if (actual == null) throw ReglaNegocioException.noEncontrado("Ubicación no encontrada");
        if (!actual.tipo().equals(tipo) && repository.tieneHistorial(id))
            throw ReglaNegocioException.conflicto("No se puede cambiar el tipo de una sede que ya tiene movimientos, solicitudes o cuentas");
        return repository.actualizarSede(id, nombre.trim(), tipo, limpiar(referencia));
    }

    @Transactional
    @Override
    public GestionarUbicacionesUseCase.SedeDetalle cambiarEstadoSede(long id, boolean activo) {
        var actual = repository.bloquearSede(id);
        if (actual == null) throw ReglaNegocioException.noEncontrado("Ubicación no encontrada");
        if (actual.activo() == activo) return actual;
        if (!activo) {
            String uso = repository.usoVigente(id);
            if (uso != null) throw ReglaNegocioException.conflicto(uso);
        }
        return repository.cambiarEstadoSede(id, activo);
    }

    private String limpiar(String texto) { return texto == null || texto.isBlank() ? null : texto.trim(); }

    @Override
    public GestionarUbicacionesUseCase.Movimiento actual(long motocicletaId) {
        verificarMotocicleta(motocicletaId);
        return repository.actual(motocicletaId);
    }

    @Override
    public List<GestionarUbicacionesUseCase.Movimiento> historial(long motocicletaId) {
        verificarMotocicleta(motocicletaId);
        return repository.historial(motocicletaId);
    }

    @Transactional
    @Override
    public GestionarUbicacionesUseCase.Movimiento registrar(long motocicletaId, long destinoId, String usuario) {
        verificarMotocicleta(motocicletaId);
        repository.bloquearMotocicleta(motocicletaId);
        if (repository.vendida(motocicletaId))
            throw ReglaNegocioException.conflicto("La motocicleta ya fue vendida");
        if (repository.enTransito(motocicletaId))
            throw ReglaNegocioException.conflicto("La moto está en tránsito; confirma su recepción desde la solicitud.");
        var sede = repository.sede(destinoId);
        if (sede == null) throw ReglaNegocioException.invalido("Ubicación inexistente o inactiva");
        var actual = repository.actual(motocicletaId);
        if (actual != null) throw ReglaNegocioException.conflicto("La motocicleta ya tiene ubicación; registre un traslado para conservar su recorrido");
        return repository.registrar(motocicletaId, destinoId, usuario);
    }

    @Transactional
    @Override
    public GestionarUbicacionesUseCase.Movimiento trasladar(long motocicletaId, long destinoId, String usuario) {
        verificarMotocicleta(motocicletaId);
        repository.bloquearMotocicleta(motocicletaId);
        if (repository.vendida(motocicletaId))
            throw ReglaNegocioException.conflicto("La motocicleta ya fue vendida");
        if (repository.enTransito(motocicletaId))
            throw ReglaNegocioException.conflicto("La moto está en tránsito; confirma su recepción desde la solicitud.");
        var anterior=repository.actual(motocicletaId);
        if (repository.reservadaSinEntrega(motocicletaId))
            throw ReglaNegocioException.conflicto("La moto está asignada a una solicitud; registra su salida desde esa solicitud.");
        if (anterior == null)
            throw ReglaNegocioException.conflicto("Registre primero la ubicación conocida");
        var destino=repository.sede(destinoId);
        if (destino == null)
            throw ReglaNegocioException.invalido("El destino debe ser una ubicación activa");
        if (anterior.destinoId() == destinoId)
            throw ReglaNegocioException.conflicto("La motocicleta ya está en ese destino");
        return repository.trasladar(motocicletaId,anterior.destinoId(),destinoId,usuario);
    }

    private void verificarMotocicleta(long id) {
        if (id <= 0 || !repository.existeMotocicleta(id))
            throw ReglaNegocioException.noEncontrado("Motocicleta no encontrada");
    }
}
