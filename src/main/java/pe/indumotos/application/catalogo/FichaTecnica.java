package pe.indumotos.application.catalogo;

import java.math.BigDecimal;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ficha técnica de un modelo del catálogo.
 *
 * <p>La motorización decide qué datos aplican: una moto a combustión tiene cilindrada y
 * rendimiento por galón; una eléctrica tiene potencia en watts, autonomía, batería y tiempo
 * de carga. {@link #normalizada()} valida esas reglas (las mismas que impone la migración V40)
 * y devuelve una copia limpia lista para guardar.</p>
 */
public record FichaTecnica(String motorizacion, Long idTipo,
    Integer cilindradaCc, BigDecimal rendimientoKmGal, BigDecimal potenciaHp,
    Integer potenciaW, Integer autonomiaKm, String bateria, BigDecimal tiempoCargaH,
    String transmision, String frenoDelantero, String frenoTrasero, String garantia,
    boolean destacado, int orden) {

    public static final String COMBUSTION = "COMBUSTION";
    public static final String ELECTRICA = "ELECTRICA";

    public FichaTecnica normalizada() {
        String motor = motorizacion == null || motorizacion.isBlank() ? null
            : motorizacion.trim().toUpperCase(Locale.ROOT);
        if (motor != null && !COMBUSTION.equals(motor) && !ELECTRICA.equals(motor))
            throw invalido("La motorización debe ser Combustión o Eléctrica");
        if (idTipo != null && idTipo <= 0) throw invalido("El tipo de moto no es válido");

        rango(cilindradaCc, 25, 2000, "La cilindrada debe estar entre 25 y 2000 cc");
        rango(rendimientoKmGal, "0", "999", "El rendimiento debe ser mayor que 0 y hasta 999 km/gal");
        rango(potenciaHp, "0", "300", "La potencia debe ser mayor que 0 y hasta 300 HP");
        rango(potenciaW, 100, 50000, "La potencia eléctrica debe estar entre 100 y 50000 W");
        rango(autonomiaKm, 1, 1000, "La autonomía debe estar entre 1 y 1000 km");
        rango(tiempoCargaH, "0", "48", "El tiempo de carga debe ser mayor que 0 y hasta 48 horas");
        if (orden < 0 || orden > 999) throw invalido("El orden debe estar entre 0 y 999");

        String bat = texto(bateria, 80, "La batería admite hasta 80 caracteres");
        if (ELECTRICA.equals(motor) && (cilindradaCc != null || rendimientoKmGal != null))
            throw invalido("Una moto eléctrica no tiene cilindrada ni rendimiento por galón");
        if (COMBUSTION.equals(motor) && (potenciaW != null || autonomiaKm != null || bat != null || tiempoCargaH != null))
            throw invalido("Una moto a combustión no tiene batería, autonomía ni tiempo de carga");

        return new FichaTecnica(motor, idTipo, cilindradaCc, rendimientoKmGal, potenciaHp,
            potenciaW, autonomiaKm, bat, tiempoCargaH,
            texto(transmision, 40, "La transmisión admite hasta 40 caracteres"),
            texto(frenoDelantero, 60, "El freno delantero admite hasta 60 caracteres"),
            texto(frenoTrasero, 60, "El freno trasero admite hasta 60 caracteres"),
            texto(garantia, 80, "La garantía admite hasta 80 caracteres"),
            destacado, orden);
    }

    private static void rango(Integer valor, int min, int max, String mensaje) {
        if (valor != null && (valor < min || valor > max)) throw invalido(mensaje);
    }

    /** Rango con mínimo excluido y máximo incluido, para medidas decimales. */
    private static void rango(BigDecimal valor, String minExcluido, String max, String mensaje) {
        if (valor != null && (valor.compareTo(new BigDecimal(minExcluido)) <= 0
            || valor.compareTo(new BigDecimal(max)) > 0)) throw invalido(mensaje);
    }

    private static String texto(String valor, int maximo, String mensaje) {
        if (valor == null || valor.isBlank()) return null;
        String limpio = valor.trim();
        if (limpio.length() > maximo) throw invalido(mensaje);
        return limpio;
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
