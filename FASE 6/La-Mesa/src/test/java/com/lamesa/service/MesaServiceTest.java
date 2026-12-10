package com.lamesa.service;

import com.lamesa.dto.CrearMesaForm;
import com.lamesa.dto.EditarMesaForm;
import com.lamesa.dto.MesaVista;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.repository.MesaRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MesaServiceTest {
    private static final ValidatorFactory VALIDACION = Validation.buildDefaultValidatorFactory();
    private MesaRepository repositorio;
    private MesaService servicio;

    @BeforeEach void preparar() {
        repositorio = mock(MesaRepository.class);
        servicio = new MesaService(repositorio, VALIDACION.getValidator());
    }

    @AfterAll static void cerrar() { VALIDACION.close(); }

    static CrearMesaForm altaValida() {
        var form = new CrearMesaForm();
        form.setNumero(31);
        form.setCapacidad(4);
        form.setUbicacion(" Terraza ");
        return form;
    }

    static EditarMesaForm edicionValida() {
        var form = new EditarMesaForm();
        form.setNumero(31);
        form.setCapacidad(4);
        form.setUbicacion("Terraza");
        return form;
    }

    @Test void listarEntregaUnaProyeccionInmutable() {
        var mesa = new MesaVista(7, 31, 4, "Terraza", "LIBRE");
        when(repositorio.listar()).thenReturn(List.of(mesa));

        var resultado = servicio.listar();

        assertThat(resultado).containsExactly(mesa);
        assertThatThrownBy(() -> resultado.add(mesa)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test void crearUsaElIdGeneradoYNormalizaLaUbicacion() {
        var form = altaValida();
        var mesa = new MesaVista(42, 31, 4, "Terraza", "LIBRE");
        when(repositorio.insertar(31, 4, "Terraza")).thenReturn(42L);
        when(repositorio.porId(42)).thenReturn(java.util.Optional.of(mesa));

        assertThat(servicio.crear(form)).isEqualTo(mesa);
        verify(repositorio).porId(42);
    }

    @Test void rechazaAltaInvalidaAntesDeAccederAlRepositorio() {
        var form = altaValida();
        form.setNumero(0);
        form.setCapacidad(-2);
        form.setUbicacion(" ");

        assertThatThrownBy(() -> servicio.crear(form)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void rechazaEdicionInvalidaAntesDeAccederAlRepositorio() {
        var form = edicionValida();
        form.setNumero(0);
        form.setCapacidad(0);
        form.setUbicacion(" ");

        assertThatThrownBy(() -> servicio.editar(7, form)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void numeroDuplicadoSeTraduceSinExponerElErrorJdbc() {
        when(repositorio.insertar(anyInt(), anyInt(), anyString()))
            .thenThrow(new DuplicateKeyException("detalle SQL interno"));

        assertThatThrownBy(() -> servicio.crear(altaValida()))
            .isInstanceOfSatisfying(DatoDuplicadoException.class, error -> {
                assertThat(error.campo()).isEqualTo("numero");
                assertThat(error.getMessage()).doesNotContain("SQL", "interno");
                assertThat(error.getCause()).isNull();
            });
    }

    @Test void rechazaIdsFueraDelRangoInt() {
        assertThatThrownBy(() -> servicio.obtener((long) Integer.MAX_VALUE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repositorio);
    }

    @Test void mesaInexistenteDevuelveNotFound() {
        when(repositorio.porId(99)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> servicio.obtener(99))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test void edicionSinEstadoConservaElEstadoExistente() {
        var form = edicionValida();
        when(repositorio.porIdParaEditar(7))
            .thenReturn(java.util.Optional.of(new MesaVista(7, 31, 4, "Terraza", "OCUPADA")));
        when(repositorio.actualizar(7, 31, 4, "Terraza", null)).thenReturn(1);
        when(repositorio.porId(7)).thenReturn(java.util.Optional.of(
            new MesaVista(7, 31, 4, "Terraza", "OCUPADA")));

        assertThat(servicio.editar(7, form).estado()).isEqualTo("OCUPADA");
        verify(repositorio).actualizar(7, 31, 4, "Terraza", null);
    }

    @Test void triggerDeCapacidadSeTraduceAErrorSeguroDelCampo() {
        var form = edicionValida();
        form.setCapacidad(2);
        when(repositorio.porIdParaEditar(7))
            .thenReturn(java.util.Optional.of(new MesaVista(7, 31, 4, "Terraza", "LIBRE")));
        when(repositorio.actualizar(7, 31, 2, "Terraza", null)).thenThrow(
            new DataIntegrityViolationException("interno", new SQLException("detalle SQL interno", "45000", 1644)));

        assertThatThrownBy(() -> servicio.editar(7, form))
            .isInstanceOfSatisfying(MesaService.MesaReglaException.class, error -> {
                assertThat(error.campo()).isEqualTo("capacidad");
                assertThat(error.getMessage()).contains("reserva activa").doesNotContain("SQL", "interno");
                assertThat(error.getCause()).isNull();
            });
        verify(repositorio, never()).porId(7);
    }
}
