package com.lamesa.dto;

/** Proyección mínima compartida con resultados y creación; no contiene datos del cliente. */
public record MesaDisponible(long idMesa, int numero, int capacidad, String ubicacion) {
}
