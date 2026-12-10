package com.lamesa.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;

/** La recepción solo elige la mesa destino; el resto de la reserva no se puede volver a enlazar. */
public class ReubicarReservaForm {
    @Positive(message = "Selecciona una mesa válida.")
    @Max(value = Integer.MAX_VALUE, message = "La mesa seleccionada no es válida.")
    private long idMesa;

    public long getIdMesa() { return idMesa; }
    public void setIdMesa(long idMesa) { this.idMesa = idMesa; }
}
