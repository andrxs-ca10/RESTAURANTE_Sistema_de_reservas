package com.lamesa.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Datos que el cliente puede cambiar de su reserva (B11). El idReserva llega por la ruta; nunca se reciben
 * idCliente, codigo_unico ni estado.
 */
public class ModificarReservaForm {
    @Positive(message = "Selecciona una mesa válida.")
    @Max(value = Integer.MAX_VALUE, message = "La mesa seleccionada no es válida.")
    private long idMesa;

    @NotNull(message = "Selecciona una fecha válida.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fecha;

    @NotNull(message = "Indica la hora de inicio.")
    private LocalTime horaInicio;

    @NotNull(message = "Indica la hora de fin.")
    private LocalTime horaFin;

    @Positive(message = "Indica al menos una persona.")
    @Max(value = Integer.MAX_VALUE, message = "El número de personas no es válido.")
    private int personas;

    @AssertTrue(message = "La hora de fin debe ser posterior a la de inicio, en el mismo día.")
    public boolean isIntervaloValido() {
        return horaInicio == null || horaFin == null || horaFin.isAfter(horaInicio);
    }

    @AssertTrue(message = "Indica las horas completas, sin fracciones de segundo.")
    public boolean isSegundosCompletos() {
        return (horaInicio == null || horaInicio.getNano() == 0) && (horaFin == null || horaFin.getNano() == 0);
    }

    @AssertTrue(message = "Selecciona una fecha compatible con el calendario del restaurante.")
    public boolean isFechaCompatible() {
        return fecha == null || (fecha.getYear() >= 1000 && fecha.getYear() <= 9999);
    }

    public ConsultaDisponibilidadForm aConsultaDisponibilidad() {
        var consulta = new ConsultaDisponibilidadForm();
        consulta.setFecha(fecha);
        consulta.setHoraInicio(horaInicio);
        consulta.setHoraFin(horaFin);
        consulta.setPersonas(personas);
        return consulta;
    }

    public static ModificarReservaForm de(ReservaResumen reserva) {
        var form = new ModificarReservaForm();
        form.setIdMesa(reserva.idMesa());
        form.setFecha(reserva.fecha());
        form.setHoraInicio(reserva.horaInicio());
        form.setHoraFin(reserva.horaFin());
        form.setPersonas(reserva.personas());
        return form;
    }

    public long getIdMesa() { return idMesa; }
    public void setIdMesa(long idMesa) { this.idMesa = idMesa; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public LocalTime getHoraInicio() { return horaInicio; }
    public void setHoraInicio(LocalTime horaInicio) { this.horaInicio = horaInicio; }
    public LocalTime getHoraFin() { return horaFin; }
    public void setHoraFin(LocalTime horaFin) { this.horaFin = horaFin; }
    public int getPersonas() { return personas; }
    public void setPersonas(int personas) { this.personas = personas; }
}
