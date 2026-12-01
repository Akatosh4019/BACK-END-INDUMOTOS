package pe.indumotos.inventario.application.service;

import java.time.OffsetDateTime;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase;
import pe.indumotos.inventario.application.port.out.DisponibilidadRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class DisponibilidadService implements DisponibilidadUseCase {
    private final DisponibilidadRepository motos;

    public DisponibilidadService(DisponibilidadRepository motos) { this.motos = motos; }

    @Override
    public Pagina buscar(String chasis, int pagina) {
        if (pagina < 0 || chasis == null
                || chasis.trim().length() < 4 || chasis.trim().length() > 120)
            throw ReglaNegocioException.invalido("Escribe el chasis o al menos cuatro caracteres");
        String filtro = "%"
                + chasis.trim().toUpperCase()
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_")
                + "%";
        long total = motos.contarPorChasis(filtro);
        var ids = motos.idsPorChasis(filtro, 10, (long) pagina * 10);
        return new Pagina(ids.stream().map(this::consultar).toList(), pagina, total);
    }

    @Override
    public Unidad consultar(long id) {
        return derivar(motos.hechos(id)
                .orElseThrow(() -> ReglaNegocioException.noEncontrado("Moto no encontrada")));
    }

    @Override
    public List<Unidad> consultarVarias(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        var porId = new java.util.HashMap<Long, Hechos>();
        motos.hechosVarios(ids).forEach(h -> porId.put(h.id(), h));
        return ids.stream()
                .filter(porId::containsKey)
                .map(id -> derivar(porId.get(id)))
                .toList();
    }

    /**
     * HU-22: decide un único estado con prioridad VENDIDA, EN_TRANSITO, BLOQUEADA, EN_REVISION,
     * ASIGNADA, SIN_UBICACION y DISPONIBLE. Solo una moto DISPONIBLE puede ofrecerse al cliente.
     */
    public static Unidad derivar(Hechos h) {
        if (h.ventaEn() != null)
            return unidad(h, "VENDIDA", "Pago y comprobante registrados",
                    h.ventaEn(), h.ventaPor());
        if (h.envioEn() != null)
            return unidad(h, "EN_TRANSITO", "Envío pendiente de recepción",
                    h.envioEn(), h.envioPor());
        if ("BLOQUEADA".equals(h.bloqueoEstado()))
            return unidad(h, "BLOQUEADA", h.bloqueoMotivo(),
                    h.bloqueoEn(), h.bloqueoPor());
        if (h.diferenciaCampo() != null)
            return unidad(h, "EN_REVISION",
                    "Diferencia de datos en revisión: " + campo(h.diferenciaCampo()),
                    h.diferenciaEn(), h.diferenciaPor());
        if (h.asignadaEn() != null)
            return unidad(h, "ASIGNADA", "Asignada a una solicitud",
                    h.asignadaEn(), h.asignadaPor());

        boolean habilitadaDespues = h.bloqueoEn() != null;
        OffsetDateTime fecha = habilitadaDespues ? h.bloqueoEn() : h.ubicacionEn();
        String por = habilitadaDespues ? h.bloqueoPor() : h.ubicacionPor();
        if (h.ubicacion() == null)
            return unidad(h, "SIN_UBICACION", "No hay ubicación confirmada", fecha, por);
        return unidad(h, "DISPONIBLE",
                habilitadaDespues ? h.bloqueoMotivo() : "Sin bloqueo registrado",
                fecha, por);
    }

    private static Unidad unidad(Hechos h, String estado, String motivo, OffsetDateTime fecha,
            String por) {
        return new Unidad(
                h.id(), h.chasis(), h.marca(), h.modelo(), h.color(), h.ubicacion(),
                estado, motivo, fecha, por,
                "DISPONIBLE".equals(estado));
    }

    static String campo(String campo) {
        return switch (campo) {
            case "marca" -> "marca";
            case "modelo" -> "modelo";
            case "color" -> "color";
            case "chasisCompleto" -> "chasis";
            case "numeroMotor" -> "número de motor";
            case "dua" -> "DUA";
            case "itemDua" -> "ítem del DUA";
            default -> campo;
        };
    }

    @Override
    public List<Evento> historial(long id) {
        consultar(id);
        return motos.historial(id);
    }

    @Override
    @Transactional
    public Unidad cambiar(long id, String estado, String motivo, String actor) {
        if (!"BLOQUEADA".equals(estado) && !"HABILITADA".equals(estado))
            throw ReglaNegocioException.invalido("Estado no válido");
        if (motivo == null || motivo.isBlank() || motivo.trim().length() > 500)
            throw ReglaNegocioException.invalido("Escribe un motivo de hasta 500 caracteres");
        if (!motos.bloquearMoto(id))
            throw ReglaNegocioException.noEncontrado("Moto no encontrada");

        var actual = consultar(id);
        if ("VENDIDA".equals(actual.estado()) || "EN_TRANSITO".equals(actual.estado()))
            throw ReglaNegocioException.conflicto(
                    "No se puede cambiar una moto vendida o en tránsito");
        if ("HABILITADA".equals(estado) && "SIN_UBICACION".equals(actual.estado()))
            throw ReglaNegocioException.conflicto("Confirma primero su ubicación");
        if ("HABILITADA".equals(estado) && "EN_REVISION".equals(actual.estado()))
            throw ReglaNegocioException.conflicto(
                    "Resuelve primero la diferencia de datos pendiente");
        motos.registrar(id, estado, motivo.trim(), actor);
        return consultar(id);
    }
}
