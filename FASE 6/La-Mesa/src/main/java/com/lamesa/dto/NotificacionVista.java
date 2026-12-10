package com.lamesa.dto;

import com.lamesa.model.EstadoEnvio;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Fila de la bandeja 05B del titular; sin correo, teléfono ni datos de entrega técnica. */
public record NotificacionVista(long idNotificacion, long idReserva, String codigoReserva, LocalDate fechaReserva,
                                LocalTime horaInicio, String tipo, String mensaje, LocalDateTime fechaEnvio,
                                EstadoEnvio estadoEnvio) {
}
