package com.lamesa.exception;

import java.util.Objects;

/** Rechazo seguro de reserva; no afirma que toda regla sea un solapamiento. */
public class ReservaReglaException extends RuntimeException {
    public enum Tipo { REGLA_NEGOCIO, CONFLICTO_TEMPORAL }
    private final Tipo tipo;

    public ReservaReglaException(Tipo tipo) {
        super(mensaje(Objects.requireNonNull(tipo)));
        this.tipo = tipo;
    }

    public Tipo tipo() { return tipo; }

    private static String mensaje(Tipo tipo) {
        return tipo == Tipo.REGLA_NEGOCIO
            ? "No se pudo completar la reserva con los datos o la disponibilidad actuales. Revisa la fecha, el horario y la mesa."
            : "No se pudo completar la operación por un conflicto temporal. Revisa el estado de la reserva antes de intentarlo nuevamente.";
    }
}
