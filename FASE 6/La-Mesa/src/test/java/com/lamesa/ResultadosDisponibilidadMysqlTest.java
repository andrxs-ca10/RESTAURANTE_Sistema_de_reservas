package com.lamesa;

import com.lamesa.dto.MesaDisponible;
import com.lamesa.repository.DisponibilidadRepository;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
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
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** B02 / HU-03: pantallas 07/07B con el modelo real de DisponibilidadController contra MySQL 3326. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(ResultadosDisponibilidadMysqlTest.TiempoPruebas.class)
@Transactional
class ResultadosDisponibilidadMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired Clock reloj;
    @MockitoSpyBean DisponibilidadRepository mesas;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration static class TiempoPruebas {
        @Bean @Primary Clock relojResultadosPruebas() {
            return Clock.fixed(Instant.parse("2030-01-15T15:00:00Z"), ZoneId.of("America/Bogota"));
        }
    }

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            jdbc.execute("SET timestamp=UNIX_TIMESTAMP('2030-01-15 10:00:00')");
            fechaSqlControlada = true;
        }
        clearInvocations(mesas);
    }
    @AfterEach void limpiar() {
        try { if (fechaSqlControlada) jdbc.execute("SET timestamp=DEFAULT"); }
        finally { SecurityContextHolder.clearContext(); }
    }

    RequestPostProcessor actor(String rol) {
        String correo = switch (rol) {
            case "ADMINISTRADOR" -> "admin@restaurante.test";
            case "RECEPCIONISTA" -> "recepcion@restaurante.test";
            default -> "ana.torres@correo.test";
        };
        return user(new UsuarioAutenticado(usuarios.porCorreo(correo).orElseThrow(), reloj));
    }
    MockHttpServletRequestBuilder consulta(String personas) {
        return get("/disponibilidad/resultados").param("fecha", "2030-01-16")
            .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", personas);
    }
    int mesa(int capacidad, String ubicacion) {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,?,?,'LIBRE')", numero, capacidad, ubicacion);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    int numero(int idMesa) { return jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa=?", Integer.class, idMesa); }
    MvcResult resultados(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion).andExpect(status().isOk()).andExpect(view().name("disponibilidad/resultados"))
            .andExpect(model().attribute("consultaRealizada", true)).andReturn();
    }
    String html(MvcResult result) throws Exception { return result.getResponse().getContentAsString(StandardCharsets.UTF_8); }
    @SuppressWarnings("unchecked")
    List<Long> ids(MvcResult result) {
        return ((List<MesaDisponible>) result.getModelAndView().getModel().get("mesas")).stream().map(MesaDisponible::idMesa).toList();
    }

    @Test void consultaValidaMuestraCriteriosYMesasRealesSeleccionables() throws Exception {
        int id = mesa(4, "Terraza B02");
        String pagina = html(resultados(consulta("2").with(actor("CLIENTE"))));
        assertThat(pagina).contains("Mié 16/01/2030", "13:00 – 14:00", "2 personas", "Elegir mesa")
            .contains("name=\"idMesa\"", "value=\"" + id + "\"", "id=\"mesa-" + id + "\"")
            .contains("aria-labelledby=\"mesa-titulo-" + id + " mesa-ubicacion-" + id + " mesa-capacidad-" + id + "\"")
            .contains("Mesa " + numero(id), "Terraza B02", "Capacidad: 4 personas", "data-ubicacion=\"Terraza B02\"")
            .contains("Seleccionar una mesa no la reserva ni la bloquea");
    }

    @Test void continuarEnviaPorGetALaConfirmacionConCriteriosSinFormulariosDeEscritura() throws Exception {
        int id = mesa(4, "Salon B02");
        String pagina = html(resultados(consulta("2").with(actor("CLIENTE"))));
        // B13: paso 3 (08) por GET con los criterios; el radio elegido aporta idMesa mediante form="form-continuar".
        assertThat(pagina).contains("id=\"form-continuar\"", "action=\"/cliente/reservas/nueva\" method=\"get\"",
                "name=\"fecha\" value=\"2030-01-16\"", "name=\"horaInicio\" value=\"13:00\"", "name=\"horaFin\" value=\"14:00\"",
                "name=\"personas\" value=\"2\"", "Continuar con la mesa seleccionada")
            .contains("name=\"idMesa\" form=\"form-continuar\" required value=\"" + id + "\"");

        // El único POST es el cierre de sesión del fragmento compartido de navegación.
        assertThat(pagina.split("method=\"post\"", -1)).hasSize(2);
        assertThat(pagina).contains("action=\"/logout\" method=\"post\"");
        assertThat(pagina).contains("action=\"/disponibilidad/resultados\"", "href=\"/disponibilidad\"");
    }

    @Test void conservaLosCriteriosEnCambiarBusquedaYActualizar() throws Exception {
        mesa(4, "Salon B02");
        String pagina = html(resultados(consulta("2").with(actor("CLIENTE"))));
        assertThat(pagina).contains("value=\"2030-01-16\"", "value=\"13:00:00\"", "value=\"14:00:00\"", "value=\"2\"")
            .contains("href=\"/disponibilidad/resultados?fecha=2030-01-16&amp;horaInicio=13:00&amp;horaFin=14:00&amp;personas=2\"");
    }

    @Test void resultadoVacioMuestraVarianteConBusquedaAbierta() throws Exception {
        var result = resultados(consulta("2147483647").with(actor("CLIENTE")));
        assertThat(result.getModelAndView().getModel().get("sinResultados")).isEqualTo(true);
        assertThat(html(result)).contains("No hay mesas disponibles", "<details class=\"resultados-cambiar\" open", "value=\"2147483647\"")
            .doesNotContain("name=\"idMesa\"", "data-panel");
    }

    @Test void unaMesaUsaSingularYCapacidadReal() throws Exception {
        int id = mesa(2_147_483_647, "Salon unico B02");
        var result = resultados(consulta("2147483647").with(actor("CLIENTE")));
        assertThat(ids(result)).containsExactly((long) id);
        assertThat(html(result)).contains("1 mesa disponible", "Capacidad: 2147483647 personas");
    }

    @Test void datosInvalidosVuelvenAlFormularioConservandoLosValores() throws Exception {
        var result = mvc.perform(consulta("0").with(actor("CLIENTE"))).andExpect(status().isOk())
            .andExpect(view().name("disponibilidad/formulario")).andExpect(model().attributeHasFieldErrors("consulta", "personas")).andReturn();
        assertThat(html(result)).contains("value=\"2030-01-16\"", "value=\"13:00:00\"").doesNotContain("name=\"idMesa\"");
        verify(mesas, never()).consultar(any());
    }

    @Test void errorDeBdNoMuestraResultadosNiSeleccion() throws Exception {
        doThrow(new DataAccessResourceFailureException("detalle sensible simulado")).when(mesas).consultar(any());
        var result = mvc.perform(consulta("2").with(actor("CLIENTE"))).andExpect(status().isServiceUnavailable())
            .andExpect(view().name("disponibilidad/formulario")).andReturn();
        assertThat(html(result)).doesNotContain("name=\"idMesa\"", "detalle sensible simulado");
    }

    @Test void cambioDeDisponibilidadSeReflejaAlActualizarSinBloquearConLaSeleccion() throws Exception {
        int id = mesa(4, "Terraza B02");
        assertThat(ids(resultados(consulta("2").with(actor("CLIENTE")).param("idMesa", "" + id)))).contains((long) id);
        int cliente = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='carlos.rojas@correo.test'", Integer.class);
        jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado) VALUES(?,?,'2030-01-16','13:30','14:30',2,'PENDIENTE')", cliente, id);
        assertThat(ids(resultados(consulta("2").with(actor("CLIENTE"))))).doesNotContain((long) id);
    }

    @ParameterizedTest @ValueSource(strings = {"RECEPCIONISTA", "ADMINISTRADOR"})
    void personalVeResultadosSinControlesDeSeleccion(String rol) throws Exception {
        int id = mesa(4, "Terraza B02");
        var result = resultados(consulta("2").with(actor(rol)));
        assertThat(result.getModelAndView().getModel().get("puedeReservar")).isEqualTo(false);
        assertThat(ids(result)).contains((long) id);
        assertThat(html(result)).contains("Mesa " + numero(id), "solo informativa")
            .doesNotContain("type=\"radio\"", "data-panel", "Seleccionar mesa", "/cliente/reservas/nueva", "Continuar con");
    }

    @Test void anonimoYRolSinPermisoNoVenResultados() throws Exception {
        mvc.perform(consulta("2")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(consulta("2").with(user("sin-permiso").roles("CLIENTE"))).andExpect(status().isForbidden());
        verify(mesas, never()).consultar(any());
    }

    @Test void ubicacionSeEscapaEnAtributosYTexto() throws Exception {
        mesa(4, "<script>alert(1)</script>\"x");
        String pagina = html(resultados(consulta("2").with(actor("CLIENTE"))));
        assertThat(pagina).doesNotContain("<script>alert(1)").contains("&lt;script&gt;alert(1)&lt;/script&gt;");
    }

    @Test void parametrosAjenosNoPreseleccionanMesaNiCreanReservas() throws Exception {
        int id = mesa(4, "Terraza B02");
        int reservasAntes = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        String pagina = html(resultados(consulta("2").with(actor("CLIENTE")).param("idMesa", "" + id).param("idCliente", "1")));
        assertThat(pagina).doesNotContain("checked");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(reservasAntes);
        assertThat(jdbc.queryForObject("SELECT estado FROM mesas WHERE id_mesa=?", String.class, id)).isEqualTo("LIBRE");
    }
}
