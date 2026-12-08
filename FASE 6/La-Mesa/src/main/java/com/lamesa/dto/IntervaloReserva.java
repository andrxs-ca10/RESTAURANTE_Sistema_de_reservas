package com.lamesa.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/** Intervalo del mismo día [inicio, fin); las reglas de servicio se validan en MySQL. */
public record IntervaloReserva(LocalDate fecha, LocalTime horaInicio, LocalTime horaFin, int personas) {
    public IntervaloReserva {
        Objects.requireNonNull(fecha, "Falta fecha");
        Objects.requireNonNull(horaInicio, "Falta hora de inicio");
        Objects.requireNonNull(horaFin, "Falta hora de fin");
        if (personas <= 0 || !horaFin.isAfter(horaInicio)
                || horaInicio.getNano() != 0 || horaFin.getNano() != 0
                || fecha.getYear() < 1000 || fecha.getYear() > 9999) {
            throw new IllegalArgumentException("Intervalo de reserva inválido");
        }
    }
}
