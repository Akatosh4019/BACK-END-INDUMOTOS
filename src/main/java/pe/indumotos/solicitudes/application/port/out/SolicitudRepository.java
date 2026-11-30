package pe.indumotos.solicitudes.application.port.out;

import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase.Solicitud;
import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase.NuevaLinea;
import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase.OpcionMotocicleta;
import pe.indumotos.solicitudes.application.port.in.GestionarSolicitudesUseCase.Edicion;

import java.util.List;

public interface SolicitudRepository {
    record Bloqueada(String estado, String solicitante, long destinoId) {}
    Solicitud guardar(long destinoId, String observacion, String usuario, List<NuevaLinea> lineas);
    Solicitud buscar(long id);
    List<Solicitud> listar(int limite, int desplazamiento);
    boolean destinoActivo(long id);
    List<OpcionMotocicleta> opcionesMotocicleta();
    boolean combinacionRegistrada(String marca, String modelo, String color);
    List<Solicitud> filtrar(String texto, String estado, int limite, int desplazamiento);
    long contar(String texto, String estado);
    Bloqueada bloquear(long id);
    boolean esAdministrador(String usuario);
    boolean tieneUnidadesAsignadas(long id);
    void registrarEdicion(long id, String usuario);
    Solicitud reemplazar(long id, long destinoId, String observacion, List<NuevaLinea> lineas);
    List<Edicion> ediciones(long id);
}
