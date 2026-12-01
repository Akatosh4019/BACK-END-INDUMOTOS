package pe.indumotos.inventario.application.port.in;

import java.util.Map;
import pe.indumotos.inventario.domain.Motocicleta;

/** Caso de uso: registrar la ficha de una moto que llegó con una guía. */
public interface RegistrarMotocicletaUseCase {
    /** El chasis ya pertenece a otra ficha. */
    class ChasisDuplicado extends IllegalArgumentException {
        private final long fichaExistenteId;

        public ChasisDuplicado(long fichaExistenteId) {
            super("El chasis completo ya está registrado.");
            this.fichaExistenteId = fichaExistenteId;
        }

        public long fichaExistenteId() { return fichaExistenteId; }
    }

    /** Errores por campo de la ficha. */
    class DatosInvalidos extends IllegalArgumentException {
        private final Map<String, String> errores;

        public DatosInvalidos(Map<String, String> errores) {
            super("Datos inválidos para registrar la ficha");
            this.errores = Map.copyOf(errores);
        }

        public Map<String, String> errores() { return errores; }
    }

    Motocicleta ejecutar(long llegadaId, String marca, String modelo, String color,
            String chasisCompleto,
                         String numeroMotor, String dua, String itemDua, String creadorUsuario);

    Motocicleta consultar(long id);
}
