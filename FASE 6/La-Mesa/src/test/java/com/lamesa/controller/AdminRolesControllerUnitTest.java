package com.lamesa.controller;

import com.lamesa.repository.AdminRolesRepository;
import com.lamesa.service.PermisosService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminRolesControllerUnitTest {
    @Test
    void bitacoraEntregaColeccionVaciaParaMostrarEstadoSinCambios() {
        var repositorio = mock(AdminRolesRepository.class);
        when(repositorio.auditoriaReciente()).thenReturn(List.of());
        var controlador = new AdminRolesController(repositorio, mock(PermisosService.class));
        var modelo = new ExtendedModelMap();

        assertThat(controlador.bitacora(modelo)).isEqualTo("admin/auditoria-lista");
        assertThat(modelo.get("registros")).isEqualTo(List.of());
    }
}
