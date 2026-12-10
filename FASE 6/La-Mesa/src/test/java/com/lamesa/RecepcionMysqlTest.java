package com.lamesa;

import com.lamesa.model.EstadoReserva;
import com.lamesa.dto.ReservaRecepcionItem;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.RecepcionService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(RecepcionMysqlTest.TiempoPruebas.class)
@Transactional
class RecepcionMysqlTest {
    private static final LocalDate FECHA = LocalDate.of(2030, 1, 16);

    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired RecepcionService servicio;
    @Autowired Clock reloj;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration
    static class TiempoPruebas {
        @Bean @Primary
        Clock relojRecepcionPruebas() {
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

    RequestPostProcessor recepcionista() {
        var cuenta = usuarios.porCorreo("recepcion@restaurante.test").orElseThrow();
        return user(new UsuarioAutenticado(cuenta, reloj));
    }

    int mesa(int capacidad) {
        int numero = ThreadLocalRandom.current().nextInt(1_000_000_000, 2_000_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,?,?,'LIBRE')",
            numero, capacidad, "Fixture B07");
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }

    long reserva(int idMesa, String horaInicio, String horaFin, int personas, EstadoReserva estado) {
        int idCliente = jdbc.queryForObject(
            "SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Integer.class);
        jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,?,?,?,?)",
            idCliente, idMesa, java.sql.Date.valueOf(FECHA), java.sql.Time.valueOf(java.time.LocalTime.parse(horaInicio)),
            java.sql.Time.valueOf(java.time.LocalTime.parse(horaFin)), personas);
        long id = jdbc.queryForObject("SELECT id_reserva FROM reservas WHERE id_mesa=? AND fecha=? AND hora_inicio=?",
            Long.class, idMesa, java.sql.Date.valueOf(FECHA), java.sql.Time.valueOf(java.time.LocalTime.parse(horaInicio)));
        if (estado != EstadoReserva.PENDIENTE) {
            jdbc.update("UPDATE reservas SET estado=? WHERE id_reserva=?", estado.name(), id);
        }
        return id;
    }

    MockHttpServletRequestBuilder panel() {
        return get("/recepcion/reservas").with(recepcionista()).param("fecha", FECHA.toString());
    }

    @Test
    void panelPresentaReservasDeLaFechaOrdenadasYDatosAutorizados() throws Exception {
        long tarde = reserva(mesa(4), "15:00", "16:00", 2, EstadoReserva.PENDIENTE);
        long temprano = reserva(mesa(4), "13:00", "14:00", 3, EstadoReserva.CONFIRMADA);

        var resultado = mvc.perform(panel())
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/panel"))
            .andExpect(model().attributeHasNoErrors("filtro"))
            .andExpect(model().attribute("totalReservas", 2L))
            .andExpect(model().attribute("pendientes", 1L))
            .andExpect(model().attribute("confirmadas", 1L))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Ana Torres")))
            .andReturn();

        var filas = (java.util.List<?>) resultado.getModelAndView().getModel().get("reservas");
        assertThat(filas).hasSize(2);
        assertThat(filas).extracting("idReserva").containsExactly(temprano, tarde);
    }

    @Test
    void filtroPorEstadoNoCambiaLosConteosDelDiaCompleto() throws Exception {
        reserva(mesa(4), "12:00", "13:00", 2, EstadoReserva.CANCELADA);
        reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.CONFIRMADA);
        reserva(mesa(4), "14:00", "15:00", 2, EstadoReserva.PENDIENTE);

        var resultado = mvc.perform(panel().param("estado", "CANCELADA"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("totalReservas", 3L))
            .andExpect(model().attribute("pendientes", 1L))
            .andExpect(model().attribute("confirmadas", 1L))
            .andExpect(model().attribute("canceladas", 1L))
            .andReturn();
        @SuppressWarnings("unchecked")
        var filas = (java.util.List<ReservaRecepcionItem>) resultado.getModelAndView().getModel().get("reservas");
        assertThat(filas).hasSize(1);
        assertThat(filas.getFirst().estado()).isEqualTo(EstadoReserva.CANCELADA);
    }

    @Test
    void estadoInvalidoOFechaFueraDelRangoNoConsultaNiExponeElErrorDeBinding() throws Exception {
        var estado = mvc.perform(get("/recepcion/reservas").with(recepcionista())
                .param("fecha", FECHA.toString()).param("estado", "INVENTADO"))
            .andExpect(status().isOk()).andExpect(model().hasErrors()).andReturn();
        assertThat(estado.getResponse().getContentAsString()).doesNotContain("Failed to convert", "ConversionFailedException");

        var fecha = mvc.perform(get("/recepcion/reservas").with(recepcionista()).param("fecha", "10000-01-01"))
            .andExpect(status().isOk()).andExpect(model().hasErrors()).andReturn();
        assertThat(fecha.getResponse().getContentAsString()).doesNotContain("DateTimeParseException", "java.time");
    }

