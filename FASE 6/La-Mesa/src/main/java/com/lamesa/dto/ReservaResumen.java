package com.lamesa.dto;

import com.lamesa.model.EstadoReserva;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Proyección mínima de una reserva persistida; no contiene datos de autenticación. */
public record ReservaResumen(
    long idReserva,
    String codigoUnico,
    long idMesa,
    int numeroMesa,
    LocalDate fecha,
    LocalTime horaInicio,
    LocalTime horaFin,
    int personas,
    EstadoReserva estado,
    LocalDateTime fechaCreacion
) { }
