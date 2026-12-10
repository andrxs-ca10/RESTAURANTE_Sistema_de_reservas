package com.lamesa.dto;

import com.lamesa.model.EstadoReserva;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Proyección de operación para personal de recepción; no incluye correo, hash ni identidad de sesión. */
public record ReservaRecepcionItem(
    long idReserva,
    long idMesa,
    String codigoUnico,
    int numeroMesa,
    String ubicacion,
    String nombreCliente,
    String telefonoCliente,
    LocalDate fecha,
    LocalTime horaInicio,
    LocalTime horaFin,
    int personas,
    EstadoReserva estado,
    LocalDateTime fechaCreacion
) { }
