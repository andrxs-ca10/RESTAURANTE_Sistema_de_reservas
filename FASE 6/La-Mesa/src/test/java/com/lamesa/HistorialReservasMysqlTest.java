package com.lamesa;

import com.lamesa.dto.HistorialReservaItem;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.model.EstadoReserva;
import com.lamesa.repository.ConsultaReservaRepository;
import com.lamesa.repository.ReservaRepository;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.ConsultaReservaService;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** B10 / HU-11: dashboard 05, historial 09 y detalle propio contra MySQL de integración 3326. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(HistorialReservasMysqlTest.TiempoPruebas.class)
@Transactional
class HistorialReservasMysqlTest {
    /** 15:00 en Bogotá: dentro del horario por defecto, para probar reservas de hoy ya terminadas. */
    static final String AHORA_SQL = "2030-01-15 15:00:00";
    static final String PASADO_SQL = "2030-01-10 12:00:00";

    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired Clock reloj;
    @Autowired ConsultaReservaService servicio;
    @Autowired com.lamesa.service.PermisosService permisos;
    @MockitoSpyBean ConsultaReservaRepository consultas;
    @MockitoSpyBean ReservaRepository lecturasPropias;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration static class TiempoPruebas {
        @Bean @Primary Clock relojHistorialPruebas() {
            return Clock.fixed(Instant.parse("2030-01-15T20:00:00Z"), ZoneId.of("America/Bogota"));
        }
    }

