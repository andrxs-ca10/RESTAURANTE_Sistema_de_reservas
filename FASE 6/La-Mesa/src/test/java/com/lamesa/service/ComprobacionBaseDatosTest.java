package com.lamesa.service;

import com.lamesa.repository.EsquemaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ComprobacionBaseDatosTest {
    @Test void noEstaListaAntesDeValidar() {
        var esquema = mock(EsquemaRepository.class);
        when(esquema.responde()).thenReturn(true);
        assertThat(new ComprobacionBaseDatos(esquema).disponible()).isFalse();
    }

    @Test void detectaPerdidaDeConexionTrasArranque() {
        var esquema = mock(EsquemaRepository.class);
        when(esquema.responde()).thenReturn(true, false);
        var servicio = new ComprobacionBaseDatos(esquema);
        servicio.run(null);
        assertThat(servicio.disponible()).isTrue();
        assertThat(servicio.disponible()).isFalse();
    }

    @Test void noPropagaDetallePrivadoDelProveedor() {
        var esquema = mock(EsquemaRepository.class);
        doThrow(new DataAccessResourceFailureException("detalle privado del proveedor"))
            .when(esquema).verificar();
        var servicio = new ComprobacionBaseDatos(esquema);
        assertThatThrownBy(() -> servicio.run(null))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageNotContaining("detalle privado").hasCause(null);
        assertThat(servicio.disponible()).isFalse();
    }
}
