package com.lamesa;

import com.lamesa.dto.CrearReservaForm;
import com.lamesa.dto.MesaDisponible;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.GestionReservaService;
import com.lamesa.service.ReservaService;
import java.nio.charset.StandardCharsets;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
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

/** B11 / HU-07: modificación y cancelación propias contra MySQL 3326 (transacción revertida por prueba). */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(GestionReservaMysqlTest.TiempoPruebas.class)
@Transactional
class GestionReservaMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired Clock reloj;
    @Autowired GestionReservaService gestion;
    @Autowired ReservaService reservas;
    @Autowired com.lamesa.service.PermisosService permisos;
    MockMvc mvc;
    boolean fechaSqlControlada;

    @TestConfiguration static class TiempoPruebas {
        @Bean @Primary Clock relojGestionPruebas() {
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

    @Test void gestionPropiaSinConsultarDisponibilidadConservaEdicionDeMesaActual() throws Exception {
        long c = cliente(); int a = mesa(4);
        long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        int rol = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='CLIENTE'", Integer.class);
        var seleccion = jdbc.queryForList("SELECT rp.id_permiso FROM roles_permisos rp JOIN permisos p ON p.id_permiso=rp.id_permiso WHERE rp.id_rol=? AND p.nombre<>'CONSULTAR_DISPONIBILIDAD'", Integer.class, rol);
        var admin = new UsuarioAutenticado(usuarios.porCorreo("admin@restaurante.test").orElseThrow(), reloj);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(admin, null, admin.getAuthorities()));
        try { permisos.cambiarPermisos(rol, seleccion); }
        finally { SecurityContextHolder.clearContext(); }
        String pagina = html(mvc.perform(get("/cliente/reservas/{id}/editar", id).with(como(c)))
            .andExpect(status().isOk()).andReturn());
        assertThat(pagina).contains("Mantener mesa", "Guardar cambios", "no tiene permiso para consultar mesas alternativas");
        mvc.perform(get("/disponibilidad").with(como(c))).andExpect(status().isForbidden());
        mvc.perform(modificar(id, a, "2030-01-16", "14:00", "15:00", 2).with(como(c)).with(csrf()))
            .andExpect(status().isSeeOther());
        assertThat(fila(id).get("hora_inicio").toString()).startsWith("14:00");
        // La transacción del test revierte permisos, auditoría y reserva; no toca el entorno operativo.
    }

    long cliente() {
        String correo = "gestion-" + UUID.randomUUID() + "@test.test";
        String telefono = Long.toString(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT ?,?,?,?,id_rol FROM roles WHERE nombre='CLIENTE'",
            "Cliente Gestion", correo, telefono, encoder.encode("Clave-" + UUID.randomUUID()));
        return jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo=?", Long.class, correo);
    }
    RequestPostProcessor como(long cliente) { return user(new UsuarioAutenticado(usuarios.porId(cliente).orElseThrow(), reloj)); }
    RequestPostProcessor comoCorreo(String correo) { return user(new UsuarioAutenticado(usuarios.porCorreo(correo).orElseThrow(), reloj)); }
    int mesa(int capacidad) {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,?,'Fixture B11','LIBRE')", numero, capacidad);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    long reserva(long cliente, int mesa, String fecha, String inicio, String fin, String estado) {
        String inicial = estado.equals("FINALIZADA") ? "CONFIRMADA" : estado.equals("CANCELADA") ? "PENDIENTE" : estado;
        var clave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas,estado) VALUES(?,?,?,?,?,2,?)",
                Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, cliente); ps.setInt(2, mesa); ps.setString(3, fecha); ps.setString(4, inicio); ps.setString(5, fin); ps.setString(6, inicial);
            return ps;
        }, clave);
        long id = clave.getKey().longValue();
        if (!estado.equals(inicial)) jdbc.update("UPDATE reservas SET estado=? WHERE id_reserva=?", estado, id);
        return id;
    }
    Map<String, Object> fila(long id) {
        return jdbc.queryForMap("SELECT id_cliente,id_mesa,codigo_unico,fecha,hora_inicio,hora_fin,numero_personas,estado FROM reservas WHERE id_reserva=?", id);
    }
    MockHttpServletRequestBuilder modificar(long id, int mesa, String fecha, String inicio, String fin, int personas) {
        return post("/cliente/reservas/{id}/modificar", id).param("idMesa", "" + mesa).param("fecha", fecha)
            .param("horaInicio", inicio).param("horaFin", fin).param("personas", "" + personas);
    }
    String html(MvcResult r) throws Exception { return r.getResponse().getContentAsString(StandardCharsets.UTF_8); }

    @Test void editarPropiaMuestraDatosActualesMantenerMesaYFormularioConCsrf() throws Exception {
        long c = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        String codigo = (String) fila(id).get("codigo_unico");
        int numero = jdbc.queryForObject("SELECT numero FROM mesas WHERE id_mesa=?", Integer.class, a);
        String pagina = html(mvc.perform(get("/cliente/reservas/{id}/editar", id).with(como(c))).andExpect(status().isOk())
            .andExpect(view().name("cliente/editar-reserva")).andReturn());
        assertThat(pagina).contains(codigo, "value=\"2030-01-16\"", "Mantener mesa " + numero + " (actual)",
            "action=\"/cliente/reservas/" + id + "/modificar\" method=\"post\"", "name=\"_csrf\"");
    }

    @Test void verMesasParaNuevosCriteriosConsultaDisponibilidadSinMesaActual() throws Exception {
        long c = cliente();int a = mesa(4);int b = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        var r = mvc.perform(get("/cliente/reservas/{id}/editar", id).with(como(c)).param("fecha", "2030-01-17")
                .param("horaInicio", "18:00").param("horaFin", "19:00").param("personas", "3"))
            .andExpect(status().isOk()).andReturn();
        @SuppressWarnings("unchecked") var mesas = (List<MesaDisponible>) r.getModelAndView().getModel().get("mesas");
        assertThat(mesas).extracting(MesaDisponible::idMesa).contains((long) b).doesNotContain((long) a);
        assertThat(html(r)).contains("name=\"fecha\" value=\"2030-01-17\"", "name=\"horaInicio\" value=\"18:00\"");
    }

    @Test void editarAjenaOInexistente404YTerminal409() throws Exception {
        long c = cliente();long otro = cliente();int a = mesa(4);
        long ajena = reserva(otro, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        mvc.perform(get("/cliente/reservas/{id}/editar", ajena).with(como(c))).andExpect(status().isNotFound());
        long inexistente = jdbc.queryForObject("SELECT COALESCE(MAX(id_reserva),0)+1000 FROM reservas", Long.class);
        mvc.perform(get("/cliente/reservas/{id}/editar", inexistente).with(como(c))).andExpect(status().isNotFound());
        for (String estado : List.of("CANCELADA", "FINALIZADA")) {
            long terminal = reserva(c, mesa(4), "2030-01-16", "13:00", "14:00", estado);
            mvc.perform(get("/cliente/reservas/{id}/editar", terminal).with(como(c))).andExpect(status().isConflict());
        }
    }

    @Test void modificarPropiaConservaIdYCodigoYCambiaDatos() throws Exception {
        long c = cliente();int a = mesa(4);int b = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        var antes = fila(id);int total = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        mvc.perform(modificar(id, b, "2030-01-17", "18:00", "19:30", 3).with(como(c)).with(csrf()))
            .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/cliente/reservas/" + id + "/detalle?modificada"));
        var despues = fila(id);
        assertThat(despues.get("codigo_unico")).isEqualTo(antes.get("codigo_unico"));
        assertThat(((Number) despues.get("id_mesa")).intValue()).isEqualTo(b);
        assertThat(despues.get("fecha").toString()).isEqualTo("2030-01-17");
        assertThat(despues.get("hora_fin").toString()).startsWith("19:30");
        assertThat(((Number) despues.get("numero_personas")).intValue()).isEqualTo(3);
        assertThat(despues.get("estado")).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(total);
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/detalle", id).param("modificada", "").with(como(c))).andReturn()))
            .contains("Reserva modificada", "role=\"status\"");
    }

    @Test void modificarIgnoraCodigoEstadoYClienteEnviados() throws Exception {
        long c = cliente();long otro = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        String codigo = (String) fila(id).get("codigo_unico");
        mvc.perform(modificar(id, a, "2030-01-16", "15:00", "16:00", 2).param("codigoUnico", "RES-FALSO").param("estado", "CONFIRMADA")
                .param("idCliente", "" + otro).param("idReserva", "1").with(como(c)).with(csrf()))
            .andExpect(status().isSeeOther());
        var f = fila(id);
        assertThat(f.get("codigo_unico")).isEqualTo(codigo);
        assertThat(f.get("estado")).isEqualTo("PENDIENTE");
        assertThat(((Number) f.get("id_cliente")).longValue()).isEqualTo(c);
    }

    @Test void modificarOCancelarAjenaOInexistente404SinCambios() throws Exception {
        long c = cliente();long otro = cliente();int a = mesa(4);long ajena = reserva(otro, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        var antes = fila(ajena);
        mvc.perform(modificar(ajena, a, "2030-01-16", "15:00", "16:00", 2).with(como(c)).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", ajena).with(como(c)).with(csrf())).andExpect(status().isNotFound());
        assertThat(fila(ajena)).isEqualTo(antes);
        long inexistente = jdbc.queryForObject("SELECT COALESCE(MAX(id_reserva),0)+1000 FROM reservas", Long.class);
        mvc.perform(post("/cliente/reservas/{id}/cancelar", inexistente).with(como(c)).with(csrf())).andExpect(status().isNotFound());
    }

    @Test void sinCsrfResponde403SinCambios() throws Exception {
        long c = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        var antes = fila(id);
        mvc.perform(modificar(id, a, "2030-01-16", "15:00", "16:00", 2).with(como(c))).andExpect(status().isForbidden());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(como(c))).andExpect(status().isForbidden());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(como(c)).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        assertThat(fila(id)).isEqualTo(antes);
    }

    @ParameterizedTest @ValueSource(strings = {"CANCELADA", "FINALIZADA"})
    void reservasTerminadasNoSeModificanNiCancelan(String estado) throws Exception {
        long c = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", estado);
        var antes = fila(id);
        mvc.perform(modificar(id, a, "2030-01-16", "15:00", "16:00", 2).with(como(c)).with(csrf())).andExpect(status().isConflict());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(como(c)).with(csrf())).andExpect(status().isConflict());
        assertThat(fila(id)).isEqualTo(antes);
    }

    @Test void conflictoConOtraReservaResponde409YNoCambiaNada() throws Exception {
        long c = cliente();long otro = cliente();int a = mesa(4);int b = mesa(4);
        long mia = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        reserva(otro, b, "2030-01-17", "18:00", "19:00", "CONFIRMADA");
        var antes = fila(mia);
        var r = mvc.perform(modificar(mia, b, "2030-01-17", "18:30", "19:30", 2).with(como(c)).with(csrf()))
            .andExpect(status().isConflict()).andReturn();
        assertThat(html(r)).doesNotContain("SQLException", "RN-01", "sp_validar");
        assertThat(fila(mia)).isEqualTo(antes);
    }

    @Test void anticipacionHorarioYCapacidadSeRevalidanAlGuardar() throws Exception {
        long c = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "PENDIENTE");
        var antes = fila(id);
        jdbc.update("UPDATE configuraciones_restaurante SET anticipacion_minima_minutos=180 WHERE id_configuracion=1");
        mvc.perform(modificar(id, a, "2030-01-15", "11:30", "12:30", 2).with(como(c)).with(csrf())).andExpect(status().isConflict());
        mvc.perform(modificar(id, a, "2030-01-16", "21:30", "22:30", 2).with(como(c)).with(csrf())).andExpect(status().isConflict());
        mvc.perform(modificar(id, a, "2030-01-16", "13:00", "14:00", 5).with(como(c)).with(csrf())).andExpect(status().isConflict());
        mvc.perform(modificar(id, a, "2030-01-14", "13:00", "14:00", 2).with(como(c)).with(csrf()))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("modificacion", "fecha"));
        mvc.perform(modificar(id, a, "2030-01-16", "14:00", "13:00", 2).with(como(c)).with(csrf()))
            .andExpect(status().isOk()).andExpect(model().attributeHasErrors("modificacion"));
        assertThat(fila(id)).isEqualTo(antes);
    }

    @Test void cancelarPropiaConservaFilaLiberaElIntervaloYNoSeRepite() throws Exception {
        long c = cliente();long otro = cliente();int a = mesa(4);long id = reserva(c, a, "2030-01-16", "13:00", "14:00", "CONFIRMADA");
        int total = jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class);
        assertThat(disponibles()).doesNotContain((long) a);
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(como(c)).with(csrf()))
            .andExpect(status().isSeeOther()).andExpect(redirectedUrl("/cliente/reservas/" + id + "/detalle?cancelada"));
        assertThat(fila(id).get("estado")).isEqualTo("CANCELADA");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas", Integer.class)).isEqualTo(total);
        assertThat(disponibles()).contains((long) a);
        // Otro cliente puede ocupar el intervalo liberado mediante el flujo de creación existente.
        var u = new UsuarioAutenticado(usuarios.porId(otro).orElseThrow(), reloj);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(u, null, u.getAuthorities()));
        var form = new CrearReservaForm();form.setIdMesa(a);form.setFecha(LocalDate.of(2030, 1, 16));
        form.setHoraInicio(LocalTime.of(13, 0));form.setHoraFin(LocalTime.of(14, 0));form.setPersonas(2);
        assertThat(reservas.crear(form).idMesa()).isEqualTo((long) a);
        SecurityContextHolder.clearContext();
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(como(c)).with(csrf())).andExpect(status().isConflict());
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/detalle", id).param("cancelada", "").with(como(c))).andReturn()))
            .contains("Reserva cancelada", "Cancelada").doesNotContain("/editar", "/cancelar\"");
    }

    @SuppressWarnings("unchecked")
    List<Long> disponibles() throws Exception {
        var r = mvc.perform(get("/disponibilidad/resultados").with(comoCorreo("recepcion@restaurante.test")).param("fecha", "2030-01-16")
            .param("horaInicio", "13:00").param("horaFin", "14:00").param("personas", "2")).andExpect(status().isOk()).andReturn();
        return ((List<MesaDisponible>) r.getModelAndView().getModel().get("mesas")).stream().map(MesaDisponible::idMesa).toList();
    }

    @Test void detalleOfreceModificarYCancelarSoloSiEstaActiva() throws Exception {
        long c = cliente();long activa = reserva(c, mesa(4), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        long terminada = reserva(c, mesa(4), "2030-01-16", "13:00", "14:00", "FINALIZADA");
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/detalle", activa).with(como(c))).andReturn()))
            .contains("/cliente/reservas/" + activa + "/editar", "action=\"/cliente/reservas/" + activa + "/cancelar\"", "¿Deseas cancelar esta reserva?");
        assertThat(html(mvc.perform(get("/cliente/reservas/{id}/detalle", terminada).with(como(c))).andReturn()))
            .doesNotContain("/editar", "/cancelar\"");
    }

    @Test void accesoExigeSesionRolYPermiso() throws Exception {
        long c = cliente();long id = reserva(c, mesa(4), "2030-01-16", "13:00", "14:00", "PENDIENTE");
        mvc.perform(get("/cliente/reservas/{id}/editar", id)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/cliente/reservas/{id}/editar", id).with(comoCorreo("recepcion@restaurante.test"))).andExpect(status().isForbidden());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(comoCorreo("admin@restaurante.test")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/cliente/reservas/{id}/cancelar", id).with(user("sin-permiso").roles("CLIENTE")).with(csrf())).andExpect(status().isForbidden());
        assertThat(fila(id).get("estado")).isEqualTo("PENDIENTE");
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> gestion.cancelarPropia(id)).isInstanceOf(AuthenticationCredentialsNotFoundException.class);
    }
}
