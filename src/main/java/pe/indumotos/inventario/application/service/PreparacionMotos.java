package pe.indumotos.inventario.application.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Preparación física de cada moto (en caja, en espera, en ensamblaje, armada). Es un dato de la moto,
 * no de una solicitud: fuente única en preparacion_motocicleta_evento (V45).
 *
 * <p>La escriben las Solicitudes de ensamblaje (al atenderse, sus motos quedan armadas) y las
 * Solicitudes de venta (cuando un cliente pide una moto concreta). Ubicación y preparación son
 * dimensiones distintas (revisión con Cristian, 28/10).</p>
 */
@Service
public class PreparacionMotos {
    public static final String ARMADA = "ARMADA";
    public static final List<String> ETAPAS = List.of("EN_CAJA", "EN_ESPERA", "EN_ENSAMBLAJE", ARMADA);

    private final JdbcTemplate jdbc;

    public PreparacionMotos(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public static void validar(String etapa) {
        if (etapa == null || !ETAPAS.contains(etapa))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Preparación no válida.");
    }

    /** Registra la etapa de una moto; {@code actorId} es el id del usuario que la confirma. */
    public void registrar(long motoId, String etapa, String motivo, long actorId) {
        validar(etapa);
        jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta, estado, motivo, id_actor) VALUES (?,?,?,?)",
            motoId, etapa, motivo, actorId);
    }

    /**
     * Registra la etapa en varias motos a nombre de {@code usuario}, omitiendo las que ya están en ella
     * para no duplicar eventos. Devuelve cuántas cambiaron.
     */
    public int registrarVarias(List<Long> motoIds, String etapa, String motivo, String usuario) {
        validar(etapa);
        int cambiadas = 0;
        for (Long motoId : motoIds)
            cambiadas += jdbc.update("INSERT INTO preparacion_motocicleta_evento(id_motocicleta, estado, motivo, id_actor) "
                + "SELECT ?, ?, ?, u.id_usuario FROM usuario u WHERE u.nombre_usuario=? "
                + "AND coalesce((SELECT p.estado FROM preparacion_motocicleta_evento p WHERE p.id_motocicleta=? "
                + "ORDER BY p.id_evento DESC LIMIT 1), '') <> ?",
                motoId, etapa, motivo, usuario, motoId, etapa);
        return cambiadas;
    }
}
