package com.lamesa.service;

import com.lamesa.exception.ReservaInfraestructuraException;
import com.lamesa.exception.ReservaReglaException;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
class TraductorErroresReservaTest {
    final TraductorErroresReserva traductor = new TraductorErroresReserva();

    @ParameterizedTest @ValueSource(strings = {"capacidad", "horario", "solapamiento"})
    void reglasDistintasNoSeAfirmanComoMesaOcupada(String detalle) {
        var original = new DataIntegrityViolationException("operacion", new SQLException(detalle, "45000", 1644));
        var error = traductor.traducir(original);
        assertThat(error).isInstanceOfSatisfying(ReservaReglaException.class,
            e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.REGLA_NEGOCIO));
        assertThat(error).hasNoCause();
        assertThat(error.getMessage()).contains("datos o la disponibilidad").doesNotContain("ocupada", "SQLSTATE", detalle + " (SQL)");
    }

    @ParameterizedTest @CsvSource({"1213,40001", "1205,HY000", "0,40001"})
    void conflictosTransitoriosSeTraducenSinPrometerReintento(int codigo, String estado) {
        var error = traductor.traducir(new DataAccessResourceFailureException("operacion", new SQLException("interno", estado, codigo)));
        assertThat(error).isInstanceOfSatisfying(ReservaReglaException.class,
            e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.CONFLICTO_TEMPORAL));
        assertThat(error).hasNoCause();
        assertThat(error.getMessage()).contains("Revisa el estado").doesNotContain("interno");
    }

    @ParameterizedTest @CsvSource({"1062,23000", "3819,HY000", "1452,23000", "1045,28000", "0,08006", "1644,HY000", "0,45000"})
    void codigosSinContextoFiableNoSeDisfrazanDeSolapamiento(int codigo, String estado) {
        var error = traductor.traducir(new DataIntegrityViolationException("operacion", new SQLException("detalle reservado", estado, codigo)));
        assertThat(error).isInstanceOf(ReservaInfraestructuraException.class).hasNoCause();
        assertThat(error.getMessage()).doesNotContain("detalle reservado", "SQL", "ocupada");
    }

    @Test void perdidaDeConexionNoFiltraDetalleEnExcepcionNiLog(CapturedOutput output) {
        var error = traductor.traducir(new DataAccessResourceFailureException("detalle reservado simulado"));
        assertThat(error).isInstanceOf(ReservaInfraestructuraException.class).hasNoCause();
        assertThat(error.getMessage()).doesNotContain("detalle reservado simulado");
        assertThat(output.getAll()).doesNotContain("detalle reservado simulado");
    }

    @Test void reconoceBloqueoTipadoSinCausaSql() {
        assertThat(traductor.traducir(new CannotAcquireLockException("simulado")))
            .isInstanceOfSatisfying(ReservaReglaException.class,
                e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.CONFLICTO_TEMPORAL));
    }

    @Test void clasificacionNoLeeNiAnalizaElMensajeDelProveedor() {
        var sql = spy(new SQLException("texto reservado", "45000", 1644));
        traductor.traducir(new DataIntegrityViolationException("operacion", sql));
        verify(sql, never()).getMessage();
    }

    @Test void rechazaErrorNuloComoDefectoDeProgramacion() {
        assertThatNullPointerException().isThrownBy(() -> traductor.traducir(null));
    }
}
