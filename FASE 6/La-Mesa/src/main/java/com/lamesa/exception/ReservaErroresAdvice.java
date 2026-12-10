package com.lamesa.exception;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Maneja solo excepciones de reserva propias; no modifica el handler general del IAM. */
@ControllerAdvice
@Profile("mysql")
public class ReservaErroresAdvice {
    @ExceptionHandler(ReservaReglaException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflicto(ReservaReglaException error, Model modelo) {
        return respuesta(409, error.getMessage(), modelo);
    }

    @ExceptionHandler(ReservaInfraestructuraException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public String infraestructura(ReservaInfraestructuraException error, Model modelo) {
        return respuesta(503, error.getMessage(), modelo);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String noEncontrado(RecursoNoEncontradoException error, Model modelo) {
        return respuesta(404, error.getMessage(), modelo);
    }

    private String respuesta(int codigo, String mensaje, Model modelo) {
        modelo.addAttribute("codigo", codigo);
        modelo.addAttribute("mensajeReserva", mensaje);
        return "error/reserva";
    }
}
