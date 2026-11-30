package pe.indumotos.ventas.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import pe.indumotos.ventas.application.port.in.RegistroVentasUseCase.Registro;
import pe.indumotos.ventas.domain.DatosRegistroVenta;
import pe.indumotos.ventas.domain.UnidadRegistrada;

/** Puerto de salida: registros del control de ventas. */
public interface RegistroVentaRepository {
    /** Búsqueda (en minúsculas) por cliente, chasis, GAR o comprobante, y rango de fechas opcional. */
    record Filtro(String texto, LocalDate desde, LocalDate hasta, boolean todos, long cuentaId) {}

    long contar(Filtro filtro);

    /** Una sola consulta para la página. */
    List<Registro> listar(Filtro filtro, int limite, long desde);

    /** El registro si existe y la cuenta lo puede ver (todos, o es quien lo registró). */
    Optional<Registro> leer(long id, boolean todos, long cuentaId);

    /** Bloquea la moto y devuelve su identificación; vacío si no existe. */
    Optional<UnidadRegistrada> bloquearMoto(long motoId);

    void bloquearRegistro(long id);

    Optional<Long> porClave(UUID clave);

    long tiendaDe(long id);

    boolean solicitudDeMoto(long solicitudId, long motoId);

    String estadoSolicitud(long solicitudId);

    Optional<Long> ventaDeMoto(long motoId);

    /** Crea el registro; conflicto si la moto ya tiene uno. */
    long crear(UUID clave, long motoId, long registradorId, long tiendaId, Long solicitudId, Long ventaId,
        DatosRegistroVenta datos, UnidadRegistrada moto);

    void actualizar(long id, Long ventaId, DatosRegistroVenta datos, UnidadRegistrada moto);

    /** Deja constancia del cambio en la bitácora. */
    void auditar(long id, boolean nuevo, DatosRegistroVenta antes, DatosRegistroVenta despues, String actor);
}
