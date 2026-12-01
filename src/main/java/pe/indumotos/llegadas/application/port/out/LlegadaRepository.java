package pe.indumotos.llegadas.application.port.out;

import java.util.Optional;

import java.time.OffsetDateTime;

import java.util.List;
import java.time.LocalDate;
import pe.indumotos.llegadas.domain.Llegada;

public interface LlegadaRepository {
    /** Quién confirmó el registro de la guía y cuándo. */
    record Confirmacion(String usuario, java.time.OffsetDateTime fecha) {}

    /** Llegada guardada; no encontrada si no existe. */
    Llegada guardar(String numeroGuia, String receptorUsuario, int cantidadDeclarada,
        int cantidadRecibida, String observacion);
    Llegada buscarPorId(long id);
    List<Llegada> buscarPorGuia(String numeroGuia);
    List<Llegada> listar(String numeroGuia, int limite, long desplazamiento);
    long contar(String numeroGuia);
    List<Llegada> listarPorEstado(String numeroGuia, String estado, int limite,
            long desplazamiento);
    long contarPorEstado(String numeroGuia, String estado);
    List<Llegada> listarFiltradas(String numeroGuia, String estado, LocalDate fecha,
        Integer cantidad, String receptor, int limite, long desplazamiento);
    long contarFiltradas(String numeroGuia, String estado, LocalDate fecha,
        Integer cantidad, String receptor);

    java.util.Optional<Confirmacion> confirmacion(long llegadaId);
}
