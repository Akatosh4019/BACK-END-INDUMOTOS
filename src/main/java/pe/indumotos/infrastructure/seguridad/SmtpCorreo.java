package pe.indumotos.infrastructure.seguridad;

import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import pe.indumotos.application.seguridad.Correo;

/**
 * Envío por SMTP (Gmail, Outlook u otro servidor). Todo se configura en el .env del servidor:
 * CORREO_SERVIDOR, CORREO_PUERTO, CORREO_USUARIO, CORREO_CLAVE (contraseña de aplicación),
 * CORREO_REMITENTE y CORREO_TLS. Sin CORREO_SERVIDOR, el envío queda apagado.
 * El envío ocurre en segundo plano: la respuesta HTTP no revela, por su demora, si un usuario existe.
 */
@Component
public class SmtpCorreo implements Correo {
    private static final Logger LOG = LoggerFactory.getLogger(SmtpCorreo.class);
    private final JavaMailSenderImpl mail;
    private final String remitente;
    private final ExecutorService envios = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "envio-correo"); t.setDaemon(true); return t;
    });

    public SmtpCorreo(@Value("${CORREO_SERVIDOR:}") String servidor,
                      @Value("${CORREO_PUERTO:587}") int puerto,
                      @Value("${CORREO_USUARIO:}") String usuario,
                      @Value("${CORREO_CLAVE:}") String clave,
                      @Value("${CORREO_REMITENTE:}") String remitente,
                      @Value("${CORREO_TLS:true}") boolean tls) {
        if (servidor == null || servidor.isBlank()) {
            this.mail = null;
            this.remitente = "";
            return;
        }
        var m = new JavaMailSenderImpl();
        m.setHost(servidor.trim());
        m.setPort(puerto);
        if (usuario != null && !usuario.isBlank()) {
            m.setUsername(usuario.trim());
            m.setPassword(clave == null ? "" : clave.replace(" ", ""));
        }
        Properties p = m.getJavaMailProperties();
        p.put("mail.smtp.auth", String.valueOf(usuario != null && !usuario.isBlank()));
        p.put("mail.smtp.starttls.enable", String.valueOf(tls));
        p.put("mail.smtp.starttls.required", String.valueOf(tls));
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        p.put("mail.smtp.writetimeout", "10000");
        this.mail = m;
        this.remitente = remitente != null && !remitente.isBlank() ? remitente.trim()
            : (usuario == null ? "" : usuario.trim());
    }

    @Override
    public boolean configurado() { return mail != null && !remitente.isBlank(); }

    @Override
    public void enviar(String para, String asunto, String texto) {
        if (!configurado() || para == null || para.isBlank()) return;
        envios.submit(() -> {
            try {
                var mensaje = new SimpleMailMessage();
                mensaje.setFrom("Indumotos <" + remitente + ">");
                mensaje.setTo(para);
                mensaje.setSubject(asunto);
                mensaje.setText(texto);
                mail.send(mensaje);
            } catch (Exception e) {
                // No se registra el destinatario ni el contenido (pueden incluir un código).
                LOG.warn("No se pudo enviar un correo del sistema: {}", e.getClass().getSimpleName());
            }
        });
    }

    @PreDestroy
    void cerrar() { envios.shutdown(); }
}
