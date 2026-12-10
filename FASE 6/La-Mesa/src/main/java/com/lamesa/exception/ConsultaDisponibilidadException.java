package com.lamesa.exception;

/** Mensajes controlados del caso de consulta; no conserva causas SQL ni datos de conexión. */
public class ConsultaDisponibilidadException extends RuntimeException {
    public enum Tipo { DATOS_INVALIDOS, NO_DISPONIBLE }
    private final Tipo tipo;
    private final String campo;

    public ConsultaDisponibilidadException(Tipo tipo, String campo, String mensaje) {
        super(mensaje);
        this.tipo = tipo;
        this.campo = campo;
    }

    public Tipo tipo() { return tipo; }
    public String campo() { return campo; }
}
