package com.lamesa.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import static org.assertj.core.api.Assertions.*;

/** Unidad del advice/modelo: no crea controladores ficticios ni acredita pruebas HTTP. */
class ReservaErroresAdviceTest {
    @Test void conflictoTieneModeloYMensajeControlados() throws Exception {
        var modelo = new ExtendedModelMap();var error = new ReservaReglaException(ReservaReglaException.Tipo.REGLA_NEGOCIO);
        assertThat(new ReservaErroresAdvice().conflicto(error, modelo)).isEqualTo("error/reserva");
        assertThat(modelo).containsEntry("codigo", 409).containsEntry("mensajeReserva", error.getMessage());
        assertThat(ReservaErroresAdvice.class.getMethod("conflicto", ReservaReglaException.class, Model.class)
            .getAnnotation(ResponseStatus.class).value()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test void infraestructuraNoSePresentaComoReservaRechazadaPorElUsuario() throws Exception {
        var modelo = new ExtendedModelMap();var error = new ReservaInfraestructuraException();
        assertThat(new ReservaErroresAdvice().infraestructura(error, modelo)).isEqualTo("error/reserva");
        assertThat(modelo).containsEntry("codigo", 503).containsEntry("mensajeReserva", error.getMessage());
        assertThat(ReservaErroresAdvice.class.getMethod("infraestructura", ReservaInfraestructuraException.class, Model.class)
            .getAnnotation(ResponseStatus.class).value()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test void recursoAjenoOInexistenteNoRevelaIdentidad() throws Exception {
        var modelo = new ExtendedModelMap();var error = new RecursoNoEncontradoException();
        assertThat(new ReservaErroresAdvice().noEncontrado(error, modelo)).isEqualTo("error/reserva");
        assertThat(modelo).containsEntry("codigo", 404).containsEntry("mensajeReserva", "La reserva solicitada no está disponible.");
        assertThat(ReservaErroresAdvice.class.getMethod("noEncontrado", RecursoNoEncontradoException.class, Model.class)
            .getAnnotation(ResponseStatus.class).value()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test void soloManejaTiposPropiosYLaVistaExiste() {
        assertThat(ReservaErroresAdviceTest.class.getResource("/templates/error/reserva.html")).isNotNull();
        for (var method : ReservaErroresAdvice.class.getDeclaredMethods()) {
            var handler = method.getAnnotation(ExceptionHandler.class);
            if (handler != null) for (var tipo : handler.value())
                assertThat(tipo).isIn(ReservaReglaException.class, ReservaInfraestructuraException.class, RecursoNoEncontradoException.class);
        }
    }
}
