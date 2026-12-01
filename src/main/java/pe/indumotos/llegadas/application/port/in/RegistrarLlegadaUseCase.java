package pe.indumotos.llegadas.application.port.in;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pe.indumotos.llegadas.domain.Llegada;

/** Caso de uso: registrar la llegada de una guía y consultar las llegadas. */
public interface RegistrarLlegadaUseCase {
    /** Errores por campo del formulario de llegada. */
    class DatosInvalidos extends IllegalArgumentException {
        private final Map<String, String> errores;

        public DatosInvalidos(Map<String, String> errores) {
            super("Datos inválidos para registrar la llegada");
            this.errores = Map.copyOf(errores);
        }

        public Map<String, String> errores() { return errores; }
    }

    record PaginaLlegadas(List<Llegada> items, int pagina, int tamano, long totalElementos,
            long totalPaginas) {}

    Llegada ejecutar(String numeroGuia, String receptorUsuario, int cantidadDeclarada,
            int cantidadRecibida,
                     String observacion);

    Llegada consultar(long id);

    List<Llegada> buscarPorGuia(String numeroGuia);

    PaginaLlegadas listar(String numeroGuia, int pagina);

    PaginaLlegadas listar(String numeroGuia, int pagina, String estado);

    PaginaLlegadas listar(String numeroGuia, int pagina, String estado, LocalDate fecha,
            Integer cantidad, String receptor);
}
