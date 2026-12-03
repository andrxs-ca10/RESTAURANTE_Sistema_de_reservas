package com.lamesa.exception;

public class DatoDuplicadoException extends RuntimeException {
    private final String campo;
    public DatoDuplicadoException(String campo) { super("Este "+campo+" ya está registrado");this.campo=campo; }
    public String campo() { return campo; }
}
