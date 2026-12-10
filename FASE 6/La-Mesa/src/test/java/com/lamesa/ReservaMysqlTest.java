package com.lamesa;

import com.lamesa.repository.ReservaRepository;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(ReservaMysqlTest.TiempoPruebas.class)
@Transactional
class ReservaMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired Clock reloj;
    @MockitoSpyBean ReservaRepository reservas;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration
    static class TiempoPruebas {
        @Bean @Primary
        Clock relojReservaPruebas() {
            return Clock.fixed(Instant.parse("2030-01-15T15:00:00Z"), ZoneId.of("America/Bogota"));
        }
    }

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        jdbc.execute("SET timestamp=UNIX_TIMESTAMP('2030-01-15 10:00:00')");
        fechaSqlControlada = true;
    }

    @AfterEach
    void limpiar() {
        try {
            if (fechaSqlControlada) jdbc.execute("SET timestamp=DEFAULT");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    RequestPostProcessor actorCliente() {
        var cuenta = usuarios.porCorreo("ana.torres@correo.test").orElseThrow();
        return user(new UsuarioAutenticado(cuenta, reloj));
    }

    int mesa(int capacidad, String estado) {
        int numero = ThreadLocalRandom.current().nextInt(1_500_000_000, 2_000_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,?,?,?)",
            numero, capacidad, "Fixture B03", estado);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }

    MockHttpServletRequestBuilder crear(int idMesa) {
        return crear(idMesa, "2030-01-16", "13:00", "14:00", "2");
    }

    MockHttpServletRequestBuilder crear(int idMesa, String fecha, String inicio, String fin, String personas) {
        return post("/cliente/reservas").with(actorCliente()).with(csrf())
            .param("idMesa", Integer.toString(idMesa))
            .param("fecha", fecha)
            .param("horaInicio", inicio)
            .param("horaFin", fin)
            .param("personas", personas);
    }

    int reservasEnMesa(int idMesa) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND fecha='2030-01-16'", Integer.class, idMesa);
    }

    @Test
    void resumenDisponibleMuestraSoloLaMesaSeleccionada() throws Exception {
        int idMesa = mesa(4, "LIBRE");

        mvc.perform(get("/cliente/reservas/nueva").with(actorCliente())
                .param("idMesa", Integer.toString(idMesa)).param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isOk())
            .andExpect(view().name("reservas/nueva"))
            .andExpect(model().attributeHasNoErrors("reserva"))
            .andExpect(model().attributeExists("mesaSeleccionada"));
    }

    @Test
    void insercionUsaIdentidadDeSesionYLeeCodigoYEstadoGeneradosPorSql() throws Exception {
        int idMesa = mesa(4, "LIBRE");
        long idCliente = usuarios.porCorreo("ana.torres@correo.test").orElseThrow().id();
        long idAdministrador = usuarios.porCorreo("admin@restaurante.test").orElseThrow().id();

        mvc.perform(crear(idMesa).param("idCliente", Long.toString(idAdministrador))
                .param("codigoUnico", "NO-DEBE-ACEPTARSE").param("estado", "CANCELADA").param("idReserva", "123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("/cliente/reservas/*/comprobante"));

        var fila = jdbc.queryForMap("SELECT id_cliente,codigo_unico,estado,fecha_creacion FROM reservas WHERE id_mesa=?", idMesa);
        assertThat(((Number) fila.get("id_cliente")).longValue()).isEqualTo(idCliente);
        assertThat((String) fila.get("codigo_unico")).startsWith("RES-").isNotEqualTo("NO-DEBE-ACEPTARSE");
        assertThat((String) fila.get("estado")).isEqualTo("PENDIENTE");
        assertThat(fila.get("fecha_creacion")).isNotNull();
        assertThat(reservas.buscarPropia(((Number) jdbc.queryForObject(
            "SELECT id_reserva FROM reservas WHERE id_mesa=?", Number.class, idMesa)).longValue(), idCliente))
            .hasValueSatisfying(resumen -> {
                assertThat(resumen.codigoUnico()).isEqualTo(fila.get("codigo_unico"));
                assertThat(resumen.estado().name()).isEqualTo("PENDIENTE");
                assertThat(resumen.idMesa()).isEqualTo(idMesa);
            });
    }

    @Test
    void triggerAplicaElEstadoInicialConfiguradoEnLaBase() throws Exception {
        int idMesa = mesa(4, "LIBRE");
        jdbc.update("UPDATE configuraciones_restaurante SET estado_inicial_reserva='CONFIRMADA' WHERE id_configuracion=1");

        mvc.perform(crear(idMesa)).andExpect(status().is3xxRedirection());

        assertThat(jdbc.queryForObject("SELECT estado FROM reservas WHERE id_mesa=?", String.class, idMesa))
            .isEqualTo("CONFIRMADA");
    }

    @Test
    void mesaQueDejoDeEstarDisponibleNoSePresentaParaConfirmar() throws Exception {
        int idMesa = mesa(4, "MANTENIMIENTO");

        mvc.perform(get("/cliente/reservas/nueva").with(actorCliente())
                .param("idMesa", Integer.toString(idMesa)).param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("reserva", "idMesa"))
            .andExpect(model().attributeDoesNotExist("mesaSeleccionada"));
        assertThat(reservasEnMesa(idMesa)).isZero();
    }

    @Test
    void personaYIntervaloInvalidosNoInsertan() throws Exception {
        int idMesa = mesa(4, "LIBRE");

        mvc.perform(crear(idMesa, "2030-01-16", "13:00", "13:00", "0"))
            .andExpect(status().isOk())
            .andExpect(view().name("reservas/nueva"))
            .andExpect(model().attributeHasFieldErrors("reserva", "personas", "intervaloValido"));

        assertThat(reservasEnMesa(idMesa)).isZero();
    }

    @Test
    void reservaPasadaNoInserta() throws Exception {
        int idMesa = mesa(4, "LIBRE");

        mvc.perform(crear(idMesa, "2030-01-14", "13:00", "14:00", "2"))
            .andExpect(status().isOk())
            .andExpect(view().name("reservas/nueva"))
            .andExpect(model().attributeHasFieldErrors("reserva", "fecha"));

        assertThat(reservasEnMesa(idMesa)).isZero();
    }

    @Test
    void rechazaIdFueraDelTipoIntDelSqlAntesDeConsultarLaBase() throws Exception {
        mvc.perform(post("/cliente/reservas").with(actorCliente()).with(csrf())
                .param("idMesa", "2147483648").param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("reserva", "idMesa"));

        org.mockito.Mockito.verify(reservas, org.mockito.Mockito.never()).insertar(
            org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void capacidadInsuficienteLaRechazaMySqlSinGuardarUnaFila() throws Exception {
        int idMesa = mesa(1, "LIBRE");

        // Contrato B03/B04: una regla SQL identificada responde 409, no un fallo de infraestructura.
        var respuesta = mvc.perform(crear(idMesa)).andExpect(status().isConflict()).andReturn();

        assertThat(respuesta.getResponse().getContentAsString()).doesNotContain("SQLException", "45000", "RN-02");
        assertThat(reservasEnMesa(idMesa)).isZero();
    }

    @Test
    void cruceConReservaActivaNoGuardaUnaSegundaFila() throws Exception {
        int idMesa = mesa(4, "LIBRE");
        int idCliente = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Integer.class);
        jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,?,'13:00','14:00',2)",
            idCliente, idMesa, java.sql.Date.valueOf("2030-01-16"));

        var respuesta = mvc.perform(crear(idMesa)).andExpect(status().isConflict()).andReturn();

        assertThat(respuesta.getResponse().getContentAsString()).doesNotContain("SQLException", "45000", "RN-01");
        assertThat(reservasEnMesa(idMesa)).isEqualTo(1);
    }

    @Test
    void permisoRolYCsrfProtegenLaCreacion() throws Exception {
        int idMesa = mesa(4, "LIBRE");

        mvc.perform(post("/cliente/reservas").with(actorCliente())
                .param("idMesa", Integer.toString(idMesa)).param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isForbidden());
        mvc.perform(crear(idMesa).with(user("recepcionista").roles("RECEPCIONISTA")))
            .andExpect(status().isForbidden());
        mvc.perform(post("/cliente/reservas").with(user("cliente").roles("CLIENTE"))
                .with(csrf()).param("idMesa", Integer.toString(idMesa)).param("fecha", "2030-01-16")
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isForbidden());

        assertThat(reservasEnMesa(idMesa)).isZero();
    }
}
