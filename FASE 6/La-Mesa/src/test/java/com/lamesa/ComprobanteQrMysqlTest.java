package com.lamesa;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.lamesa.dto.ComprobanteReserva;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.ComprobanteService;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** B13 / HU-04: comprobante 08B y QR del titular contra MySQL de integración 3326. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(ComprobanteQrMysqlTest.TiempoPruebas.class)
@Transactional
class ComprobanteQrMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired Clock reloj;
    @Autowired ComprobanteService servicio;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration static class TiempoPruebas {
        @Bean @Primary Clock relojComprobantePruebas() {
            return Clock.fixed(Instant.parse("2030-01-15T15:00:00Z"), ZoneId.of("America/Bogota"));
        }
    }

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            jdbc.execute("SET timestamp=UNIX_TIMESTAMP('2030-01-15 10:00:00')");
            fechaSqlControlada = true;
        }
    }
    @AfterEach void limpiar() {
        try { if (fechaSqlControlada) jdbc.execute("SET timestamp=DEFAULT"); }
        finally { SecurityContextHolder.clearContext(); }
    }

    long cliente() {
        String correo = "comprobante-" + UUID.randomUUID() + "@test.test";
        String telefono = Long.toString(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT ?,?,?,?,id_rol FROM roles WHERE nombre='CLIENTE'",
            "Cliente Comprobante", correo, telefono, encoder.encode("Clave-" + UUID.randomUUID()));
        return jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo=?", Long.class, correo);
    }
    RequestPostProcessor como(long idUsuario) {
        return user(new UsuarioAutenticado(usuarios.porId(idUsuario).orElseThrow(), reloj));
    }
    RequestPostProcessor comoCorreo(String correo) {
        return user(new UsuarioAutenticado(usuarios.porCorreo(correo).orElseThrow(), reloj));
    }
    int mesa() {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,6,'Fixture B13','LIBRE')", numero);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    long reserva(long cliente, String estado) {
        int idMesa = mesa();
        var clave = new GeneratedKeyHolder();
        String inicial = estado.equals("FINALIZADA") ? "CONFIRMADA" : estado.equals("CANCELADA") ? "PENDIENTE" : estado;
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado) VALUES(?,?,'2030-01-16','13:00','14:00',2,?)",
                Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, cliente); ps.setInt(2, idMesa); ps.setString(3, inicial);
            return ps;
        }, clave);
        long id = clave.getKey().longValue();
        if (!estado.equals(inicial)) jdbc.update("UPDATE reservas SET estado=? WHERE id_reserva=?", estado, id);
        return id;
    }
    String codigo(long idReserva) {
        return jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, idReserva);
    }
    String html(MvcResult result) throws Exception { return result.getResponse().getContentAsString(StandardCharsets.UTF_8); }
    static String decodificar(byte[] png) throws Exception {
        var imagen = ImageIO.read(new ByteArrayInputStream(png));
        assertThat(imagen).as("PNG legible").isNotNull();
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(imagen)))).getText();
    }

    @Test void comprobantePropioMuestraDatosYEnlazaSuQr() throws Exception {
        long c = cliente();long id = reserva(c, "CONFIRMADA");
        var result = mvc.perform(get("/cliente/reservas/{id}/comprobante", id).with(como(c)))
            .andExpect(status().isOk()).andExpect(view().name("cliente/comprobante")).andReturn();
        var comprobante = (ComprobanteReserva) result.getModelAndView().getModel().get("comprobante");
        assertThat(comprobante.codigoUnico()).isEqualTo(codigo(id));
        assertThat(html(result)).contains(codigo(id), "16/01/2030", "13:00 – 14:00", "Confirmada",
                "src=\"/cliente/reservas/" + id + "/qr\"", "alt=\"Código QR de la reserva " + codigo(id) + "\"")
            .doesNotContain("@test.test", "Cliente Comprobante");
    }

    @Test void qrPropioEsPngNoCacheableYDecodificaElCodigoReal() throws Exception {
        long c = cliente();long id = reserva(c, "PENDIENTE");
        var result = mvc.perform(get("/cliente/reservas/{id}/qr", id).with(como(c)))
            .andExpect(status().isOk()).andExpect(content().contentType("image/png")).andReturn();
        assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store").contains("private");
        assertThat(decodificar(result.getResponse().getContentAsByteArray())).isEqualTo(codigo(id));
    }

    @Test void comprobanteDeReservaTerminadaSeConsultaSinPresentarlaActiva() throws Exception {
        long c = cliente();long id = reserva(c, "CANCELADA");
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/comprobante", id).with(como(c))).andExpect(status().isOk()).andReturn()))
            .contains("Cancelada", "ya no está activa");
    }

    @Test void reservaAjenaOInexistenteResponde404EnHtmlYPng() throws Exception {
        long titular = cliente();long otro = cliente();long id = reserva(titular, "CONFIRMADA");
        for (String ruta : List.of("/cliente/reservas/{id}/comprobante", "/cliente/reservas/{id}/qr")) {
            var ajena = mvc.perform(get(ruta, id).with(como(otro))).andExpect(status().isNotFound()).andReturn();
            assertThat(html(ajena)).doesNotContain(codigo(id));
            assertThat(ajena.getResponse().getContentType()).doesNotContain("image/png");
            long inexistente = jdbc.queryForObject("SELECT COALESCE(MAX(id_reserva),0)+1000 FROM reservas", Long.class);
            mvc.perform(get(ruta, inexistente).with(como(titular))).andExpect(status().isNotFound());
        }
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1", "2147483648", "abc"})
    void identificadorInvalidoResponde400(String id) throws Exception {
        long c = cliente();
        mvc.perform(get("/cliente/reservas/" + id + "/comprobante").with(como(c))).andExpect(status().isBadRequest());
        mvc.perform(get("/cliente/reservas/" + id + "/qr").with(como(c))).andExpect(status().isBadRequest());
    }

    @Test void anonimoPersonalYClienteSinPermisoNoAcceden() throws Exception {
        long c = cliente();long id = reserva(c, "CONFIRMADA");
        for (String ruta : List.of("/cliente/reservas/{id}/comprobante", "/cliente/reservas/{id}/qr")) {
            mvc.perform(get(ruta, id)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
            mvc.perform(get(ruta, id).with(comoCorreo("recepcion@restaurante.test"))).andExpect(status().isForbidden());
            mvc.perform(get(ruta, id).with(comoCorreo("admin@restaurante.test"))).andExpect(status().isForbidden());
            mvc.perform(get(ruta, id).with(user("sin-permiso").roles("CLIENTE"))).andExpect(status().isForbidden());
        }
    }

    @Test void servicioExigeAutenticacionYPermisoSinControlador() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> servicio.generarQrPropio(1)).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("sin-permiso", null,
            AuthorityUtils.createAuthorityList("ROLE_CLIENTE")));
        assertThatThrownBy(() -> servicio.obtenerPropio(1)).isInstanceOf(AccessDeniedException.class);
    }

    @Test void consultarComprobanteYQrNoEscribeEnLaBase() throws Exception {
        long c = cliente();long id = reserva(c, "CONFIRMADA");
        int reservas = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        int notificaciones = jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones", Integer.class);
        String estado = jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id);
        mvc.perform(get("/cliente/reservas/{id}/comprobante", id).with(como(c))).andExpect(status().isOk());
        mvc.perform(get("/cliente/reservas/{id}/qr", id).with(como(c))).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(reservas);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones", Integer.class)).isEqualTo(notificaciones);
        assertThat(jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id)).isEqualTo(estado);
    }

    @Test void flujo07a08a08BCreaYMuestraElComprobanteConQrValido() throws Exception {
        long c = cliente();int idMesa = mesa();
        String resultados = html(mvc.perform(get("/disponibilidad/resultados").with(como(c)).param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isOk()).andExpect(view().name("disponibilidad/resultados")).andReturn());
        assertThat(resultados).contains("action=\"/cliente/reservas/nueva\"", "value=\"" + idMesa + "\"");
        mvc.perform(get("/cliente/reservas/nueva").with(como(c)).param("fecha", "2030-01-16").param("horaInicio", "13:00")
                .param("horaFin", "14:00").param("personas", "2").param("idMesa", "" + idMesa))
            .andExpect(status().isOk()).andExpect(view().name("reservas/nueva")).andExpect(model().attributeExists("mesaSeleccionada"));
        var creada = mvc.perform(post("/cliente/reservas").with(como(c)).with(csrf()).param("fecha", "2030-01-16").param("horaInicio", "13:00")
                .param("horaFin", "14:00").param("personas", "2").param("idMesa", "" + idMesa))
            .andExpect(status().isSeeOther()).andExpect(redirectedUrlPattern("/cliente/reservas/*/comprobante")).andReturn();
        String destino = creada.getResponse().getRedirectedUrl();
        long id = jdbc.queryForObject("SELECT id_reserva FROM reservas WHERE id_mesa=? AND id_cliente=?", Long.class, idMesa, c);
        assertThat(destino).isEqualTo("/cliente/reservas/" + id + "/comprobante");
        assertThat(html(mvc.perform(get(destino).with(como(c))).andExpect(status().isOk()).andReturn())).contains(codigo(id));
        byte[] png = mvc.perform(get("/cliente/reservas/{id}/qr", id).with(como(c))).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsByteArray();
        assertThat(decodificar(png)).isEqualTo(codigo(id));
    }
}
