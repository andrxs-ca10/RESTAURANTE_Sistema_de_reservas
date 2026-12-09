package com.lamesa;

import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.MesaService;
import java.time.Clock;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Opt-in de aceptación B06. Ejecutar únicamente contra MySQL aislado en 3326. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
    named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Transactional
class GestionMesasMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired Clock reloj;
    @Autowired MesaService servicio;
    @MockitoSpyBean com.lamesa.repository.MesaRepository mesas;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            jdbc.execute("SET timestamp=UNIX_TIMESTAMP('2030-01-15 10:00:00')");
            fechaSqlControlada = true;
        }
    }

    @AfterEach void limpiar() {
        try {
            if (fechaSqlControlada) jdbc.execute("SET timestamp=DEFAULT");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private RequestPostProcessor actor(String rol) {
        String correo = rol.equals("ADMINISTRADOR") ? "admin@restaurante.test" : "recepcion@restaurante.test";
        return user(new UsuarioAutenticado(usuarios.porCorreo(correo).orElseThrow(), reloj));
    }

    private MockHttpServletRequestBuilder edicion(int id, int numero, int capacidad, String ubicacion) {
        return post("/recepcion/mesas/{id}/editar", id).with(actor("RECEPCIONISTA")).with(csrf())
            .param("numero", Integer.toString(numero))
            .param("capacidad", Integer.toString(capacidad))
            .param("ubicacion", ubicacion);
    }

    private int mesa(int capacidad, String ubicacion, String estado) {
        int numero = nuevoNumero();
        jdbc.update("INSERT INTO mesas(numero, capacidad, ubicacion, estado) VALUES (?, ?, ?, ?)",
            numero, capacidad, ubicacion, estado);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero = ?", Integer.class, numero);
    }

    private int nuevoNumero() {
        return 1_500_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
    }

    @Test void pantallaListaYExponeFormulariosDeAltaYEdicion() throws Exception {
        int id = mesa(4, "Fixture B06", "LIBRE");

        mvc.perform(get("/recepcion/mesas").with(actor("RECEPCIONISTA")))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/mesas"))
            .andExpect(model().attributeExists("crearMesa", "mesas"));

        mvc.perform(get("/recepcion/mesas/{id}/editar", id).with(actor("RECEPCIONISTA")))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/editar-mesa"))
            .andExpect(model().attributeExists("mesa", "editarMesa"));
    }

    @Test void altaGuardaDatosClaveGeneradaYEstadoInicialDeMySql() throws Exception {
        int numero = nuevoNumero();

        mvc.perform(post("/recepcion/mesas").with(actor("RECEPCIONISTA")).with(csrf())
                .param("numero", Integer.toString(numero))
                .param("capacidad", "4")
                .param("ubicacion", "  Terraza B06  ")
                .param("estado", "MANTENIMIENTO")
                .param("idMesa", "2147483647"))
            .andExpect(status().is(303))
            .andExpect(redirectedUrl("/recepcion/mesas?creada"));

        assertThat(jdbc.queryForMap("SELECT id_mesa, capacidad, ubicacion, estado FROM mesas WHERE numero = ?", numero))
            .containsEntry("capacidad", 4)
            .containsEntry("ubicacion", "Terraza B06")
            .containsEntry("estado", "LIBRE");
        assertThat(mesas.porId(jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero = ?", Integer.class, numero)))
            .isPresent();
    }

    @Test void altaInvalidaNoEscribeYMuestraErroresPorCampo() throws Exception {
        int cantidadAntes = jdbc.queryForObject("SELECT COUNT(*) FROM mesas", Integer.class);

        mvc.perform(post("/recepcion/mesas").with(actor("RECEPCIONISTA")).with(csrf())
                .param("numero", "0").param("capacidad", "-1").param("ubicacion", "   "))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/mesas"))
            .andExpect(model().attributeHasFieldErrors("crearMesa", "numero", "capacidad", "ubicacion"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mesas", Integer.class)).isEqualTo(cantidadAntes);
        verify(mesas, never()).insertar(org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test void erroresDeAltaYEdicionQuedanAsociadosAlCampo() throws Exception {
        var alta = mvc.perform(post("/recepcion/mesas").with(actor("RECEPCIONISTA")).with(csrf())
                .param("numero", "0").param("capacidad", "-1").param("ubicacion", "   "))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(alta)
            .contains("id=\"numero-error\"", "aria-describedby=\"numero-error\"", "aria-invalid=\"true\"")
            .contains("id=\"capacidad-error\"", "aria-describedby=\"capacidad-error\"")
            .contains("id=\"ubicacion-error\"", "aria-describedby=\"ubicacion-error\"");

        int id = mesa(4, "Fixture ARIA", "LIBRE");
        var edicion = mvc.perform(edicion(id, nuevoNumero(), 4, "Fixture ARIA").param("estado", "RESERVADA"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        assertThat(edicion)
            .contains("id=\"estado-error\"", "aria-describedby=\"estado-error\"", "aria-invalid=\"true\"");
    }

    @Test void ubicacionSobreCincuentaCaracteresNoSeGuarda() throws Exception {
        mvc.perform(post("/recepcion/mesas").with(actor("RECEPCIONISTA")).with(csrf())
                .param("numero", Integer.toString(nuevoNumero())).param("capacidad", "4")
                .param("ubicacion", "x".repeat(51)))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("crearMesa", "ubicacion"));
    }

    @Test void numeroDuplicadoSeMuestraComoErrorDeCampoSinDatosJdbc() throws Exception {
        int existente = mesa(4, "Fixture duplicado", "LIBRE");
        int numero = jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, existente);

        var respuesta = mvc.perform(post("/recepcion/mesas").with(actor("RECEPCIONISTA")).with(csrf())
                .param("numero", Integer.toString(numero)).param("capacidad", "4").param("ubicacion", "Ventana"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("crearMesa", "numero"))
            .andReturn();

        assertThat(respuesta.getResponse().getContentAsString())
            .doesNotContain("SQLException", "DuplicateKeyException", "uq_mesas_numero");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mesas WHERE numero = ?", Integer.class, numero)).isEqualTo(1);
    }

    @Test void edicionSinEstadoConservaEstadoYActualizaNumeroCapacidadUbicacion() throws Exception {
        int id = mesa(4, "Salón anterior", "OCUPADA");
        int nuevoNumero = nuevoNumero();

        mvc.perform(edicion(id, nuevoNumero, 6, "Salón lateral"))
            .andExpect(status().is(303))
            .andExpect(redirectedUrl("/recepcion/mesas?actualizada"));

        assertThat(jdbc.queryForMap("SELECT numero, capacidad, ubicacion, estado FROM mesas WHERE id_mesa = ?", id))
            .containsEntry("numero", nuevoNumero)
            .containsEntry("capacidad", 6)
            .containsEntry("ubicacion", "Salón lateral")
            .containsEntry("estado", "OCUPADA");
    }

    @ParameterizedTest
    @ValueSource(strings = {"LIBRE", "OCUPADA", "INACTIVA", "MANTENIMIENTO"})
    void permiteLosEstadosManualesAcordados(String estado) throws Exception {
        int id = mesa(4, "Fixture estados", "LIBRE");

        mvc.perform(edicion(id, nuevoNumero(), 4, "Fixture estados")
                .param("estado", estado))
            .andExpect(status().is(303));

        assertThat(jdbc.queryForObject("SELECT estado FROM mesas WHERE id_mesa = ?", String.class, id))
            .isEqualTo(estado);
    }

    @Test void estadoReservadaNoSeAceptaComoCambioManual() throws Exception {
        int id = mesa(4, "Fixture estado derivado", "LIBRE");

        mvc.perform(edicion(id, nuevoNumero(), 4, "Fixture estado derivado").param("estado", "RESERVADA"))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/editar-mesa"))
            .andExpect(model().attributeHasFieldErrors("editarMesa", "estado"));

        assertThat(jdbc.queryForObject("SELECT estado FROM mesas WHERE id_mesa = ?", String.class, id))
            .isEqualTo("LIBRE");
    }

    @Test void reduccionIncompatibleConReservaActivaSeRechazaYConservaLaCapacidad() throws Exception {
        int id = mesa(4, "Fixture reserva activa", "LIBRE");
        int cliente = jdbc.queryForObject(
            "SELECT id_usuario FROM usuarios WHERE correo = 'ana.torres@correo.test'", Integer.class);
        jdbc.update("INSERT INTO reservas(id_cliente, id_mesa, fecha, hora_inicio, hora_fin, numero_personas) "
            + "VALUES (?, ?, '2030-01-16', '13:00', '14:00', 4)", cliente, id);

        mvc.perform(edicion(id, nuevoNumero(), 3, "Fixture reserva activa"))
            .andExpect(status().isOk())
            .andExpect(view().name("recepcion/editar-mesa"))
            .andExpect(model().attributeHasFieldErrors("editarMesa", "capacidad"));

        assertThat(jdbc.queryForObject("SELECT capacidad FROM mesas WHERE id_mesa = ?", Integer.class, id))
            .isEqualTo(4);
    }

    @Test void numeroDuplicadoEnEdicionNoCambiaLaMesa() throws Exception {
        int primera = mesa(4, "Fixture uno", "LIBRE");
        int segunda = mesa(4, "Fixture dos", "LIBRE");
        int numeroExistente = jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, segunda);

        mvc.perform(edicion(primera, numeroExistente, 5, "Cambio rechazado"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("editarMesa", "numero"));

        assertThat(jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, primera))
            .isNotEqualTo(numeroExistente);
    }

    @Test void clienteNoPuedeConsultarNiCambiarMesas() throws Exception {
        int id = mesa(4, "Fixture protegido", "LIBRE");
        int numeroOriginal = jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, id);

        mvc.perform(get("/recepcion/mesas").with(user(new UsuarioAutenticado(
                usuarios.porCorreo("ana.torres@correo.test").orElseThrow(), reloj))))
            .andExpect(status().isForbidden());
        mvc.perform(post("/recepcion/mesas/{id}/editar", id)
                .with(user(new UsuarioAutenticado(usuarios.porCorreo("ana.torres@correo.test").orElseThrow(), reloj)))
                .with(csrf()).param("numero", Integer.toString(nuevoNumero()))
                .param("capacidad", "7").param("ubicacion", "No autorizado"))
            .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, id))
            .isEqualTo(numeroOriginal);
    }

    @Test void postSinCsrfSeRechazaAntesDeModificar() throws Exception {
        int id = mesa(4, "Fixture CSRF", "LIBRE");
        int numeroOriginal = jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, id);

        mvc.perform(post("/recepcion/mesas/{id}/editar", id).with(actor("RECEPCIONISTA"))
                .param("numero", Integer.toString(nuevoNumero())).param("capacidad", "5")
                .param("ubicacion", "Cambio sin token"))
            .andExpect(status().isForbidden());

        assertThat(jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa = ?", Integer.class, id))
            .isEqualTo(numeroOriginal);
    }

    @Test void servicioExigeRolYPermisoGestionarMesas() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "recepcionista", null, AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "GESTIONAR_MESAS")));
        assertThatCode(servicio::listar).doesNotThrowAnyException();

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "recepcionista-sin-permiso", null, AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA")));
        assertThatThrownBy(servicio::listar).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "cliente-con-permiso", null, AuthorityUtils.createAuthorityList("ROLE_CLIENTE", "GESTIONAR_MESAS")));
        assertThatThrownBy(servicio::listar).isInstanceOf(AccessDeniedException.class);
    }
}
