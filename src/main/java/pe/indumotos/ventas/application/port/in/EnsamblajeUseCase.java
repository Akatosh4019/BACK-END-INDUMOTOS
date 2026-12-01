package pe.indumotos.ventas.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Puerto de entrada: Pedidos de ensamblaje. Facturación (VENTA_ATENDER) pide armar una moto en caja a un mecánico con
 * cuenta; el mecánico (PREPARACION_ACTUALIZAR) ve solo sus pedidos y guarda el avance. También coordina el envío de
 * las reposiciones de tienda a Almacén. Reglas de estados: {@link pe.indumotos.ventas.domain.FlujoPedidoArmado}.
 */
public interface EnsamblajeUseCase {
    record Entrada(long motocicletaId, String mecanico, String observacion, Long reposicionId) {}

    record Pedido(long id, long motocicletaId, String marca, String modelo, String color, String chasis, String mecanico,
        String estado, String observacion, String solicitante, OffsetDateTime fecha, Long reposicionId,
        OffsetDateTime actualizadoEn, String vistoPor, OffsetDateTime vistoEn) {}

    /** {@code estadoEsperado} y {@code actualizadoEn}: lo que el mecánico vio, para no pisar un cambio ajeno. */
    record Cambio(String estado, String estadoEsperado, OffsetDateTime actualizadoEn, boolean confirmarTerminada,
        String motivo) {}

    record Edicion(String mecanico, String observacion, String motivo, String estadoEsperado, OffsetDateTime actualizadoEn, Long motocicletaId) {
        public Edicion(String mecanico,String observacion,String motivo,String estadoEsperado,OffsetDateTime actualizadoEn){this(mecanico,observacion,motivo,estadoEsperado,actualizadoEn,null);}
    }
    record Anulacion(String motivo, String estadoEsperado, OffsetDateTime actualizadoEn) {}
    Pedido editar(long id, Edicion cambio, String actor);
    Pedido anular(long id, Anulacion cambio, String actor);

    record Evento(String estado, String actor, String motivo, OffsetDateTime fecha) {}

    record Envio(long id, OffsetDateTime enviadaEn, String coordinador) {}

    List<String> mecanicos(String actor);

    List<Pedido> listar(String actor);

    /** Abre el pedido; si lo abre su mecánico, queda como visto. */
    Pedido ver(long id, String actor);

    List<Evento> historial(long id, String actor);

    Pedido crear(Entrada e, String actor);

    void avanzar(long id, Cambio cambio, String actor);

    List<Envio> envios(String actor);

    void enviar(long id, String actor);
}
