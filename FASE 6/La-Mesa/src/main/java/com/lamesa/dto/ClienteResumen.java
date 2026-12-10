package com.lamesa.dto;

/** Proyección mínima de un cliente para recepción; nunca contiene contrasena_hash. */
public record ClienteResumen(long idCliente, String nombre, String telefono, String correo, String estado) {
}
