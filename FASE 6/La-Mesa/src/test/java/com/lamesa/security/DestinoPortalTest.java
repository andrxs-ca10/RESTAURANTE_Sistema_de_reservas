package com.lamesa.security;

import com.lamesa.model.Cuenta;
import java.time.Clock;
import java.util.Arrays;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.assertj.core.api.Assertions.assertThat;

class DestinoPortalTest {
    @ParameterizedTest
    @CsvSource({
        "CLIENTE,GESTIONAR_RESERVAS_PROPIAS,/cliente",
        "ADMINISTRADOR,GESTIONAR_USUARIOS_ROLES,/admin",
        "RECEPCIONISTA,VER_PANEL_RESERVAS,/recepcion",
        "RECEPCIONISTA,GESTIONAR_MESAS,/recepcion/mesas",
        "ADMINISTRADOR,BUSCAR_CLIENTES,/recepcion/clientes",
        "CLIENTE,CONSULTAR_DISPONIBILIDAD,/disponibilidad",
        "CLIENTE,EDITAR_PERFIL_PROPIO,/mi-perfil",
        "CLIENTE,GESTIONAR_USUARIOS_ROLES,/panel",
        "RECEPCIONISTA,GESTIONAR_RESERVAS_PROPIAS,/panel",
        "CLIENTE,SIN_PERMISOS,/panel"
    })
    void entradaRespetaRolYPermisoSinEnviarAUnModuloDenegado(String rol, String permisos, String ruta) {
        var cuenta = new Cuenta(1, "Fixture", "fixture@test.test", "1000000000", "fixture",
            "ACTIVO", rol, null, Arrays.asList(permisos.split(";")));
        assertThat(DestinoPortal.para(new UsuarioAutenticado(cuenta, Clock.systemUTC()))).isEqualTo(ruta);
    }
}
