package pe.indumotos.inventario.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.RegistrarMotocicletaUseCase;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase;
import pe.indumotos.inventario.application.port.out.RegistroGuiaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.ubicaciones.application.port.out.UbicacionRepository;

@Service
public class RegistroGuia implements RegistroGuiaUseCase {
    private final RegistroGuiaRepository guias;
    private final RegistrarMotocicletaUseCase registrar;
    private final UbicacionRepository ubicaciones;

    public RegistroGuia(RegistroGuiaRepository guias, RegistrarMotocicletaUseCase registrar, UbicacionRepository ubicaciones) {
        this.guias = guias;
        this.registrar = registrar;
        this.ubicaciones = ubicaciones;
    }

    @Override
    public Estado consultar(long id) {
        Integer recibidas = guias.recibidas(id);
        if (recibidas == null) throw ReglaNegocioException.noEncontrado("Guía no encontrada.");
        boolean terminado = guias.terminada(id);
        int registradas = guias.registradas(id);
        var borradores = guias.borradores(id);
        return new Estado(terminado, recibidas, registradas, borradores, version(terminado, recibidas, registradas, borradores));
    }

    /** Huella SHA-256 del estado: igual mientras nadie guarde ni finalice la guía. */
    static String version(boolean terminado, int recibidas, int registradas, java.util.List<Borrador> borradores) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            String texto = terminado + "|" + recibidas + "|" + registradas + "|" + borradores;
            return java.util.HexFormat.of().formatHex(digest.digest(texto.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    @Transactional
    public Estado guardar(long id, int posicion, Borrador b, String usuario, String versionEsperada) {
        int recibidas = bloquear(id);
        // Con la guía bloqueada, se comprueba que nadie la cambió desde que este dispositivo la vio.
        if (versionEsperada != null && !versionEsperada.equals(consultar(id).version()))
            throw ReglaNegocioException.conflicto("La guía cambió en otro dispositivo. Revisa los borradores antes de volver a guardar.");
        if (guias.terminada(id)) throw ReglaNegocioException.conflicto("Esta guía ya está terminada.");
        int registradas = guias.registradas(id);
        if (posicion < 1 || posicion > recibidas - registradas || b == null)
            throw ReglaNegocioException.invalido("La posición no corresponde a una moto pendiente.");
        String[] campos = {b.marca(),b.modelo(),b.color(),b.chasisCompleto(),b.numeroMotor(),b.dua(),b.itemDua()};
        for (String campo : campos) if (campo == null || campo.isBlank() || campo.length() > 120)
            throw ReglaNegocioException.invalido("Completa los siete campos; máximo 120 caracteres cada uno.");
        String marca = b.marca().trim(), modelo = b.modelo().trim(), color = b.color().trim();
        if (guias.modeloInactivo(marca, modelo))
            throw ReglaNegocioException.invalido("Este modelo está inactivo. Solicita su revisión al responsable del catálogo.");
        if (guias.combinacionInactiva(marca, modelo, color))
            throw ReglaNegocioException.invalido("Esta combinación está inactiva. Solicita su revisión al responsable del catálogo.");
        if (guias.chasisEnUso(id, posicion, b.chasisCompleto().trim()))
            throw ReglaNegocioException.conflicto("El chasis ya figura en otra ficha o borrador.");
        if (guias.motorEnUso(id, posicion, b.numeroMotor().trim()))
            throw ReglaNegocioException.invalido("El número de motor ya figura en otra ficha o borrador.");
        // Guardar confirma los datos leídos en la guía; no se crea inventario hasta finalizarla.
        guias.asegurarCatalogo(marca, modelo, color, usuario);
        guias.guardarBorrador(id, new Borrador(posicion, marca, modelo, color, b.chasisCompleto().trim(),
            b.numeroMotor().trim(), b.dua().trim(), b.itemDua().trim()), usuario);
        return consultar(id);
    }

    @Override
    @Transactional
    public Estado finalizar(long id, long almacenId, String usuario) {
        int recibidas = bloquear(id);
        if (guias.terminada(id)) throw ReglaNegocioException.conflicto("Esta guía ya está terminada.");
        var almacen = ubicaciones.sede(almacenId);
        if (almacen == null || !"ALMACEN".equals(almacen.tipo()))
            throw ReglaNegocioException.invalido("Selecciona el almacén que recibió la guía.");
        Estado estado = consultar(id);
        int pendientes = recibidas - estado.registradas();
        if (pendientes < 0 || estado.borradores().size() != pendientes)
            throw ReglaNegocioException.invalido("Guarda todos los bloques pendientes antes de finalizar.");
        for (int i = 0; i < pendientes; i++) {
            Borrador b = estado.borradores().get(i);
            if (b.posicion() != i + 1) throw ReglaNegocioException.invalido("Falta un bloque pendiente.");
            registrar.ejecutar(id, b.marca(), b.modelo(), b.color(), b.chasisCompleto(),
                b.numeroMotor(), b.dua(), b.itemDua(), usuario);
        }
        for (long motoId : guias.motosDeLaGuia(id)) {
            var actual = ubicaciones.actual(motoId);
            if (actual == null) ubicaciones.registrar(motoId, almacenId, usuario);
            else if (actual.destinoId() != almacenId)
                throw ReglaNegocioException.conflicto("Una moto de la guía figura en otro lugar. Revisa su ubicación antes de finalizar.");
        }
        guias.confirmar(id, almacenId, usuario);
        return consultar(id);
    }

    private int bloquear(long id) {
        Integer cantidad = guias.bloquear(id);
        if (cantidad == null) throw ReglaNegocioException.noEncontrado("Guía no encontrada.");
        return cantidad;
    }
}
