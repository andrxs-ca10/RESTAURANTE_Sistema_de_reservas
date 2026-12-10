package com.lamesa;

import com.lamesa.dto.NotificacionVista;
import com.lamesa.dto.ResultadoEnvio;
import com.lamesa.service.EntregaNotificacionService;
import com.lamesa.service.NotificacionReservaService;
import com.lamesa.security.UsuarioAutenticado;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** B12 en modo local de desarrollo: registro transaccional, entrega tras el commit y bandeja propia. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@TestPropertySource(properties = "la-mesa.mail.modo=local")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class NotificacionReservaMysqlTest extends NotificacionBaseMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired NotificacionReservaService notificaciones;
    @Autowired EntregaNotificacionService entrega;
    MockMvc mvc;

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    static Path archivo(long idNotificacion) { return Path.of(".local-mail", "notificacion-" + idNotificacion + ".eml"); }
    static long archivosConCodigo(String codigo) throws Exception {
        Path carpeta = Path.of(".local-mail");
        if (!Files.isDirectory(carpeta)) return 0;
        try (Stream<Path> archivos = Files.list(carpeta)) {
            return archivos.filter(p -> p.getFileName().toString().startsWith("notificacion-")).filter(p -> {
                try { return Files.readString(p, StandardCharsets.UTF_8).contains(codigo); } catch (Exception e) { return false; }
            }).count();
        }
    }
    RequestPostProcessor actor(long cliente) { return user(new UsuarioAutenticado(usuarios.porId(cliente).orElseThrow(), reloj)); }

    @Test void creacionRegistraUnaFilaEnLaTransaccionYEntregaSoloDespuesDelCommit() throws Exception {
        long c = cliente();int m = mesa();como(c);
        long[] ids = new long[2];
        enTransaccion(estado -> {
            var creada = reservas.crear(formulario(m));
            ids[0] = creada.idReserva();ids[1] = notificacionDe(creada.idReserva());
            assertThat(estadoEnvio(ids[1])).isEqualTo("PENDIENTE");
            assertThat(Files.exists(archivo(ids[1]))).as("sin entrega antes del commit").isFalse();
            return null;
        });
        esperar("archivo local tras el commit", () -> Files.exists(archivo(ids[1])));
        String contenido = Files.readString(archivo(ids[1]), StandardCharsets.UTF_8);
        String codigo = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, ids[0]);
        assertThat(contenido).contains("To: " + correo(c), codigo);
        var fila = jdbc.queryForMap("SELECT tipo, mensaje, estado_envio, fecha_envio FROM notificaciones WHERE id_notificacion=?", ids[1]);
        assertThat(fila.get("tipo")).isEqualTo(NotificacionReservaService.TIPO_CREACION);
        assertThat((String) fila.get("mensaje")).contains(codigo).hasSizeLessThanOrEqualTo(300);
        // La salida local no es entrega externa: no se marca ENVIADA.
        assertThat(fila.get("estado_envio")).isEqualTo("PENDIENTE");
        assertThat(fila.get("fecha_envio")).isNull();
    }

    @Test void rollbackNoDejaFilaNiEnvio() throws Exception {
        long c = cliente();int m = mesa();como(c);
        String[] codigo = new String[1];
        enTransaccion(estado -> {
            var creada = reservas.crear(formulario(m));
            codigo[0] = creada.codigoUnico();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones WHERE id_reserva=?", Integer.class, creada.idReserva())).isEqualTo(1);
            estado.setRollbackOnly();
            return null;
        });
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE codigo_unico=?", Integer.class, codigo[0])).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones n JOIN reservas r ON r.id_reserva=n.id_reserva WHERE r.id_mesa=?", Integer.class, m)).isZero();
        Thread.sleep(700);
        assertThat(archivosConCodigo(codigo[0])).isZero();
    }

    @Test void eventoRepetidoNoDuplicaFilaNiEntrega() throws Exception {
        long c = cliente();int m = mesa();como(c);
        long idReserva = enTransaccion(estado -> {
            var creada = reservas.crear(formulario(m));
            notificaciones.registrarCreacion(creada.idReserva());
            notificaciones.registrarCreacion(creada.idReserva());
            return creada.idReserva();
        });
        long id = notificacionDe(idReserva);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones WHERE id_reserva=?", Integer.class, idReserva)).isEqualTo(1);
        esperar("entrega local", () -> Files.exists(archivo(id)));
        Thread.sleep(500);
        String codigo = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, idReserva);
        assertThat(archivosConCodigo(codigo)).isEqualTo(1);
        assertThat(entrega.entregar(id).resultado()).isEqualTo(ResultadoEnvio.Resultado.OMITIDO);
    }

    @Test void registrarCreacionExigeUnaTransaccionActiva() {
        assertThatThrownBy(() -> notificaciones.registrarCreacion(1)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test void bandejaMuestraSoloNotificacionesPropiasConSuEstadoTecnico() throws Exception {
        long a = cliente();long b = cliente();long vacio = cliente();
        var propia = crearConfirmando(a, mesa());
        var ajena = crearConfirmando(b, mesa());
        var result = mvc.perform(get("/cliente/notificaciones").with(actor(a))).andExpect(status().isOk())
            .andExpect(view().name("cliente/notificaciones")).andReturn();
        @SuppressWarnings("unchecked") var lista = (List<NotificacionVista>) result.getModelAndView().getModel().get("notificaciones");
        assertThat(lista).extracting(NotificacionVista::codigoReserva).containsExactly(propia.codigoUnico());
        String html = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains(propia.codigoUnico(), "Envío pendiente de confirmación",
                "/cliente/reservas/" + propia.idReserva() + "/comprobante")
            .doesNotContain(ajena.codigoUnico(), correo(a));
        assertThat(mvc.perform(get("/cliente/notificaciones").with(actor(vacio))).andExpect(status().isOk()).andReturn()
            .getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("No tienes notificaciones");
    }

    @Test void bandejaExigeSesionRolYPermiso() throws Exception {
        mvc.perform(get("/cliente/notificaciones")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/cliente/notificaciones").with(user(new UsuarioAutenticado(usuarios.porCorreo("recepcion@restaurante.test").orElseThrow(), reloj))))
            .andExpect(status().isForbidden());
        mvc.perform(get("/cliente/notificaciones").with(user("sin-permiso").roles("CLIENTE"))).andExpect(status().isForbidden());
        assertThatThrownBy(() -> notificaciones.listarPropias()).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
