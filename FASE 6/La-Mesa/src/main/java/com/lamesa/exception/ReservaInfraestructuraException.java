package com.lamesa.exception;

/** Infraestructura o error SQL sin clasificación fiable; no conserva detalles privados. */
public class ReservaInfraestructuraException extends RuntimeException {
    public ReservaInfraestructuraException() {
        super("No se pudo completar la operación. Verifica el estado de la reserva antes de volver a intentarlo cuando el servicio esté disponible.");
    }
}
