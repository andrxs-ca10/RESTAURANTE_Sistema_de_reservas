package com.lamesa;

import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Opt-in B08 sobre el MySQL IT independiente. */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
    named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Transactional
class BusquedaClienteMysqlTest {
    @Autowired WebApplicationContext contexto;
    @Autowired UsuarioRepository usuarios;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock reloj;
    MockMvc mvc;

    @BeforeEach void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test void buscaPorNombreTelefonoYCorreoConResultadosReales() throws Exception {
        mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "NOMBRE").param("texto", "Ana"))
            .andExpect(status().isOk()).andExpect(view().name("recepcion/buscar-clientes"))
            .andExpect(model().attribute("busquedaRealizada", true))
            .andExpect(model().attribute("sinResultados", false));

        mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "TELEFONO").param("texto", "3102"))
            .andExpect(status().isOk()).andExpect(model().attribute("sinResultados", false));

        mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "CORREO").param("texto", "ANA.TORRES"))
            .andExpect(status().isOk()).andExpect(model().attribute("sinResultados", false));
    }

    @Test void criterioDeTelefonoMuestraCoincidenciasMultiples() throws Exception {
        var respuesta = mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "TELEFONO").param("texto", "3102"))
            .andExpect(status().isOk()).andReturn();
        var resultados = (java.util.List<?>) respuesta.getModelAndView().getModel().get("resultados");
        org.assertj.core.api.Assertions.assertThat(resultados).hasSizeGreaterThan(1);
    }

    @Test void sinCoincidenciasMuestraEstadoVacio() throws Exception {
        mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "CORREO").param("texto", "no-existe@correo.test"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("sinResultados", true))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("No encontramos clientes")));
    }

    @Test void limiteDeTelefonoSeAsociaAlCampo() throws Exception {
        mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "TELEFONO").param("texto", "1".repeat(21)))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrors("busqueda", "texto"));
    }

    @Test void criterioInvalidoNoDevuelveResultadosNiErrorJdbc() throws Exception {
        var respuesta = mvc.perform(get("/recepcion/clientes").with(actor())
                .param("criterio", "OTRO").param("texto", "ana"))
            .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("busqueda", "criterio"))
            .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(respuesta).doesNotContain("SQLException", "contrasena_hash");
    }

    @Test void detalleMuestraSoloProyeccionMinimaSinHash() throws Exception {
        int id = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo = ?", Integer.class,
            "ana.torres@correo.test");
        var respuesta = mvc.perform(get("/recepcion/clientes/{id}/detalle", id).with(actor()))
            .andExpect(status().isOk()).andExpect(view().name("recepcion/detalle-cliente"))
            .andExpect(model().attributeExists("cliente"))
            .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(respuesta)
            .contains("Ana Torres").doesNotContain("contrasena_hash", "HASH_FICTICIO");
    }

    @Test void clienteSinPermisoNoPuedeBuscarNiVerDetalle() throws Exception {
        var cliente = user(new UsuarioAutenticado(
            usuarios.porCorreo("ana.torres@correo.test").orElseThrow(), reloj));
        int id = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo = ?", Integer.class,
            "ana.torres@correo.test");

        mvc.perform(get("/recepcion/clientes").with(cliente).param("criterio", "NOMBRE").param("texto", "Ana"))
            .andExpect(status().isForbidden());
        mvc.perform(get("/recepcion/clientes/{id}/detalle", id).with(cliente))
            .andExpect(status().isForbidden());
    }

    @Test void recepcionistaSinPermisoDeBusquedaNoPuedeConsultar() throws Exception {
        var respuesta = org.springframework.security.core.userdetails.User.withUsername("recepcionista-prueba")
            .password("")
            .authorities("ROLE_RECEPCIONISTA", "VER_PANEL_RESERVAS")
            .build();

        mvc.perform(get("/recepcion/clientes").with(user(respuesta))
                .param("criterio", "NOMBRE").param("texto", "Ana"))
            .andExpect(status().isForbidden());
    }

    @Test void detalleDeUsuarioQueNoEsClienteRespondeNotFound() throws Exception {
        int id = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo = ?", Integer.class,
            "recepcion@restaurante.test");
        mvc.perform(get("/recepcion/clientes/{id}/detalle", id).with(actor()))
            .andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor actor() {
        return user(new UsuarioAutenticado(
            usuarios.porCorreo("recepcion@restaurante.test").orElseThrow(), reloj));
    }
}
