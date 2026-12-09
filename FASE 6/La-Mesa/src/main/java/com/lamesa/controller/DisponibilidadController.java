package com.lamesa.controller;

import com.lamesa.dto.ConsultaDisponibilidadForm;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.service.DisponibilidadService;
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
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
@Profile("mysql")
public class DisponibilidadController {
    private final DisponibilidadService disponibilidad;
    private final Clock reloj;

    public DisponibilidadController(DisponibilidadService disponibilidad, Clock reloj) {
        this.disponibilidad = disponibilidad;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    @InitBinder("consulta")
    void datosPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("fecha", "horaInicio", "horaFin", "personas");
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
    LocalDate fechaHoy() { return LocalDate.now(reloj); }

    @GetMapping("/disponibilidad")
    public String formulario(Model modelo) {
        var form = new ConsultaDisponibilidadForm();
        form.setFecha(fechaHoy());
        form.setPersonas(1);
        modelo.addAttribute("consulta", form);
        return "disponibilidad/formulario";
    }

    @GetMapping("/disponibilidad/resultados")
    public String consultar(@Valid @ModelAttribute("consulta") ConsultaDisponibilidadForm form,
                            BindingResult errores, Model modelo, Authentication usuario,
                            HttpServletResponse respuesta) {
        if (errores.hasErrors()) return "disponibilidad/formulario";
        try {
            var mesas = disponibilidad.consultar(form);
            modelo.addAttribute("mesas", mesas);
            modelo.addAttribute("criterios", form.aIntervalo());
            modelo.addAttribute("consultaRealizada", true);
            modelo.addAttribute("sinResultados", mesas.isEmpty());
            var permisos = usuario.getAuthorities().stream().map(a -> a.getAuthority()).toList();
            modelo.addAttribute("puedeReservar", permisos.contains("ROLE_CLIENTE")
                && permisos.contains("GESTIONAR_RESERVAS_PROPIAS"));
            // B02: consulta completada → pantallas 07/07B; errores y 503 siguen en el formulario 06.
            return "disponibilidad/resultados";
        } catch (ConsultaDisponibilidadException exception) {
            if (exception.campo() == null) errores.reject("disponibilidad", exception.getMessage());
            else errores.rejectValue(exception.campo(), "disponibilidad", exception.getMessage());
            if (exception.tipo() == ConsultaDisponibilidadException.Tipo.NO_DISPONIBLE) respuesta.setStatus(503);
        }
        return "disponibilidad/formulario";
    }
}
