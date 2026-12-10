package com.lamesa;

import com.lamesa.dto.ResultadoEnvio.Resultado;
import com.lamesa.service.EntregaNotificacionService;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * B12 con canal SMTP simulado (sin proveedor real ni credenciales): aceptación confirmada, rechazo previo a la
 * aceptación y resultado indeterminado sin reenvío automático.
 */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@TestPropertySource(properties = "la-mesa.mail.modo=smtp")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class EntregaNotificacionSmtpMysqlTest extends NotificacionBaseMysqlTest {
    @MockitoBean JavaMailSender smtp;
    @Autowired EntregaNotificacionService entrega;

    @BeforeEach void limpiarSimulacion() { reset(smtp); }

    long crearYNotificacion() {
        long c = cliente();
        return notificacionDe(crearConfirmando(c, mesa()).idReserva());
    }

    @Test void aceptacionConfirmadaMarcaEnviadaConFecha() throws Exception {
        long c = cliente();
        var creada = crearConfirmando(c, mesa());
        long id = notificacionDe(creada.idReserva());
        esperar("ENVIADA", () -> estadoEnvio(id).equals("ENVIADA"));
        var mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(smtp, times(1)).send(mensaje.capture());
        assertThat(mensaje.getValue().getTo()).containsExactly(correo(c));
        assertThat(mensaje.getValue().getText()).contains(creada.codigoUnico());
        assertThat(jdbc.queryForObject("SELECT fecha_envio FROM notificaciones WHERE id_notificacion=?", java.time.LocalDateTime.class, id)).isNotNull();
    }

    @Test void conexionRechazadaEsFallidaSinFecha() throws Exception {
        doThrow(new MailSendException("conexión rechazada simulada", new ConnectException())).when(smtp).send(any(SimpleMailMessage.class));
        long id = crearYNotificacion();
        esperar("FALLIDA", () -> estadoEnvio(id).equals("FALLIDA"));
        assertThat(jdbc.queryForObject("SELECT fecha_envio FROM notificaciones WHERE id_notificacion=?", java.time.LocalDateTime.class, id)).isNull();
    }

    @Test void autenticacionRechazadaEsFallida() throws Exception {
        doThrow(new MailAuthenticationException("credenciales simuladas")).when(smtp).send(any(SimpleMailMessage.class));
        long id = crearYNotificacion();
        esperar("FALLIDA", () -> estadoEnvio(id).equals("FALLIDA"));
    }

    @Test void resultadoIndeterminadoQuedaPendienteYNoSeReenvia() throws Exception {
        doThrow(new MailSendException("corte simulado tras DATA", new SocketTimeoutException())).when(smtp).send(any(SimpleMailMessage.class));
        long id = crearYNotificacion();
        verify(smtp, timeout(8000).times(1)).send(any(SimpleMailMessage.class));
        Thread.sleep(500);
        assertThat(estadoEnvio(id)).isEqualTo("PENDIENTE");
        // Ni un nuevo intento explícito ni otro evento provocan un segundo envío en este proceso.
        assertThat(entrega.entregar(id).resultado()).isEqualTo(Resultado.OMITIDO);
        verify(smtp, times(1)).send(any(SimpleMailMessage.class));
    }

    @Test void clasificacionDeErroresSmtp() {
        assertThat(EntregaNotificacionService.rechazoDefinitivo(new MailSendException("x", new ConnectException()))).isTrue();
        assertThat(EntregaNotificacionService.rechazoDefinitivo(new MailAuthenticationException("x"))).isTrue();
        assertThat(EntregaNotificacionService.rechazoDefinitivo(new MailSendException("x", new SocketTimeoutException()))).isFalse();
        assertThat(EntregaNotificacionService.rechazoDefinitivo(new MailSendException("x"))).isFalse();
    }
}
