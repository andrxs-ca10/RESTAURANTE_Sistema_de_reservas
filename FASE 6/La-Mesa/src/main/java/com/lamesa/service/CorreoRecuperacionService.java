package com.lamesa.service;

import java.nio.file.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service @Profile("mysql")
public class CorreoRecuperacionService {
    private final String modo,remitente;private final ObjectProvider<JavaMailSender> mail;private final JdbcTemplate jdbc;
    public CorreoRecuperacionService(@Value("${la-mesa.mail.modo:smtp}") String modo,@Value("${la-mesa.mail.remitente:no-reply@lamesa.local}") String remitente,Environment env,ObjectProvider<JavaMailSender> mail,JdbcTemplate jdbc) {
        if(modo.equals("local") && (!env.acceptsProfiles(org.springframework.core.env.Profiles.of("dev")) || env.acceptsProfiles(org.springframework.core.env.Profiles.of("prod"))))throw new IllegalStateException("La salida de correo local requiere perfil dev sin prod");
        this.modo=modo;this.remitente=remitente;this.mail=mail;this.jdbc=jdbc;
    }
    @Async("correoExecutor") public void enviar(String id,String destinatario,String codigo,int minutos) {
        String estado="FALLIDA";
        try {
            if(modo.equals("local")) {
                Path dir=Path.of(".local-mail");Files.createDirectories(dir);
                // Representación del correo solo en desarrollo: excluida de Git y nunca servida por HTTP.
                Path temporal=Files.createTempFile(dir,id,".tmp");
                try {
                    Files.writeString(temporal,"To: "+destinatario+"\nSubject: Recuperación La Mesa\n\nCódigo: "+codigo+"\nVálido por "+minutos+" minutos.\n");
                    Files.move(temporal,dir.resolve(id+".eml"),StandardCopyOption.ATOMIC_MOVE);
                } finally {Files.deleteIfExists(temporal);}
                estado="LOCAL";
            } else {
                var sender=mail.getIfAvailable();if(sender==null)throw new IllegalStateException("SMTP sin configurar");
                var mensaje=new SimpleMailMessage();mensaje.setFrom(remitente);mensaje.setTo(destinatario);mensaje.setSubject("Recupera tu acceso a La Mesa");mensaje.setText("Tu código es "+codigo+". Válido por "+minutos+" minutos.");sender.send(mensaje);estado="ENVIADA";
            }
        } catch(Exception e) { org.slf4j.LoggerFactory.getLogger(getClass()).warn("No se pudo entregar un correo de recuperación; revisar configuración privada."); }
        jdbc.update("UPDATE recuperaciones_acceso SET estado_envio=? WHERE id=?",estado,id);
    }
}
