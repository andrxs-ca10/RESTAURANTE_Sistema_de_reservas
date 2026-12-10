package com.lamesa.exception;

/** No distingue entre recurso inexistente y recurso ajeno. La consulta corresponde a su propietario. */
public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException() {
        super("La reserva solicitada no está disponible.");
    }
}