    @Test
    void detalleMuestraElTelefonoSoloEnLaVistaAutorizada() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.PENDIENTE);

        mvc.perform(get("/recepcion/reservas/{id}/detalle", id).with(recepcionista()))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/detalle"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Ana Torres")))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("3102000001")))
            .andExpect(model().attribute("puedeGestionar", true));
    }

    @Test
    void confirmarPendienteActualizaEstadoYUsaPostRedirectGet() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.PENDIENTE);

        mvc.perform(post("/recepcion/reservas/{id}/confirmar", id).with(recepcionista()).with(csrf())
                .param("fecha", FECHA.toString()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/recepcion/reservas?fecha=" + FECHA));

        assertThat(estado(id)).isEqualTo("CONFIRMADA");
    }

    @Test
    void confirmarReservaYaConfirmadaEsIdempotente() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.CONFIRMADA);

        mvc.perform(post("/recepcion/reservas/{id}/confirmar", id).with(recepcionista()).with(csrf()))
            .andExpect(status().is3xxRedirection());

        assertThat(estado(id)).isEqualTo("CONFIRMADA");
    }

    @Test
    void reservaCanceladaNoSeConfirma() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.CANCELADA);

        mvc.perform(post("/recepcion/reservas/{id}/confirmar", id).with(recepcionista()).with(csrf()))
            .andExpect(status().isConflict());

        assertThat(estado(id)).isEqualTo("CANCELADA");
    }

    @Test
    void reubicarCambiaSoloLaMesaEnUnaReservaActiva() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.PENDIENTE);
        int nuevaMesa = mesa(4);

        mvc.perform(post("/recepcion/reservas/{id}/reubicar", id).with(recepcionista()).with(csrf())
                .param("idMesa", Integer.toString(nuevaMesa)))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/recepcion/reservas/" + id + "/detalle?reubicada"));

        assertThat(mesaDe(id)).isEqualTo(nuevaMesa);
        assertThat(estado(id)).isEqualTo("PENDIENTE");
    }

    @Test
    void reubicacionQueReduceCapacidadEsRechazadaPorMysqlYConservaLaMesa() throws Exception {
        int original = mesa(4);
        int insuficiente = mesa(1);
        long id = reserva(original, "13:00", "14:00", 2, EstadoReserva.PENDIENTE);

        var respuesta = mvc.perform(post("/recepcion/reservas/{id}/reubicar", id).with(recepcionista()).with(csrf())
                .param("idMesa", Integer.toString(insuficiente)))
            .andExpect(status().isConflict()).andReturn();

        assertThat(mesaDe(id)).isEqualTo(original);
        assertThat(respuesta.getResponse().getContentAsString()).doesNotContain("SQLException", "45000", "RN-02", "sp_validar_reserva");
    }

    @Test
    void reubicacionConCruceActivoEsRechazadaPorMysqlYNoMueveLaReserva() throws Exception {
        int original = mesa(4);
        int ocupada = mesa(4);
        long id = reserva(original, "13:00", "14:00", 2, EstadoReserva.PENDIENTE);
        reserva(ocupada, "13:30", "14:30", 2, EstadoReserva.CONFIRMADA);

        var respuesta = mvc.perform(post("/recepcion/reservas/{id}/reubicar", id).with(recepcionista()).with(csrf())
                .param("idMesa", Integer.toString(ocupada)))
            .andExpect(status().isConflict()).andReturn();

        assertThat(mesaDe(id)).isEqualTo(original);
        assertThat(respuesta.getResponse().getContentAsString()).doesNotContain("SQLException", "45000", "RN-01", "sp_validar_reserva");
    }

    @Test
    void reservaCanceladaNoSeReubica() throws Exception {
        int original = mesa(4);
        long id = reserva(original, "13:00", "14:00", 2, EstadoReserva.CANCELADA);

        mvc.perform(post("/recepcion/reservas/{id}/reubicar", id).with(recepcionista()).with(csrf())
                .param("idMesa", Integer.toString(mesa(4))))
            .andExpect(status().isConflict());

        assertThat(mesaDe(id)).isEqualTo(original);
    }

    @Test
    void cambiosSinCsrfOSinPermisoAdicionalNoSeEjecutan() throws Exception {
        int idMesa = mesa(4);
        long id = reserva(idMesa, "13:00", "14:00", 2, EstadoReserva.PENDIENTE);

        mvc.perform(post("/recepcion/reservas/{id}/confirmar", id).with(recepcionista()))
            .andExpect(status().isForbidden());
        mvc.perform(post("/recepcion/reservas/{id}/confirmar", id)
                .with(user("consulta").authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "VER_PANEL_RESERVAS")))
                .with(csrf()))
            .andExpect(status().isForbidden());

        assertThat(estado(id)).isEqualTo("PENDIENTE");
    }

    @Test
    void rolSinPermisoNoPuedeConsultarPanelNiDetalle() throws Exception {
        mvc.perform(get("/recepcion/reservas").with(user("sin-permiso").roles("RECEPCIONISTA")))
            .andExpect(status().isForbidden());
        mvc.perform(get("/recepcion/reservas").with(user("sin-rol")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_OTRO", "VER_PANEL_RESERVAS"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void servicioBloqueaLecturaSinAutoridadYAccionSinPermisoGestion() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> servicio.contarEstados(FECHA)).isInstanceOf(org.springframework.security.authentication.AuthenticationCredentialsNotFoundException.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "consulta", null, AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "VER_PANEL_RESERVAS")));
        assertThatThrownBy(() -> servicio.confirmar(1)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void identificadoresFueraDelIntSqlSeRechazanAntesDeMutar() throws Exception {
        int totalAntes = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        mvc.perform(post("/recepcion/reservas/2147483648/confirmar").with(recepcionista()).with(csrf()))
            .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(totalAntes);
    }

    @Test
    void entradaDeRecepcionMuestraElPanelReal() throws Exception {
        mvc.perform(get("/recepcion").with(recepcionista()).param("fecha", FECHA.toString()))
            .andExpect(status().isOk()).andExpect(view().name("recepcion/panel"));
    }

    @Test
    void lecturaDeDetalleNoExigePermisoDeConsultaDeDisponibilidad() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.PENDIENTE);
        mvc.perform(get("/recepcion/reservas/{id}/detalle", id).with(user("solo-lectura")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "VER_PANEL_RESERVAS"))))
            .andExpect(status().isOk()).andExpect(model().attribute("puedeGestionar", false))
            .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("action=\"/recepcion/reservas/" + id + "/confirmar\""))));
    }

    @Test
    void gestionSinConsultaPuedeLeerDetalleSinRelajarLaGuardiaDeDisponibilidad() throws Exception {
        long id = reserva(mesa(4), "13:00", "14:00", 2, EstadoReserva.PENDIENTE);
        mvc.perform(get("/recepcion/reservas/{id}/detalle", id).with(user("gestion")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "VER_PANEL_RESERVAS", "GESTIONAR_RESERVAS_TODAS"))))
            .andExpect(status().isOk()).andExpect(model().attribute("puedeGestionar", true))
            .andExpect(model().attributeExists("errorDisponibilidad"));
    }

    @Test
    void permisosDeMesasYClientesNoExigenElPermisoIndependienteDelPanel() throws Exception {
        mvc.perform(get("/recepcion/mesas").with(user("mesas")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "GESTIONAR_MESAS"))))
            .andExpect(status().isOk());
        mvc.perform(get("/recepcion/clientes").with(user("clientes")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "BUSCAR_CLIENTES"))))
            .andExpect(status().isOk());
        mvc.perform(get("/recepcion").with(user("mesas")
                .authorities(AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "GESTIONAR_MESAS"))))
            .andExpect(status().isForbidden());
        for (String ruta : java.util.List.of("/recepcion/mesas", "/recepcion/clientes")) {
            mvc.perform(get(ruta).with(user("cliente")
                    .authorities(AuthorityUtils.createAuthorityList("ROLE_CLIENTE", "GESTIONAR_MESAS", "BUSCAR_CLIENTES"))))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void accionesSobreReservaInexistenteDevuelven404() throws Exception {
        mvc.perform(post("/recepcion/reservas/2147483647/confirmar").with(recepcionista()).with(csrf()))
            .andExpect(status().isNotFound());
        mvc.perform(post("/recepcion/reservas/2147483647/reubicar").with(recepcionista()).with(csrf())
                .param("idMesa", Integer.toString(mesa(4))))
            .andExpect(status().isNotFound());
    }

    private String estado(long id) {
        return jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id);
    }

    private int mesaDe(long id) {
        return jdbc.queryForObject("SELECT id_mesa FROM reservas WHERE id_reserva=?", Integer.class, id);
    }
}
