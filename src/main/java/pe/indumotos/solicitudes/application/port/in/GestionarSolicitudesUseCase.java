package pe.indumotos.solicitudes.application.port.in;

import java.time.OffsetDateTime;

import java.util.List;

/** Puerto de entrada: casos de uso que ofrece GestionarSolicitudes. */
public interface GestionarSolicitudesUseCase {
    record Edicion(long id, String editor, OffsetDateTime fecha, String destinoAnterior,
        String observacionAnterior, String lineasAnteriores) {}

    record OpcionMotocicleta(String marca, String modelo, String color) {}

    record NuevaLinea(String marca, String modelo, String color, int cantidad) {}

    record Solicitud(long id, String solicitante, long destinoId, String destinoNombre, OffsetDateTime creadaEn,
        String observacion, String estado, List<Linea> lineas, OffsetDateTime enviadaAlmacenEn) {}

    record Linea(long id, String marca, String modelo, String color, int cantidad) {}

    record Pagina(List<GestionarSolicitudesUseCase.Solicitud> items, long total) {}

    GestionarSolicitudesUseCase.Solicitud crear(long destinoId, String observacion, List<GestionarSolicitudesUseCase.NuevaLinea> lineas, String usuario);

    GestionarSolicitudesUseCase.Solicitud editar(long id, long destinoId, String observacion, List<GestionarSolicitudesUseCase.NuevaLinea> lineas, String usuario);

    List<GestionarSolicitudesUseCase.Edicion> ediciones(long id);

    List<GestionarSolicitudesUseCase.OpcionMotocicleta> opcionesMotocicleta();

    GestionarSolicitudesUseCase.Solicitud consultar(long id);

    List<GestionarSolicitudesUseCase.Solicitud> listar(int pagina, int tamano);

    Pagina buscar(String texto, String estado, int pagina, int tamano);
}
