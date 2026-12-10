package com.lamesa;

import com.lamesa.dto.ConsultaDisponibilidadForm;
import com.lamesa.dto.IntervaloReserva;
import com.lamesa.dto.MesaDisponible;
import com.lamesa.repository.DisponibilidadRepository;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.DisponibilidadService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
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

@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(DisponibilidadMysqlTest.TiempoPruebas.class)
@Transactional
class DisponibilidadMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired Clock reloj;
    @Autowired DisponibilidadService servicio;
    @MockitoSpyBean DisponibilidadRepository mesas;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration static class TiempoPruebas {
        @Bean @Primary Clock relojConsultaPruebas() {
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
    MockHttpServletRequestBuilder consulta() {
        return get("/disponibilidad/resultados").param("fecha", "2030-01-16")
            .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2");
    }
    @SuppressWarnings("unchecked")
    List<MesaDisponible> consultar(String fecha, String inicio, String fin, int personas) throws Exception {
        var result = mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE"))
                .param("fecha", fecha).param("horaInicio", inicio).param("horaFin", fin).param("personas", "" + personas))
            .andExpect(status().isOk()).andExpect(model().attributeHasNoErrors("consulta"))
            .andExpect(view().name("disponibilidad/resultados")).andReturn();
        return (List<MesaDisponible>) result.getModelAndView().getModel().get("mesas");
    }
    int mesa(int capacidad, String estado) {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,?,'Fixture B01',?)", numero, capacidad, estado);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    void reserva(int mesa, String estado) {
        int cliente = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Integer.class);
        jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,'2030-01-16','13:00','14:00',2)", cliente, mesa);
        if (!estado.equals("PENDIENTE")) {
            if (estado.equals("FINALIZADA")) jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_mesa=?", mesa);
            jdbc.update("UPDATE reservas SET estado=? WHERE id_mesa=?", estado, mesa);
        }
    }

    @ParameterizedTest @ValueSource(strings = {"CLIENTE", "RECEPCIONISTA", "ADMINISTRADOR"})
    void rolesConPermisoPuedenVerFormularioYConsultar(String rol) throws Exception {
        mvc.perform(get("/disponibilidad").with(actor(rol))).andExpect(status().isOk())
            .andExpect(view().name("disponibilidad/formulario"));
        mvc.perform(consulta().with(actor(rol))).andExpect(status().isOk())
            .andExpect(model().attribute("consultaRealizada", true))
            .andExpect(model().attribute("puedeReservar", rol.equals("CLIENTE")));
    }

    @Test void consultaValidaDevuelveProyeccionYCapacidadReales() throws Exception {
        int id = mesa(4, "LIBRE");
        var resultado = consultar("2030-01-16", "13:00", "14:00", 4);
        assertThat(resultado).allSatisfy(m -> assertThat(m.capacidad()).isGreaterThanOrEqualTo(4));
        assertThat(resultado).anySatisfy(m -> { assertThat(m.idMesa()).isEqualTo(id); assertThat(m.ubicacion()).isEqualTo("Fixture B01"); });
    }

    @Test void capacidadInsuficienteExcluyeLaMesaSinRechazarLaConsulta() throws Exception {
        int id = mesa(2, "LIBRE");
        assertThat(consultar("2030-01-16", "13:00", "14:00", 3)).extracting(MesaDisponible::idMesa).doesNotContain((long) id);
    }

    @Test void resultadoVacioEsVisibleYNoUnErrorDeConexion() throws Exception {
        var result = mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-16").param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2147483647"))
            .andExpect(status().isOk()).andExpect(model().attribute("sinResultados", true))
            .andExpect(model().attributeHasNoErrors("consulta")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("No hay mesas disponibles");
    }

    @Test void estadoOperativoNoSustituyeDisponibilidadFutura() throws Exception {
        int ocupada = mesa(4, "OCUPADA"), reservada = mesa(4, "RESERVADA");
        int inactiva = mesa(4, "INACTIVA"), mantenimiento = mesa(4, "MANTENIMIENTO");
        assertThat(consultar("2030-01-16", "13:00", "14:00", 2)).extracting(MesaDisponible::idMesa)
            .contains((long) ocupada, (long) reservada).doesNotContain((long) inactiva, (long) mantenimiento);
    }

    @ParameterizedTest @CsvSource({"PENDIENTE,false", "CONFIRMADA,false", "CANCELADA,true", "FINALIZADA,true"})
    void soloReservasActivasBloqueanIntervalos(String estado, boolean disponible) throws Exception {
        int id = mesa(4, "LIBRE");reserva(id, estado);
        var ids = consultar("2030-01-16", "13:30", "14:30", 2).stream().map(MesaDisponible::idMesa).toList();
        assertThat(ids.contains((long) id)).isEqualTo(disponible);
    }

    @Test void solapamientosBloqueanPeroIntervalosContiguosNo() throws Exception {
        int id = mesa(4, "LIBRE");reserva(id, "CONFIRMADA");
        assertThat(consultar("2030-01-16", "13:30", "14:30", 2)).extracting(MesaDisponible::idMesa).doesNotContain((long) id);
        assertThat(consultar("2030-01-16", "14:00", "15:00", 2)).extracting(MesaDisponible::idMesa).contains((long) id);
        assertThat(consultar("2030-01-16", "12:00", "13:00", 2)).extracting(MesaDisponible::idMesa).contains((long) id);
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1", "", "muchas", "2147483648"})
    void personasInvalidasNoLleganAlProcedimiento(String valor) throws Exception {
        var request = get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-16")
            .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", valor);
        mvc.perform(request).andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("consulta", "personas"));
        verify(mesas, never()).consultar(any());
    }

    @ParameterizedTest @ValueSource(strings = {"2030-02-30", "", "2030-01-14", "10000-01-01"})
    void fechaInvalidaOPasadaSeRechazaSinSql(String valor) throws Exception {
        var result = mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", valor)
                .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2"))
            .andExpect(status().isOk()).andExpect(model().hasErrors()).andReturn();
        assertThat(result.getResponse().getContentAsString()).doesNotContain("Failed to convert", "java.time");
        verify(mesas, never()).consultar(any());
    }

    @ParameterizedTest @CsvSource({"13:00,13:00", "14:00,13:00", "13:00Z,14:00", "13:00,14:00:00.1", "25:00,26:00"})
    void intervaloInvalidoNoLlegaAlProcedimiento(String inicio, String fin) throws Exception {
        mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-16")
            .param("horaInicio", inicio).param("horaFin", fin).param("personas", "2"))
            .andExpect(status().isOk()).andExpect(model().hasErrors());
        verify(mesas, never()).consultar(any());
    }

    @Test void horarioSeObtieneDelProcedimientoYDeLaConfiguracionReal() throws Exception {
        jdbc.update("UPDATE configuraciones_restaurante SET horario_apertura='12:00',horario_cierre='20:00' WHERE id_configuracion=1");
        mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-16")
            .param("horaInicio", "11:00").param("horaFin", "13:00").param("personas", "2"))
            .andExpect(status().isOk()).andExpect(model().attributeHasErrors("consulta"));
        assertThat(consultar("2030-01-16", "12:00", "13:00", 2)).isNotNull();
        mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-16")
            .param("horaInicio", "19:00").param("horaFin", "21:00").param("personas", "2"))
            .andExpect(model().attributeHasErrors("consulta"));
    }

    @Test void anticipacionUsaElValorConfiguradoSinInventarUnLimiteJava() throws Exception {
        jdbc.update("UPDATE configuraciones_restaurante SET horario_apertura='09:00',anticipacion_minima_minutos=90 WHERE id_configuracion=1");
        mvc.perform(get("/disponibilidad/resultados").with(actor("CLIENTE")).param("fecha", "2030-01-15")
            .param("horaInicio", "11:00").param("horaFin", "12:00").param("personas", "2"))
            .andExpect(model().attributeHasErrors("consulta"));
        assertThat(consultar("2030-01-15", "11:30", "12:00", 2)).isNotNull();
    }

    @Test void anonimoDebeAutenticarse() throws Exception {
        mvc.perform(get("/disponibilidad")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        verify(mesas, never()).consultar(any());
    }

    @Test void rolSinPermisoNoPuedeConsultar() throws Exception {
        mvc.perform(consulta().with(user("sin-permiso").roles("CLIENTE"))).andExpect(status().isForbidden());
        verify(mesas, never()).consultar(any());
    }

    @Test void permisoSinRolAdmitidoTampocoPermiteConsultar() throws Exception {
        mvc.perform(consulta().with(user("sin-rol").authorities(AuthorityUtils.createAuthorityList("ROLE_OTRO", "CONSULTAR_DISPONIBILIDAD"))))
            .andExpect(status().isForbidden());
        verify(mesas, never()).consultar(any());
    }

    @Test void servicioTieneAutorizacionAunqueSeLlameSinControlador() {
        var form = new ConsultaDisponibilidadForm();form.setFecha(LocalDate.of(2030, 1, 16));
        form.setHoraInicio(LocalTime.of(13, 0));form.setHoraFin(LocalTime.of(14, 0));form.setPersonas(2);
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> servicio.consultar(form)).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("sin-permiso", null,
            AuthorityUtils.createAuthorityList("ROLE_CLIENTE")));
        assertThatThrownBy(() -> servicio.consultar(form)).isInstanceOf(AccessDeniedException.class);
        verify(mesas, never()).consultar(any());
    }

    @Test void errorDeBdDevuelve503SeguroYSinExitoFicticio() throws Exception {
        doThrow(new DataAccessResourceFailureException("detalle sensible simulado del proveedor")).when(mesas).consultar(any());
        var result = mvc.perform(consulta().with(actor("CLIENTE"))).andExpect(status().isServiceUnavailable())
            .andExpect(model().attributeDoesNotExist("mesas", "consultaRealizada")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Inténtalo nuevamente")
            .doesNotContain("detalle sensible simulado", "DataAccessResourceFailureException");
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void consultaIndependienteTieneTransaccionRealDeSoloLectura() throws Exception {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isTrue();
            return call.callRealMethod();
        }).when(mesas).consultar(any());
        consultar("2030-01-16", "13:00", "14:00", 2);
    }

    @Test void consultarNoCreaReservasNiRecalculaEstados() throws Exception {
        int id = mesa(4, "RESERVADA");
        int reservasAntes = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        consultar("2030-01-16", "13:00", "14:00", 2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(reservasAntes);
        assertThat(jdbc.queryForObject("SELECT estado FROM mesas WHERE id_mesa=?", String.class, id)).isEqualTo("RESERVADA");
    }

    @Test void modeloComparteSoloCriteriosYDatosDeMesaSinAsignarCliente() throws Exception {
        MvcResult result = mvc.perform(consulta().with(actor("CLIENTE")).param("idCliente", "999999").param("estado", "CONFIRMADA"))
            .andExpect(status().isOk()).andReturn();
        assertThat(result.getModelAndView().getModel().get("criterios"))
            .isEqualTo(new IntervaloReserva(LocalDate.of(2030, 1, 16), LocalTime.of(13, 0), LocalTime.of(14, 0), 2));
    }
}
