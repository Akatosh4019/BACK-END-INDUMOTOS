package pe.indumotos.inventario.adapter.in.web;

/** Acceso de prueba a la lectura del encabezado If-Match del controlador (mismo paquete). */
public final class RegistroGuiaControllerSoporte {
    private RegistroGuiaControllerSoporte() {}

    public static String versionEsperada(String ifMatch) { return RegistroGuiaController.versionEsperada(ifMatch); }
}
