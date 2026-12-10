package com.lamesa.controller;

import com.lamesa.dto.CrearReservaForm;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.service.DisponibilidadService;
import com.lamesa.service.ReservaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.format.Formatter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.View;

@Controller
@Profile("mysql")
public class ReservaController {
    private final DisponibilidadService disponibilidad;
    private final ReservaService reservas;
    private final Clock reloj;

    public ReservaController(DisponibilidadService disponibilidad, ReservaService reservas, Clock reloj) {
        this.disponibilidad = disponibilidad;
        this.reservas = reservas;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    @InitBinder("reserva")
    void datosPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("idMesa", "fecha", "horaInicio", "horaFin", "personas");
        binder.addCustomFormatter(new Formatter<LocalTime>() {
            @Override public LocalTime parse(String texto, Locale locale) {
                return LocalTime.parse(texto, DateTimeFormatter.ISO_LOCAL_TIME);
            }
            @Override public String print(LocalTime hora, Locale locale) {
                return DateTimeFormatter.ISO_LOCAL_TIME.format(hora);
            }
        }, "horaInicio", "horaFin");
    }

    @ModelAttribute("fechaHoy")
    LocalDate fechaHoy() {
        return LocalDate.now(reloj);
    }

    @GetMapping("/cliente/reservas/nueva")
    public String nueva(@Valid @ModelAttribute("reserva") CrearReservaForm form,
                        BindingResult errores, Model modelo, HttpServletResponse respuesta) {
        cargarMesaSeleccionada(form, errores, modelo, respuesta);
        return "reservas/nueva";
    }

    @PostMapping("/cliente/reservas")
    public String crear(@Valid @ModelAttribute("reserva") CrearReservaForm form,
                        BindingResult errores, Model modelo, HttpServletResponse respuesta, HttpServletRequest solicitud) {
        if (errores.hasErrors()) {
            return "reservas/nueva";
        }
        if (form.getFecha().isBefore(fechaHoy())) {
            errores.rejectValue("fecha", "pasada", "Selecciona hoy o una fecha futura.");
            return "reservas/nueva";
        }

        var creada = reservas.crear(form);
        // Temporal hasta integrar B13: el detalle existente valida permiso e identidad del propietario.
        solicitud.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:/cliente/reservas/" + creada.idReserva() + "/detalle";
    }

    private void cargarMesaSeleccionada(CrearReservaForm form, BindingResult errores, Model modelo,
                                         HttpServletResponse respuesta) {
        if (errores.hasErrors()) return;
        try {
            var seleccionada = disponibilidad.consultar(form.aConsultaDisponibilidad()).stream()
                .filter(mesa -> mesa.idMesa() == form.getIdMesa())
                .findFirst();
            if (seleccionada.isPresent()) {
                modelo.addAttribute("mesaSeleccionada", seleccionada.get());
            } else {
                errores.rejectValue("idMesa", "noDisponible", "La mesa ya no aparece disponible para ese horario.");
            }
        } catch (ConsultaDisponibilidadException excepcion) {
            if (excepcion.tipo() == ConsultaDisponibilidadException.Tipo.NO_DISPONIBLE) {
                respuesta.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            }
            errores.reject("disponibilidad", excepcion.getMessage());
        }
    }
}
