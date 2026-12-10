package com.lamesa.service;

import com.lamesa.dto.ResultadoEnvio;
import com.lamesa.dto.ResultadoEnvio.Canal;
import com.lamesa.dto.ResultadoEnvio.Resultado;
import com.lamesa.model.EstadoEnvio;
import com.lamesa.repository.NotificacionRepository;
import com.lamesa.repository.NotificacionRepository.DatosEntrega;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Entrega posterior al commit (B12/B14), independiente del proveedor SMTP. Política de un solo proceso:
 * cada notificación se intenta como máximo una vez por proceso; un resultado indeterminado no se reenvía
 * automáticamente y queda PENDIENTE para revisión del responsable.
 */
@Service
@Profile("mysql")
public class EntregaNotificacionService {
    private static final Logger LOG = LoggerFactory.getLogger(EntregaNotificacionService.class);
    private final NotificacionRepository notificaciones;
    private final ObjectProvider<JavaMailSender> correo;
    private final TaskExecutor executor;
    private final Clock reloj;
    private final String modo;
    private final String remitente;
    private final Set<Long> reclamadas = ConcurrentHashMap.newKeySet();

    public EntregaNotificacionService(NotificacionRepository notificaciones, ObjectProvider<JavaMailSender> correo,
                                      @Qualifier("correoExecutor") TaskExecutor executor, Clock reloj, Environment entorno,
                                      @Value("${la-mesa.mail.modo:smtp}") String modo,
                                      @Value("${la-mesa.mail.remitente:no-reply@lamesa.local}") String remitente) {
        if (modo.equals("local") && (!entorno.acceptsProfiles(Profiles.of("dev")) || entorno.acceptsProfiles(Profiles.of("prod")))) {
            throw new IllegalStateException("La salida de correo local requiere perfil dev sin prod");
        }
        this.notificaciones = notificaciones;
        this.correo = correo;
        this.executor = executor;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
        this.modo = modo;
        this.remitente = remitente;
    }

    /** Llamado desde afterCommit: nunca dentro de la transacción de creación. */
    public void encolar(long idNotificacionInterno) {
        try {
            executor.execute(() -> entregar(idNotificacionInterno));
        } catch (TaskRejectedException rechazo) {
            LOG.warn("Notificación {} no encolada; permanece PENDIENTE para revisión.", idNotificacionInterno);
        }
    }

    public ResultadoEnvio entregar(long idNotificacionInterno) {
        Canal canal = modo.equals("local") ? Canal.LOCAL : Canal.SMTP;
        if (!reclamadas.add(idNotificacionInterno)) {
            return new ResultadoEnvio(canal, Resultado.OMITIDO, "ya intentada en este proceso");
        }
        try {
            var datos = notificaciones.datosEntrega(idNotificacionInterno).orElse(null);
            if (datos == null || datos.estado() != EstadoEnvio.PENDIENTE) {
                return new ResultadoEnvio(canal, Resultado.OMITIDO, "sin entrega pendiente");
            }
            return canal == Canal.LOCAL ? entregarLocal(datos) : entregarSmtp(datos);
        } catch (RuntimeException error) {
            LOG.warn("Entrega de la notificación {} sin resultado confirmado; no se reintenta automáticamente.", idNotificacionInterno);
            return new ResultadoEnvio(canal, Resultado.INDETERMINADO, "error no clasificado");
        }
    }

    /** Representación local de desarrollo: no es entrega externa y la fila permanece PENDIENTE. */
    private ResultadoEnvio entregarLocal(DatosEntrega datos) {
        try {
            Path carpeta = Path.of(".local-mail");
            Files.createDirectories(carpeta);
            Path temporal = Files.createTempFile(carpeta, "notificacion-" + datos.idNotificacion(), ".tmp");
            try {
                Files.writeString(temporal, "To: " + datos.correo() + "\nSubject: Reserva registrada · La Mesa\n\n"
                    + datos.mensaje() + "\n");
                Files.move(temporal, carpeta.resolve("notificacion-" + datos.idNotificacion() + ".eml"), StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temporal);
            }
            return new ResultadoEnvio(Canal.LOCAL, Resultado.CONFIRMADO, "archivo local");
        } catch (IOException error) {
            notificaciones.marcar(datos.idNotificacion(), EstadoEnvio.FALLIDA, null);
            LOG.warn("No se pudo escribir la notificación local {}.", datos.idNotificacion());
            return new ResultadoEnvio(Canal.LOCAL, Resultado.FALLIDO, "escritura local");
        }
    }

    private ResultadoEnvio entregarSmtp(DatosEntrega datos) {
        JavaMailSender emisor = correo.getIfAvailable();
        if (emisor == null) {
            notificaciones.marcar(datos.idNotificacion(), EstadoEnvio.FALLIDA, null);
            LOG.warn("Notificación {} no enviada: SMTP sin configurar.", datos.idNotificacion());
            return new ResultadoEnvio(Canal.SMTP, Resultado.FALLIDO, "smtp sin configurar");
        }
        var mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(datos.correo());
        mensaje.setSubject("Reserva " + datos.codigoReserva() + " registrada · La Mesa");
        mensaje.setText(datos.mensaje());
        try {
            emisor.send(mensaje);
        } catch (RuntimeException error) {
            if (rechazoDefinitivo(error)) {
                notificaciones.marcar(datos.idNotificacion(), EstadoEnvio.FALLIDA, null);
                LOG.warn("Notificación {} rechazada antes de su aceptación por el canal SMTP.", datos.idNotificacion());
                return new ResultadoEnvio(Canal.SMTP, Resultado.FALLIDO, "rechazo previo a la aceptación");
            }
            // El servidor pudo aceptar el mensaje antes del corte: no se marca enviada ni fallida y no se reenvía.
            LOG.warn("Notificación {} con resultado SMTP indeterminado; revisar antes de cualquier reintento manual.", datos.idNotificacion());
            return new ResultadoEnvio(Canal.SMTP, Resultado.INDETERMINADO, "posible aceptación sin confirmar");
        }
        notificaciones.marcar(datos.idNotificacion(), EstadoEnvio.ENVIADA, LocalDateTime.now(reloj));
        return new ResultadoEnvio(Canal.SMTP, Resultado.CONFIRMADO, "aceptado por smtp");
    }

    /** Fallos que ocurren antes de que el servidor pueda aceptar el mensaje. */
    public static boolean rechazoDefinitivo(Throwable error) {
        if (error instanceof MailAuthenticationException || error instanceof MailPreparationException
                || error instanceof MailParseException) {
            return true;
        }
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConnectException || causa instanceof UnknownHostException
                    || causa instanceof NoRouteToHostException
                    || causa instanceof jakarta.mail.AuthenticationFailedException
                    || causa instanceof jakarta.mail.internet.AddressException) {
                return true;
            }
            if (causa.getCause() == causa) break;
        }
        return false;
    }
}
