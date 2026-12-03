package com.lamesa;

import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("sin-bd")
class ArranqueSinBaseDatosTest {
    @Autowired WebApplicationContext contexto;
    @Autowired Clock reloj;
    MockMvc mvc;

    @BeforeEach
    void preparar() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @Test void arrancaConHoraDeBogota() {
        assertThat(reloj.getZone().getId()).isEqualTo("America/Bogota");
        assertThat(contexto.getBeansOfType(javax.sql.DataSource.class)).isEmpty();
    }

    @Test void informaProcesoVivo() throws Exception {
        mvc.perform(get("/estado/vivo")).andExpect(status().isOk())
            .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test void noDeclaraConexionSinBaseDatos() throws Exception {
        mvc.perform(get("/estado/listo")).andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.estado").value("NO_DISPONIBLE"));
    }

    @Test void cierraRutasDeNegocio() throws Exception {
        mvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
    }

    @Test void rechazaPostSinCsrf() throws Exception {
        mvc.perform(post("/estado/vivo")).andExpect(status().isForbidden());
    }
}
