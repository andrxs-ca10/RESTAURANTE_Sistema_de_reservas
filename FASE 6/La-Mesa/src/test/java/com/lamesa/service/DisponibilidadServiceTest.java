package com.lamesa.service;

import com.lamesa.dto.ConsultaDisponibilidadForm;
import com.lamesa.dto.MesaDisponible;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.exception.ConsultaDisponibilidadException.Tipo;
import com.lamesa.repository.DisponibilidadRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.SimpleTransactionStatus;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(OutputCaptureExtension.class)
class DisponibilidadServiceTest {
    static final ValidatorFactory VALIDACION = Validation.buildDefaultValidatorFactory();
    DisponibilidadRepository mesas;
    PlatformTransactionManager manager;
    DisponibilidadService servicio;

    @BeforeEach void preparar() {
        mesas = mock(DisponibilidadRepository.class);
        manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(c -> new SimpleTransactionStatus());
        servicio = new DisponibilidadService(mesas,
            Clock.fixed(Instant.parse("2030-01-15T04:30:00Z"), ZoneOffset.UTC),
            VALIDACION.getValidator(), manager);
    }
    @AfterAll static void cerrar() { VALIDACION.close(); }

    static ConsultaDisponibilidadForm formulario() {
        var form = new ConsultaDisponibilidadForm();
        form.setFecha(LocalDate.of(2030, 1, 15));
        form.setHoraInicio(LocalTime.of(13, 0));
        form.setHoraFin(LocalTime.of(14, 0));
        form.setPersonas(2);
        return form;
    }

    @Test void consultaDevuelveContratoInmutableYTransaccionDeLectura() {
        var form = formulario();
        var mesa = new MesaDisponible(12L, 4, 4, "Salón");
        when(mesas.consultar(form.aIntervalo())).thenReturn(List.of(mesa));
        var resultado = servicio.consultar(form);
        assertThat(resultado).containsExactly(mesa);
        assertThatThrownBy(() -> resultado.add(mesa)).isInstanceOf(UnsupportedOperationException.class);
        var orden = inOrder(manager, mesas);
        orden.verify(manager).getTransaction(argThat(def -> def.isReadOnly() && def.getTimeout() == 5));
        orden.verify(mesas).consultar(form.aIntervalo());
        orden.verify(manager).commit(any());
    }

    @Test void resultadoVacioEsConsultaValida() {
        when(mesas.consultar(any())).thenReturn(List.of());
        assertThat(servicio.consultar(formulario())).isEmpty();
    }

    @Test void fechaDeBogotaNoSeRechazaPorEstarEnOtroDiaUtc() {
        var form = formulario();form.setFecha(LocalDate.of(2030, 1, 14));
        when(mesas.consultar(any())).thenReturn(List.of());
        assertThat(servicio.consultar(form)).isEmpty();
        verify(mesas).consultar(form.aIntervalo());
    }

    static Stream<ConsultaDisponibilidadForm> invalidos() {
        return Stream.of("fecha", "inicio", "fin", "cero", "negativo", "igual", "inverso", "fraccion", "rango", "pasada")
            .map(caso -> {
                var f = formulario();
                switch (caso) {
                    case "fecha" -> f.setFecha(null);
                    case "inicio" -> f.setHoraInicio(null);
                    case "fin" -> f.setHoraFin(null);
                    case "cero" -> f.setPersonas(0);
                    case "negativo" -> f.setPersonas(-1);
                    case "igual" -> f.setHoraFin(f.getHoraInicio());
                    case "inverso" -> f.setHoraFin(LocalTime.NOON);
                    case "fraccion" -> f.setHoraFin(LocalTime.of(14, 0, 0, 1));
                    case "rango" -> f.setFecha(LocalDate.of(10000, 1, 1));
                    case "pasada" -> f.setFecha(LocalDate.of(2030, 1, 13));
                    default -> throw new IllegalArgumentException();
                }
                return f;
            });
    }

    @ParameterizedTest @MethodSource("invalidos")
    void rechazaDatosInvalidosAntesDeConsultar(ConsultaDisponibilidadForm form) {
        assertThatThrownBy(() -> servicio.consultar(form)).isInstanceOfSatisfying(ConsultaDisponibilidadException.class,
            e -> assertThat(e.tipo()).isEqualTo(Tipo.DATOS_INVALIDOS));
        verifyNoInteractions(mesas, manager);
    }

    @Test void rechazaFormularioNulo() {
        assertThatThrownBy(() -> servicio.consultar(null)).isInstanceOf(ConsultaDisponibilidadException.class);
        verifyNoInteractions(mesas, manager);
    }

    @Test void reglaDelProcedimientoTieneMensajeControladoYSinCausaSql() {
        when(mesas.consultar(any())).thenThrow(new DataIntegrityViolationException("interno",
            new SQLException("detalle SQL simulado", "45000", 1644)));
        assertThatThrownBy(() -> servicio.consultar(formulario()))
            .isInstanceOfSatisfying(ConsultaDisponibilidadException.class, e -> {
                assertThat(e.tipo()).isEqualTo(Tipo.DATOS_INVALIDOS);
                assertThat(e.getMessage()).contains("anticipación").doesNotContain("SQL", "simulado");
                assertThat(e.getCause()).isNull();
            });
        verify(manager).rollback(any());
    }

    @Test void otraExcepcion1644NoSeConfundeConReglaDeConsulta() {
        when(mesas.consultar(any())).thenThrow(new DataIntegrityViolationException("interno", new SQLException("simulado", "HY000", 1644)));
        assertThatThrownBy(() -> servicio.consultar(formulario())).isInstanceOfSatisfying(ConsultaDisponibilidadException.class,
            e -> assertThat(e.tipo()).isEqualTo(Tipo.NO_DISPONIBLE));
    }

    @Test void conexionFallidaNoFiltraDetalleNiDeclaraConsultaVacia(CapturedOutput output) {
        when(mesas.consultar(any())).thenThrow(new DataAccessResourceFailureException("detalle sensible simulado"));
        assertThatThrownBy(() -> servicio.consultar(formulario())).isInstanceOfSatisfying(ConsultaDisponibilidadException.class,
            e -> { assertThat(e.tipo()).isEqualTo(Tipo.NO_DISPONIBLE); assertThat(e.getCause()).isNull(); });
        assertThat(output.getAll()).doesNotContain("detalle sensible simulado");
    }

    @Test void manejaAperturaFallidaDeTransaccion() {
        when(manager.getTransaction(any())).thenThrow(new CannotCreateTransactionException("simulado"));
        assertThatThrownBy(() -> servicio.consultar(formulario())).isInstanceOfSatisfying(ConsultaDisponibilidadException.class,
            e -> assertThat(e.tipo()).isEqualTo(Tipo.NO_DISPONIBLE));
        verifyNoInteractions(mesas);
    }

    @Test void noDevuelveResultadosSiFallaElCommit() {
        when(mesas.consultar(any())).thenReturn(List.of());
        doThrow(new TransactionSystemException("simulado")).when(manager).commit(any());
        assertThatThrownBy(() -> servicio.consultar(formulario())).isInstanceOfSatisfying(ConsultaDisponibilidadException.class,
            e -> assertThat(e.tipo()).isEqualTo(Tipo.NO_DISPONIBLE));
    }
}
