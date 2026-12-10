package com.lamesa.dto;

import com.lamesa.model.EstadoReserva;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Datos mínimos de ReservaResumen para el comprobante 08B del titular.
 * No incluye nombre, correo ni teléfono: el QR solo contiene el código de la reserva.
 */
public record ComprobanteReserva(long idReserva, String codigoUnico, int numeroMesa, LocalDate fecha,
                                 LocalTime horaInicio, LocalTime horaFin, int personas, EstadoReserva estado) {

    public static ComprobanteReserva de(ReservaResumen reserva) {
        return new ComprobanteReserva(reserva.idReserva(), reserva.codigoUnico(), reserva.numeroMesa(), reserva.fecha(),
            reserva.horaInicio(), reserva.horaFin(), reserva.personas(), reserva.estado());
    }
}