    @Test
    void clienteSinConsultaNoRecibeEnlacesDeBusquedaEnPortalNiHistorial() throws Exception {
        int rol = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='CLIENTE'", Integer.class);
        var seleccion = jdbc.queryForList("SELECT rp.id_permiso FROM roles_permisos rp JOIN permisos p ON p.id_permiso=rp.id_permiso WHERE rp.id_rol=? AND p.nombre<>'CONSULTAR_DISPONIBILIDAD'", Integer.class, rol);
        var admin = new UsuarioAutenticado(usuarios.porCorreo("admin@restaurante.test").orElseThrow(), reloj);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities()));
        try { permisos.cambiarPermisos(rol, seleccion); }
        finally { SecurityContextHolder.clearContext(); }
        var cliente = cliente();
        for (String ruta : List.of("/cliente", "/cliente/reservas")) {
            var respuesta = mvc.perform(get(ruta).with(como(cliente))).andExpect(status().isOk()).andReturn();
            assertThat(html(respuesta)).doesNotContain("href=\"/disponibilidad\"");
        }
        mvc.perform(get("/disponibilidad").with(como(cliente))).andExpect(status().isForbidden());
        // La transacción externa de este test de lectura revierte los permisos; no se usa en las carreras HTTP.
    }

    record ClientePrueba(long id, String correo, String clave) {}

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            horaSql(AHORA_SQL);
            fechaSqlControlada = true;
        }
        clearInvocations(consultas);
    }
    @AfterEach void limpiar() {
        try { if (fechaSqlControlada) jdbc.execute("SET timestamp=DEFAULT"); }
        finally { SecurityContextHolder.clearContext(); }
    }

    void horaSql(String momento) { jdbc.update("SET timestamp=UNIX_TIMESTAMP(?)", momento); }

    ClientePrueba cliente() {
        String clave = "Clave-" + UUID.randomUUID();
        String correo = "historial-" + UUID.randomUUID() + "@test.test";
        String telefono = Long.toString(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT ?,?,?,?,id_rol FROM roles WHERE nombre='CLIENTE'",
            "Cliente Historial", correo, telefono, encoder.encode(clave));
        long id = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo=?", Long.class, correo);
        return new ClientePrueba(id, correo, clave);
    }
    RequestPostProcessor como(String correo) {
        return user(new UsuarioAutenticado(usuarios.porCorreo(correo).orElseThrow(), reloj));
    }
    RequestPostProcessor como(ClientePrueba cliente) { return como(cliente.correo()); }

    int mesa() {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,6,'Fixture B10','LIBRE')", numero);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    /** Inserta sin código (lo genera el trigger) y aplica solo transiciones permitidas por el SQL. */
    long reserva(long cliente, String fecha, String inicio, String fin, String estado) {
        String inicial = estado.equals("FINALIZADA") ? "CONFIRMADA" : estado.equals("CANCELADA") ? "PENDIENTE" : estado;
        int idMesa = mesa();
        var clave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado) VALUES(?,?,?,?,?,2,?)",
                Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, cliente); ps.setInt(2, idMesa); ps.setString(3, fecha);
            ps.setString(4, inicio); ps.setString(5, fin); ps.setString(6, inicial);
            return ps;
        }, clave);
        long id = clave.getKey().longValue();
        if (!estado.equals(inicial)) jdbc.update("UPDATE reservas SET estado=? WHERE id_reserva=?", estado, id);
        return id;
    }
    /** Reserva ya transcurrida: se registra con la hora SQL de un día anterior, como ocurrió en su momento. */
    long reservaPasada(long cliente, String fecha, String inicio, String fin, String estado) {
        horaSql(PASADO_SQL);
        try { return reserva(cliente, fecha, inicio, fin, estado); }
        finally { horaSql(AHORA_SQL); }
    }

    @SuppressWarnings("unchecked")
    List<HistorialReservaItem> historial(RequestPostProcessor actor, String... parametros) throws Exception {
        var peticion = get("/cliente/reservas").with(actor);
        for (int i = 0; i + 1 < parametros.length; i += 2) peticion = peticion.param(parametros[i], parametros[i + 1]);
        MvcResult result = mvc.perform(peticion).andExpect(status().isOk())
            .andExpect(view().name("cliente/historial")).andReturn();
        return (List<HistorialReservaItem>) result.getModelAndView().getModel().get("reservas");
    }
    String html(MvcResult result) throws Exception { return result.getResponse().getContentAsString(StandardCharsets.UTF_8); }

    @Test void historialMuestraSoloReservasPropiasConLosCuatroEstados() throws Exception {
        var propio = cliente();var otro = cliente();
        long pendiente = reserva(propio.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        long confirmada = reserva(propio.id(), "2030-01-17", "13:00", "15:30", "CONFIRMADA");
        long cancelada = reserva(propio.id(), "2030-01-18", "13:00", "14:00", "CANCELADA");
        long finalizada = reserva(propio.id(), "2030-01-19", "13:00", "14:00", "FINALIZADA");
        long ajena = reserva(otro.id(), "2030-01-16", "13:00", "14:00", "CONFIRMADA");

        var lista = historial(como(propio));
        assertThat(lista).extracting(HistorialReservaItem::idReserva)
            .containsExactlyInAnyOrder(pendiente, confirmada, cancelada, finalizada).doesNotContain(ajena);
        assertThat(lista).extracting(HistorialReservaItem::estado)
            .containsExactlyInAnyOrder(EstadoReserva.values());
        assertThat(lista).allSatisfy(r -> {
            assertThat(r.codigoUnico()).matches("RES-[0-9]{8}-[0-9]{5,}");
            assertThat(r.numeroMesa()).isPositive();
            assertThat(r.personas()).isEqualTo(2);
            assertThat(r.fechaCreacion()).isNotNull();
        });
        var conHoraFin = lista.stream().filter(r -> r.idReserva() == confirmada).findFirst().orElseThrow();
        assertThat(conHoraFin.horaInicio()).isEqualTo(LocalTime.of(13, 0));
        assertThat(conHoraFin.horaFin()).isEqualTo(LocalTime.of(15, 30));
        String codigoAjeno = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, ajena);
        String pagina = html(mvc.perform(get("/cliente/reservas").with(como(propio))).andReturn());
        assertThat(pagina).contains("Pendiente", "Confirmada", "Cancelada", "Finalizada", "15:30", "/cliente/reservas/" + pendiente + "/detalle")
            .doesNotContain(codigoAjeno);
    }

    @Test void historialOrdenaPorFechaHoraEIdDescendente() throws Exception {
        var c = cliente();
        long a = reserva(c.id(), "2030-01-20", "13:00", "14:00", "PENDIENTE");
        long b = reserva(c.id(), "2030-01-20", "13:00", "14:00", "CONFIRMADA");
        long tarde = reserva(c.id(), "2030-01-20", "18:00", "19:00", "PENDIENTE");
        long posterior = reserva(c.id(), "2030-01-25", "12:00", "13:00", "CONFIRMADA");
        long anterior = reserva(c.id(), "2030-01-16", "13:00", "14:00", "CANCELADA");
        assertThat(historial(como(c))).extracting(HistorialReservaItem::idReserva)
            .containsExactly(posterior, tarde, b, a, anterior);
    }

    @Test void clienteSinReservasVeEstadosVacios() throws Exception {
        var c = cliente();
        assertThat(historial(como(c))).isEmpty();
        assertThat(html(mvc.perform(get("/cliente/reservas").with(como(c))).andReturn())).contains("Aún no tienes reservas");
        var dashboard = mvc.perform(get("/cliente").with(como(c))).andExpect(status().isOk())
            .andExpect(view().name("cliente/dashboard")).andExpect(model().attribute("proxima", nullValue())).andReturn();
        assertThat(html(dashboard)).contains("No tienes reservas próximas", "Cliente Historial");
    }

    @Test void parametroIdClienteSeIgnora() throws Exception {
        var propio = cliente();var otro = cliente();
        long mia = reserva(propio.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        reserva(otro.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        assertThat(historial(como(propio), "idCliente", Long.toString(otro.id())))
            .extracting(HistorialReservaItem::idReserva).containsExactly(mia);
    }

    @Test void detallePropioMuestraTodosLosDatos() throws Exception {
        var c = cliente();
        long id = reserva(c.id(), "2030-01-21", "19:00", "21:15", "FINALIZADA");
        String codigo = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, id);
        var result = mvc.perform(get("/cliente/reservas/{id}/detalle", id).with(como(c)))
            .andExpect(status().isOk()).andExpect(view().name("cliente/detalle")).andReturn();
        var reserva = (ReservaResumen) result.getModelAndView().getModel().get("reserva");
        assertThat(reserva.idReserva()).isEqualTo(id);
        assertThat(reserva.horaFin()).isEqualTo(LocalTime.of(21, 15));
        assertThat(html(result)).contains(codigo, "21/01/2030", "19:00", "21:15", "Finalizada", "no puede reactivarse")
            .doesNotContain("/editar", "/cancelar");
    }

    @Test void detalleAjenoOInexistenteResponde404SinRevelarDatos() throws Exception {
        var propio = cliente();var otro = cliente();
        long ajena = reserva(otro.id(), "2030-01-16", "13:00", "14:00", "CONFIRMADA");
        String codigoAjeno = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, ajena);
        var result = mvc.perform(get("/cliente/reservas/{id}/detalle", ajena).with(como(propio)))
            .andExpect(status().isNotFound()).andReturn();
        assertThat(html(result)).doesNotContain(codigoAjeno);
        long inexistente = jdbc.queryForObject("SELECT COALESCE(MAX(id_reserva),0)+1000 FROM reservas", Long.class);
        mvc.perform(get("/cliente/reservas/{id}/detalle", inexistente).with(como(propio))).andExpect(status().isNotFound());
    }

    @ParameterizedTest @ValueSource(strings = {"0", "-1", "2147483648", "abc"})
    void idDeDetalleInvalidoResponde400SinConsultar(String id) throws Exception {
        var c = cliente();
        var result = mvc.perform(get("/cliente/reservas/" + id + "/detalle").with(como(c)))
            .andExpect(status().isBadRequest()).andReturn();
        assertThat(html(result)).doesNotContain("Exception", "java.lang");
        verify(lecturasPropias, never()).buscarPropia(anyLong(), anyLong());
    }

    @Test void dashboardMuestraLaProximaReservaActivaReal() throws Exception {
        var c = cliente();
        reservaPasada(c.id(), "2030-01-14", "13:00", "14:00", "CONFIRMADA");
        reservaPasada(c.id(), "2030-01-15", "12:00", "13:00", "CONFIRMADA");
        long enCurso = reservaPasada(c.id(), "2030-01-15", "14:00", "16:00", "PENDIENTE");
        reserva(c.id(), "2030-01-15", "17:00", "18:00", "CANCELADA");
        reserva(c.id(), "2030-01-15", "18:00", "19:00", "FINALIZADA");
        reserva(c.id(), "2030-01-17", "13:00", "14:00", "CONFIRMADA");
        var result = mvc.perform(get("/cliente").with(como(c))).andExpect(status().isOk())
            .andExpect(view().name("cliente/dashboard")).andReturn();
        var proxima = (HistorialReservaItem) result.getModelAndView().getModel().get("proxima");
        assertThat(proxima.idReserva()).isEqualTo(enCurso);
        assertThat(html(result)).contains("/cliente/reservas/" + enCurso + "/detalle", "14:00", "16:00");
    }

    @Test void dashboardSinProximaCuandoSoloHayCanceladasFinalizadasOPasadas() throws Exception {
        var c = cliente();
        reservaPasada(c.id(), "2030-01-15", "12:00", "13:00", "PENDIENTE");
        reserva(c.id(), "2030-01-16", "13:00", "14:00", "CANCELADA");
        reserva(c.id(), "2030-01-16", "15:00", "16:00", "FINALIZADA");
        var result = mvc.perform(get("/cliente").with(como(c))).andExpect(status().isOk())
            .andExpect(model().attribute("proxima", nullValue())).andReturn();
        assertThat(html(result)).contains("No tienes reservas próximas");
        assertThat(historial(como(c))).hasSize(3);
    }

    @Test void navegacionIndicaUbicacionActualSinMostrarModulosDePersonal() throws Exception {
        var c = cliente();
        String pagina = html(mvc.perform(get("/cliente/reservas").with(como(c))).andExpect(status().isOk()).andReturn());
        assertThat(pagina).contains("Navegación del cliente", "href=\"/cliente/reservas\" aria-current=\"page\"", "Notificaciones")
            .doesNotContain("href=\"/admin/usuarios\"", "href=\"/recepcion\"");
        String perfil = html(mvc.perform(get("/mi-perfil").with(como(c))).andExpect(status().isOk()).andReturn());
        assertThat(perfil).contains("href=\"/mi-perfil\" aria-current=\"page\"");
    }

    @Test void dashboardEnlazaSoloRutasExistentes() throws Exception {
        var c = cliente();
        reserva(c.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        String pagina = html(mvc.perform(get("/cliente").with(como(c))).andExpect(status().isOk()).andReturn());
        assertThat(pagina).contains("href=\"/disponibilidad\"", "href=\"/cliente/reservas\"", "href=\"/mi-perfil\"")
            .contains("/comprobante", "href=\"/cliente/notificaciones\"")
            .doesNotContain("/editar", "/cancelar");
    }

    @Test void jsonPuntualExistenteSeConserva() throws Exception {
        var propio = cliente();var otro = cliente();
        long mia = reserva(propio.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        long ajena = reserva(otro.id(), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        mvc.perform(get("/cliente/reservas/{id}", mia).with(como(propio))).andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.estado").value("PENDIENTE")).andExpect(jsonPath("$.codigo_unico").exists());
        mvc.perform(get("/cliente/reservas/{id}", ajena).with(como(propio))).andExpect(status().isNotFound());
    }

    @Test void recepcionUsaSuPanelRealYAdministracionConservaSuPortal() throws Exception {
        mvc.perform(get("/recepcion").with(como("recepcion@restaurante.test"))).andExpect(status().isOk())
            .andExpect(view().name("recepcion/panel"));
        mvc.perform(get("/admin").with(como("admin@restaurante.test"))).andExpect(status().isOk())
            .andExpect(view().name("auth/panel"));
    }

    @Test void anonimoDebeAutenticarse() throws Exception {
        for (String ruta : List.of("/cliente", "/cliente/reservas", "/cliente/reservas/1/detalle")) {
            mvc.perform(get(ruta)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        }
        verifyNoInteractions(consultas);
    }

    @ParameterizedTest @ValueSource(strings = {"recepcion@restaurante.test", "admin@restaurante.test"})
    void personalNoAccedeAlPortalDelCliente(String correo) throws Exception {
        for (String ruta : List.of("/cliente", "/cliente/reservas", "/cliente/reservas/1/detalle")) {
            mvc.perform(get(ruta).with(como(correo))).andExpect(status().isForbidden());
        }
        verifyNoInteractions(consultas);
    }

    @Test void clienteSinPermisoPropioRecibe403() throws Exception {
        for (String ruta : List.of("/cliente", "/cliente/reservas", "/cliente/reservas/1/detalle")) {
            mvc.perform(get(ruta).with(user("sin-permiso").roles("CLIENTE"))).andExpect(status().isForbidden());
        }
        verifyNoInteractions(consultas);
    }

    @Test void servicioTieneAutorizacionAunqueSeLlameSinControlador() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> servicio.historialPropio()).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("sin-permiso", null,
            AuthorityUtils.createAuthorityList("ROLE_CLIENTE")));
        assertThatThrownBy(() -> servicio.historialPropio()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> servicio.detallePropio(1)).isInstanceOf(AccessDeniedException.class);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("personal", null,
            AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "GESTIONAR_RESERVAS_PROPIAS")));
        assertThatThrownBy(() -> servicio.proximaPropia()).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(consultas);
    }

    @Test void errorDeBdDevuelve503SeguroYSinHistorialFicticio() throws Exception {
        var c = cliente();
        doThrow(new DataAccessResourceFailureException("detalle sensible simulado del proveedor")).when(consultas).historial(anyLong());
        var result = mvc.perform(get("/cliente/reservas").with(como(c))).andExpect(status().isServiceUnavailable())
            .andExpect(model().attributeDoesNotExist("reservas")).andReturn();
        assertThat(html(result)).doesNotContain("detalle sensible simulado", "DataAccessResourceFailureException");
    }

    @Test @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void consultaIndependienteTieneTransaccionRealDeSoloLectura() throws Exception {
        doAnswer(call -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isTrue();
            return call.callRealMethod();
        }).when(consultas).historial(anyLong());
        historial(como("ana.torres@correo.test"));
        verify(consultas).historial(anyLong());
    }

    @Test void flujoT2ConLoginRealHastaElDetalle() throws Exception {
        var c = cliente();
        long id = reserva(c.id(), "2030-01-16", "13:00", "14:00", "CONFIRMADA");
        String codigo = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, id);
        var sesion = (MockHttpSession) mvc.perform(post("/login").with(csrf()).param("username", c.correo()).param("password", c.clave()))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/cliente")).andReturn().getRequest().getSession(false);
        assertThat(html(mvc.perform(get("/cliente").session(sesion)).andExpect(status().isOk())
            .andExpect(view().name("cliente/dashboard")).andReturn())).contains(codigo);
        assertThat(html(mvc.perform(get("/cliente/reservas").session(sesion)).andExpect(status().isOk()).andReturn()))
            .contains(codigo, "/cliente/reservas/" + id + "/detalle");
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/detalle", id).session(sesion)).andExpect(status().isOk()).andReturn()))
            .contains(codigo, "Confirmada");
    }
}
