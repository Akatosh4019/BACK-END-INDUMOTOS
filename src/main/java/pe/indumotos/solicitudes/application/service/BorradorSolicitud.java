package pe.indumotos.solicitudes.application.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import pe.indumotos.solicitudes.application.port.in.BorradorSolicitudUseCase;
import pe.indumotos.solicitudes.application.port.out.BorradorSolicitudRepository;

@Service
public class BorradorSolicitud implements BorradorSolicitudUseCase {
    private final BorradorSolicitudRepository borradores;

    public BorradorSolicitud(BorradorSolicitudRepository borradores) { this.borradores = borradores; }

    @Override
    public Optional<String> consultar(String usuario) {
        return borradores.buscar(usuario);
    }

    @Override
    public void guardar(String usuario, String contenidoJson) {
        borradores.guardar(usuario, contenidoJson);
    }

    @Override
    public void eliminar(String usuario) {
        borradores.eliminar(usuario);
    }
}
