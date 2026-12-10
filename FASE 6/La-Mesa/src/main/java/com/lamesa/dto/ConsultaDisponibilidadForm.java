package com.lamesa.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.format.annotation.DateTimeFormat;

public class ConsultaDisponibilidadForm {
    @NotNull(message = "Selecciona una fecha válida.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;
    @NotNull(message = "Indica la hora de inicio.")
    private LocalTime horaInicio;
    @NotNull(message = "Indica la hora de fin.")
    private LocalTime horaFin;
    @Positive(message = "Indica al menos una persona.")
    private int personas;

    @AssertTrue(message = "La hora de fin debe ser posterior a la de inicio, en el mismo día.")
    public boolean isIntervaloValido() {
        return horaInicio == null || horaFin == null || horaFin.isAfter(horaInicio);
    }

    @AssertTrue(message = "Usa horas y segundos completos, sin fracciones.")
    public boolean isSegundosCompletos() {
        return (horaInicio == null || horaInicio.getNano() == 0)
            && (horaFin == null || horaFin.getNano() == 0);
    }

    @AssertTrue(message = "Selecciona una fecha compatible con el calendario del restaurante.")
    public boolean isFechaCompatible() {
        // Dominio técnico DATE de MySQL, no horizonte máximo de reservas.
        return fecha == null || (fecha.getYear() >= 1000 && fecha.getYear() <= 9999);
    }

    public IntervaloReserva aIntervalo() { return new IntervaloReserva(fecha, horaInicio, horaFin, personas); }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }
    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }
    public int getPersonas() { return personas; }
    public void setPersonas(int personas) { this.personas = personas; }
}
