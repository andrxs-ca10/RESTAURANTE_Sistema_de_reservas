package com.lamesa.controller;

import com.lamesa.dto.MesaDisponible;
import com.lamesa.dto.ModificarReservaForm;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.service.DisponibilidadService;
import com.lamesa.service.GestionReservaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.format.Formatter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.SmartValidator;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.View;

/** Pantallas 10/10B y cancelación propia (B11). Las escrituras usan PRG 303 y CSRF del filtro existente. */
@Controller
@Profile("mysql")
public class GestionReservaController {
    private final GestionReservaService gestion;
    private final DisponibilidadService disponibilidad;
    private final SmartValidator validador;
    private final Clock reloj;

    public GestionReservaController(GestionReservaService gestion, DisponibilidadService disponibilidad,
                                    SmartValidator validador, Clock reloj) {
        this.gestion = gestion;
        this.disponibilidad = disponibilidad;
        this.validador = validador;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    @InitBinder("modificacion")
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
    LocalDate fechaHoy() { return LocalDate.now(reloj); }

    @ModelAttribute("puedeConsultarDisponibilidad")
    boolean puedeConsultarDisponibilidad(Authentication usuario) {
        return usuario != null && usuario.getAuthorities().stream()
            .anyMatch(a -> "CONSULTAR_DISPONIBILIDAD".equals(a.getAuthority()));
    }

    /** Sin parámetros muestra los datos actuales; con ellos consulta mesas para los nuevos criterios. */
    @GetMapping("/cliente/reservas/{id}/editar")
    public String editar(@PathVariable long id, @ModelAttribute("modificacion") ModificarReservaForm form,
                         BindingResult errores, Model modelo, HttpServletRequest solicitud, HttpServletResponse respuesta) {
        ReservaResumen reserva = gestion.editablePropia(id);
        if (solicitud.getParameter("fecha") == null) {
            // Se copia sobre el objeto enlazado para conservar su BindingResult.
            var actual = ModificarReservaForm.de(reserva);
            form.setIdMesa(actual.getIdMesa());
            form.setFecha(actual.getFecha());
            form.setHoraInicio(actual.getHoraInicio());
            form.setHoraFin(actual.getHoraFin());
            form.setPersonas(actual.getPersonas());
        } else {
            if (form.getIdMesa() <= 0) form.setIdMesa(reserva.idMesa());
            validador.validate(form, errores);
        }
        return pantalla(reserva, form, errores, modelo, respuesta);
    }

    @PostMapping("/cliente/reservas/{id}/modificar")
    public String modificar(@PathVariable long id, @Valid @ModelAttribute("modificacion") ModificarReservaForm form,
                            BindingResult errores, Model modelo, HttpServletRequest solicitud, HttpServletResponse respuesta) {
        if (!errores.hasErrors() && form.getFecha().isBefore(fechaHoy())) {
            errores.rejectValue("fecha", "pasada", "Selecciona hoy o una fecha futura.");
        }
        if (errores.hasErrors()) {
            return pantalla(gestion.editablePropia(id), form, errores, modelo, respuesta);
        }
        gestion.modificarPropia(id, form);
        solicitud.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:/cliente/reservas/" + id + "/detalle?modificada";
    }

    @PostMapping("/cliente/reservas/{id}/cancelar")
    public String cancelar(@PathVariable long id, HttpServletRequest solicitud) {
        gestion.cancelarPropia(id);
        solicitud.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:/cliente/reservas/" + id + "/detalle?cancelada";
    }

    private String pantalla(ReservaResumen reserva, ModificarReservaForm form, BindingResult errores, Model modelo,
                            HttpServletResponse respuesta) {
        List<MesaDisponible> mesas = List.of();
        if (!errores.hasErrors() && Boolean.TRUE.equals(modelo.getAttribute("puedeConsultarDisponibilidad"))) {
            try {
                // Orientativo: la mesa actual se ofrece aparte; MySQL revalida al guardar.
                mesas = disponibilidad.consultar(form.aConsultaDisponibilidad()).stream()
                    .filter(m -> m.idMesa() != reserva.idMesa()).toList();
            } catch (ConsultaDisponibilidadException excepcion) {
                if (excepcion.tipo() == ConsultaDisponibilidadException.Tipo.NO_DISPONIBLE) {
                    respuesta.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                }
                if (excepcion.campo() == null) errores.reject("disponibilidad", excepcion.getMessage());
                else errores.rejectValue(excepcion.campo(), "disponibilidad", excepcion.getMessage());
            }
        }
        if (!Boolean.TRUE.equals(modelo.getAttribute("puedeConsultarDisponibilidad"))) {
            modelo.addAttribute("avisoDisponibilidad", "Tu cuenta no tiene permiso para consultar mesas alternativas. Puedes revisar los datos y conservar la mesa actual; al guardar se vuelven a validar las reglas.");
        }
        modelo.addAttribute("reserva", reserva);
        modelo.addAttribute("mesas", mesas);
        return "cliente/editar-reserva";
    }
}
