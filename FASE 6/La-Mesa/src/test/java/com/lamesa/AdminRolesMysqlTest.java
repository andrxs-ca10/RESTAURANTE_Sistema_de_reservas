package com.lamesa;

import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.PermisosService;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_DB_RULES", matches = "true")
class AdminRolesMysqlTest {
    private static final String CORREO_ADMIN = "admin@restaurante.test";
    private static final String CORREO_CLIENTE = "ana.torres@correo.test";
    @Autowired WebApplicationContext contexto;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PermisosService permisos;
    @Autowired Clock reloj;
    MockMvc mvc;

    @BeforeEach
    void preparar() {
        assertThat(System.getenv("DB_URL")).contains(":3326/");
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
            .apply(SecurityMockMvcConfigurers.springSecurity()).build();
    }

    private MockHttpSession iniciarSesion(String correo, String variableClave, String destino) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").with(csrf())
                .param("username", correo).param("password", System.getenv(variableClave)))
            .andExpect(status().isFound()).andExpect(redirectedUrl(destino))
            .andReturn().getRequest().getSession(false);
    }

    private int idRol(String nombre) {
        return jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre=?", Integer.class, nombre);
    }

    private long idUsuario(String correo) {
        return jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo=?", Long.class, correo);
    }

    private void comoAdmin(Runnable operacion) {
        var cuenta = usuarios.porCorreo(CORREO_ADMIN).orElseThrow();
        var principal = new UsuarioAutenticado(cuenta, reloj);
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new UsernamePasswordAuthenticationToken(
            principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
        try {
            operacion.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @Transactional
    void revisarPermisosNoEscribeYConfirmarRegistraYRevocaSesiones() throws Exception {
        MockHttpSession admin = iniciarSesion(CORREO_ADMIN, "DEMO_ADMIN_PASSWORD", "/admin");
        MockHttpSession cliente = iniciarSesion(CORREO_CLIENTE, "DEMO_CLIENTE_PASSWORD", "/cliente");
        int rolCliente = idRol("CLIENTE");
        long responsable = idUsuario(CORREO_ADMIN);
        long registrosAntes = jdbc.queryForObject(
            "SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_responsable=? AND id_usuario_afectado IS NULL",
            Long.class, responsable);

        mvc.perform(post("/admin/permisos/{rol}/confirmar", rolCliente).session(admin).with(csrf()))
            .andExpect(status().isOk()).andExpect(view().name("admin/permisos-confirmar"))
            .andExpect(model().attribute("retirados", org.hamcrest.Matchers.not(org.hamcrest.Matchers.empty())));

        assertThat(jdbc.queryForList("SELECT id_permiso FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente))
            .isNotEmpty();
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_responsable=? AND id_usuario_afectado IS NULL",
            Long.class, responsable)).isEqualTo(registrosAntes);

        mvc.perform(post("/admin/permisos/{rol}/guardar", rolCliente).session(admin).with(csrf()))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/admin/permisos?guardado"));

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente))
            .isZero();
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_responsable=? AND id_usuario_afectado IS NULL",
            Long.class, responsable)).isGreaterThan(registrosAntes);
        mvc.perform(get("/mi-perfil").session(cliente))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/login?actualizada"));
        assertThat(jdbc.queryForObject("SELECT @usuario_actual", String.class)).isNull();
    }

    @Test
    @Transactional
    void revisarCuentaNoPersisteYConfirmarRegistraResponsableAfectadoFechaYDetalle() throws Exception {
        MockHttpSession admin = iniciarSesion(CORREO_ADMIN, "DEMO_ADMIN_PASSWORD", "/admin");
        MockHttpSession cliente = iniciarSesion(CORREO_CLIENTE, "DEMO_CLIENTE_PASSWORD", "/cliente");
        long afectado = idUsuario(CORREO_CLIENTE);
        long responsable = idUsuario(CORREO_ADMIN);
        String nombreResponsable = jdbc.queryForObject("SELECT nombre FROM usuarios WHERE id_usuario=?", String.class, responsable);
        int rolRecepcion = idRol("RECEPCIONISTA");
        long registrosAntes = jdbc.queryForObject(
            "SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_afectado=?", Long.class, afectado);

        mvc.perform(post("/admin/usuarios/{id}/confirmar", afectado).session(admin).with(csrf())
                .param("rol", Integer.toString(rolRecepcion)).param("estado", "INACTIVO")
                .param("id_usuario", Long.toString(responsable)).param("contrasena_hash", "intento-de-binding"))
            .andExpect(status().isOk()).andExpect(view().name("admin/usuarios-confirmar"));
        assertThat(jdbc.queryForMap("SELECT id_rol,estado FROM usuarios WHERE id_usuario=?", afectado))
            .containsEntry("id_rol", idRol("CLIENTE")).containsEntry("estado", "ACTIVO");
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_afectado=?", Long.class, afectado))
            .isEqualTo(registrosAntes);

        mvc.perform(post("/admin/usuarios/{id}/guardar", afectado).session(admin).with(csrf())
                .param("rol", Integer.toString(rolRecepcion)).param("estado", "INACTIVO"))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/admin/usuarios?guardado"));

        assertThat(jdbc.queryForMap("SELECT id_rol,estado FROM usuarios WHERE id_usuario=?", afectado))
            .containsEntry("id_rol", rolRecepcion).containsEntry("estado", "INACTIVO");
        var registro = jdbc.queryForMap("SELECT id_registro,fecha_hora FROM registros_cambio "
            + "WHERE id_usuario_responsable=? AND id_usuario_afectado=? ORDER BY id_registro DESC LIMIT 1",
            responsable, afectado);
        assertThat(registro.get("fecha_hora")).isNotNull();

        var bitacora = mvc.perform(get("/admin/auditoria/bitacora").session(admin))
            .andExpect(status().isOk()).andExpect(view().name("admin/auditoria-lista"))
            .andReturn().getResponse().getContentAsString();
        assertThat(bitacora).contains("Ana Torres", "Afectado", "Ver detalle");
        var detalle = mvc.perform(get("/admin/auditoria/registros/{id}", registro.get("id_registro")).session(admin))
            .andExpect(status().isOk()).andExpect(view().name("admin/auditoria-detalle"))
            .andReturn().getResponse().getContentAsString();
        assertThat(detalle).contains("Ana Torres", nombreResponsable, "Descripción", "Fecha y hora")
            .doesNotContain("contrasena_hash", System.getenv("DEMO_ADMIN_PASSWORD"));
        mvc.perform(get("/cliente").session(cliente))
            .andExpect(status().isFound()).andExpect(redirectedUrl("/login?actualizada"));
        assertThat(jdbc.queryForObject("SELECT @usuario_actual", String.class)).isNull();
    }

    @Test
    void rechazaCsrfPermisoAusenteEntradasInvalidasYUsuarioSinAcceso() throws Exception {
        MockHttpSession admin = iniciarSesion(CORREO_ADMIN, "DEMO_ADMIN_PASSWORD", "/admin");
        MockHttpSession cliente = iniciarSesion(CORREO_CLIENTE, "DEMO_CLIENTE_PASSWORD", "/cliente");
        int rolCliente = idRol("CLIENTE");
        long idAna = idUsuario(CORREO_CLIENTE);
        int permiso = jdbc.queryForObject("SELECT MIN(id_permiso) FROM permisos", Integer.class);

        mvc.perform(post("/admin/permisos/{rol}/confirmar", rolCliente).session(admin))
            .andExpect(status().isForbidden());
        mvc.perform(post("/admin/usuarios/{id}/confirmar", idAna).session(admin).with(csrf())
                .param("rol", "-1").param("estado", "INACTIVO"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/usuarios/{id}/guardar", idAna).session(admin).with(csrf())
                .param("rol", Integer.toString(idRol("CLIENTE"))).param("estado", "BORRADO"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/permisos/{rol}/confirmar", rolCliente).session(admin).with(csrf())
                .param("seleccion", Integer.toString(permiso), Integer.toString(permiso)))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/admin/permisos/{rol}/guardar", rolCliente).session(admin).with(csrf())
                .param("seleccion", Integer.toString(Integer.MAX_VALUE)))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/admin/auditoria/bitacora").session(cliente)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/permisos/{rol}/confirmar", rolCliente).session(cliente).with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    void lasVistasAdministrativasNoIncluyenCamposDeAutenticacion() throws Exception {
        MockHttpSession admin = iniciarSesion(CORREO_ADMIN, "DEMO_ADMIN_PASSWORD", "/admin");
        for (String ruta : List.of("/admin/usuarios", "/admin/permisos", "/admin/auditoria/bitacora")) {
            String html = mvc.perform(get(ruta).session(admin)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
            assertThat(html).doesNotContain("contrasena_hash", System.getenv("DEMO_ADMIN_PASSWORD"));
        }
    }

    @Test
    void cambiosConcurrentesDePermisosSeSerializanPorRol() throws Exception {
        int rolCliente = idRol("CLIENTE");
        Set<Integer> iniciales = new HashSet<>(jdbc.queryForList(
            "SELECT id_permiso FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente));
        List<Integer> permisosDisponibles = jdbc.queryForList(
            "SELECT id_permiso FROM permisos ORDER BY id_permiso", Integer.class);
        assertThat(permisosDisponibles).hasSizeGreaterThanOrEqualTo(2);
        List<Integer> seleccionA = List.of(permisosDisponibles.get(0));
        List<Integer> seleccionB = List.of(permisosDisponibles.get(1));
        var inicio = new CountDownLatch(1);
        Set<Integer> finalesConcurrentes;

        try (var grupo = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var tareas = List.of(seleccionA, seleccionB).stream().map(seleccion -> grupo.submit(() -> {
                if (!inicio.await(5, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("No inició la barrera concurrente.");
                }
                comoAdmin(() -> permisos.cambiarPermisos(rolCliente, seleccion));
                return true;
            })).toList();
            inicio.countDown();
            for (var tarea : tareas) {
                assertThat(tarea.get(20, TimeUnit.SECONDS)).isTrue();
            }
            finalesConcurrentes = new HashSet<>(jdbc.queryForList(
                "SELECT id_permiso FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente));
            assertThat(finalesConcurrentes).isIn(new HashSet<>(seleccionA), new HashSet<>(seleccionB));
            assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente))
                .isEqualTo(finalesConcurrentes.size());
        } finally {
            comoAdmin(() -> permisos.cambiarPermisos(rolCliente, iniciales.stream().toList()));
        }

        Set<Integer> restaurados = new HashSet<>(jdbc.queryForList(
            "SELECT id_permiso FROM roles_permisos WHERE id_rol=?", Integer.class, rolCliente));
        assertThat(restaurados).isEqualTo(iniciales);
    }
}
