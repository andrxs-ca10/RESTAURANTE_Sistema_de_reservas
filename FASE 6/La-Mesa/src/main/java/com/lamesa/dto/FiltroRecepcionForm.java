package com.lamesa.dto;

import com.lamesa.model.EstadoReserva;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class FiltroRecepcionForm {
    @NotNull(message = "Selecciona una fecha válida.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;

    private EstadoReserva estado;

    @AssertTrue(message = "Selecciona una fecha compatible con el calendario del restaurante.")
    public boolean isFechaCompatible() {
        return fecha == null || (fecha.getYear() >= 1000 && fecha.getYear() <= 9999);
    }

    @AssertTrue(message = "El filtro admite reservas pendientes, confirmadas o canceladas.")
    public boolean isEstadoPermitido() {
        return estado == null || estado == EstadoReserva.PENDIENTE
            || estado == EstadoReserva.CONFIRMADA || estado == EstadoReserva.CANCELADA;
    }

    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public EstadoReserva getEstado() { return estado; }
    public void setEstado(EstadoReserva estado) { this.estado = estado; }
}
