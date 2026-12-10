package com.lamesa.service;

import com.lamesa.dto.BusquedaClienteForm;
import com.lamesa.dto.ClienteResumen;
import com.lamesa.dto.CriterioCliente;
import com.lamesa.repository.BusquedaClienteRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusquedaClienteServiceTest {
    private static final ValidatorFactory VALIDACION = Validation.buildDefaultValidatorFactory();
    private BusquedaClienteRepository repositorio;
    private BusquedaClienteService servicio;

    @BeforeEach void preparar() {
        repositorio = mock(BusquedaClienteRepository.class);
        servicio = new BusquedaClienteService(repositorio, VALIDACION.getValidator());
    }

    @AfterAll static void cerrar() { VALIDACION.close(); }

    @Test void buscaPorCriterioIndependienteYLimpiaEspaciosExternos() {
        var formulario = formulario(CriterioCliente.NOMBRE, "  Ana  ");
        var cliente = new ClienteResumen(3, "Ana Torres", "3102000001", "ana.torres@correo.test", "ACTIVO");
        when(repositorio.buscar(CriterioCliente.NOMBRE, "Ana")).thenReturn(List.of(cliente));

        assertThat(servicio.buscar(formulario)).containsExactly(cliente);
        verify(repositorio).buscar(CriterioCliente.NOMBRE, "Ana");
    }

    @Test void rechazaFormularioVacioAntesDeConsultar() {
        assertThatThrownBy(() -> servicio.buscar(new BusquedaClienteForm()))
            .isInstanceOf(BusquedaClienteService.BusquedaInvalidaException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void aplicaLimitesDelCriterioNombre() {
        assertThatThrownBy(() -> servicio.buscar(formulario(CriterioCliente.NOMBRE, "x".repeat(101))))
            .isInstanceOf(BusquedaClienteService.BusquedaInvalidaException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void aplicaLimitesDelCriterioTelefono() {
        assertThatThrownBy(() -> servicio.buscar(formulario(CriterioCliente.TELEFONO, "1".repeat(21))))
            .isInstanceOf(BusquedaClienteService.BusquedaInvalidaException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void entregaResultadosInmutables() {
        when(repositorio.buscar(CriterioCliente.CORREO, "ana"))
            .thenReturn(List.of(new ClienteResumen(3, "Ana", "3102000001", "ana@correo.test", "ACTIVO")));

        var resultado = servicio.buscar(formulario(CriterioCliente.CORREO, "ana"));

        assertThatThrownBy(() -> resultado.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void detalleInvalidoNoConsultaElRepositorio() {
        assertThatThrownBy(() -> servicio.detalle(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> servicio.detalle((long) Integer.MAX_VALUE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void detalleDeClienteInexistenteDevuelveNotFound() {
        when(repositorio.porIdCliente(41)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.detalle(41))
            .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }

    private BusquedaClienteForm formulario(CriterioCliente criterio, String texto) {
        var formulario = new BusquedaClienteForm();
        formulario.setCriterio(criterio);
        formulario.setTexto(texto);
        return formulario;
    }
}
