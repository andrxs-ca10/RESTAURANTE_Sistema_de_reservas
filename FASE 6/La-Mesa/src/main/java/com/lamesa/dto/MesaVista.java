package com.lamesa.dto;

/** Proyección sin datos de clientes ni credenciales. El estado refleja el ENUM de MySQL. */
public record MesaVista(long idMesa, int numero, int capacidad, String ubicacion, String estado) {
}
