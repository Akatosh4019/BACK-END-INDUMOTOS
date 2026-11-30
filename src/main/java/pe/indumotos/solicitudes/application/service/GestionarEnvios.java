package pe.indumotos.solicitudes.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.solicitudes.application.port.in.GestionarEnviosUseCase;
import pe.indumotos.solicitudes.application.port.out.EnvioRepository;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;

@Service
public class GestionarEnvios implements GestionarEnviosUseCase {
    private final EnvioRepository envios;
    private final UbicacionRepository ubicaciones;

    public GestionarEnvios(EnvioRepository envios, UbicacionRepository ubicaciones) {
        this.envios = envios;
        this.ubicaciones = ubicaciones;
    }

    @Override
    public List<Envio> listar(long solicitudId) {
        if (!envios.existeSolicitud(solicitudId)) throw ReglaNegocioException.noEncontrado("Solicitud no encontrada.");
        return envios.listar(solicitudId);
    }

    @Override
    public Envio activoDeMotocicleta(long motocicletaId) {
        return envios.activoDeMotocicleta(motocicletaId).orElse(null);
    }

    @Override
    @Transactional
    public List<Envio> despachar(long solicitudId, String usuario) {
        long destinoId = bloquearSolicitud(solicitudId);
        if (!"ATENDIDA".equals(envios.estadoSolicitud(solicitudId)))
            throw ReglaNegocioException.conflicto("Confirma primero la preparación completa.");
        var destino = ubicaciones.sede(destinoId);
        if (destino == null || !"TIENDA".equals(destino.tipo()))
            throw ReglaNegocioException.conflicto("La solicitud debe tener una tienda de destino activa.");
        if (!listar(solicitudId).isEmpty()) throw ReglaNegocioException.conflicto("La salida ya fue registrada.");
        var unidades = envios.unidadesAsignadas(solicitudId);
        if (unidades.size() != envios.unidadesSolicitadas(solicitudId) || unidades.isEmpty())
            throw ReglaNegocioException.conflicto("La solicitud no tiene todas las unidades asignadas.");
        for (var unidad : unidades) {
            ubicaciones.bloquearMotocicleta(unidad.id());
            if (ubicaciones.enTransito(unidad.id()))
                throw ReglaNegocioException.conflicto("La moto " + unidad.chasis() + " ya está en tránsito.");
            if (!"ALMACEN".equals(unidad.origenTipo()))
                throw ReglaNegocioException.conflicto("La moto " + unidad.chasis() + " no tiene ubicación confirmada en almacén.");
            envios.despachar(solicitudId, unidad.id(), unidad.origenId(), destinoId, usuario);
        }
        return listar(solicitudId);
    }

    @Override
    @Transactional
    public List<Envio> recibir(long solicitudId, long motocicletaId, String usuario) {
        bloquearSolicitud(solicitudId);
        if (!envios.puedeRecibir(usuario, solicitudId))
            throw ReglaNegocioException.prohibido("Solo quien solicitó las motos o Administración puede confirmar su recepción.");
        var pendientes = envios.bloquearPendientes(solicitudId, motocicletaId);
        if (pendientes.isEmpty()) throw ReglaNegocioException.conflicto("Esa motocicleta no está pendiente de recepción.");
        for (var envio : pendientes) {
            ubicaciones.bloquearMotocicleta(envio.motocicletaId());
            var actual = ubicaciones.actual(envio.motocicletaId());
            if (actual == null || actual.destinoId() != envio.origenId())
                throw ReglaNegocioException.conflicto("La ubicación de una moto cambió durante el envío; revisa el caso.");
            ubicaciones.trasladar(envio.motocicletaId(), envio.origenId(), envio.destinoId(), usuario);
            envios.marcarRecibido(solicitudId, envio.motocicletaId(), usuario);
        }
        return listar(solicitudId);
    }

    private long bloquearSolicitud(long id) {
        return envios.bloquearSolicitud(id).orElseThrow(() -> ReglaNegocioException.noEncontrado("Solicitud no encontrada."));
    }
}
