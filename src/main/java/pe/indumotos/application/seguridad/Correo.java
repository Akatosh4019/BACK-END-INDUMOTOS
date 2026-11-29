package pe.indumotos.application.seguridad;

/** Envío de correos del sistema (códigos de recuperación y avisos de seguridad). */
public interface Correo {
    /** true si hay un servidor de correo configurado en el .env. */
    boolean configurado();

    /** Envía un correo de texto. No espera la respuesta del servidor de correo. */
    void enviar(String para, String asunto, String texto);

    /** "luciana@gmail.com" → "lu•••••@gmail.com", para mostrar sin revelar el correo completo. */
    static String enmascarar(String correo) {
        if (correo == null || !correo.contains("@")) return "";
        String[] partes = correo.split("@", 2);
        String nombre = partes[0];
        String visible = nombre.length() <= 2 ? nombre.substring(0, 1) : nombre.substring(0, 2);
        return visible + "•••••@" + partes[1];
    }
}
