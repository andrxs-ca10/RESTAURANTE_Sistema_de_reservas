package com.lamesa.dto;

import com.lamesa.model.EstadoReserva;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Proyección de lectura de una reserva propia para el dashboard, el historial y el detalle del cliente.
 * Contiene solo datos de la reserva (subconjunto de ReservaResumen); nunca datos de contacto ni de otro cliente.
 * El estado usa EstadoReserva, compartido con ReservaResumen (B03).
 */
public record HistorialReservaItem(long idReserva, String codigoUnico, int numeroMesa, LocalDate fecha,
                                   LocalTime horaInicio, LocalTime horaFin, int personas, EstadoReserva estado,
                                   LocalDateTime fechaCreacion) {
}
