package com.lamesa.controller;

import com.lamesa.dto.ConsultaDisponibilidadForm;
import com.lamesa.dto.FiltroRecepcionForm;
import com.lamesa.dto.ReubicarReservaForm;
import com.lamesa.exception.ConsultaDisponibilidadException;
import com.lamesa.model.EstadoReserva;
import com.lamesa.service.DisponibilidadService;
import com.lamesa.service.RecepcionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.View;

@Controller
@Profile("mysql")
public class RecepcionController {
    private static final List<EstadoReserva> ESTADOS_FILTRO = List.of(
        EstadoReserva.PENDIENTE, EstadoReserva.CONFIRMADA, EstadoReserva.CANCELADA);

    private final RecepcionService recepcion;
    private final DisponibilidadService disponibilidad;
    private final Clock reloj;

    public RecepcionController(RecepcionService recepcion, DisponibilidadService disponibilidad, Clock reloj) {
        this.recepcion = recepcion;
        this.disponibilidad = disponibilidad;
        this.reloj = reloj.withZone(ZoneId.of("America/Bogota"));
    }

    @InitBinder("filtro")
    void camposFiltro(WebDataBinder binder) {
        binder.setAllowedFields("fecha", "estado");
    }

    @InitBinder("reubicacion")
    void camposReubicacion(WebDataBinder binder) {
        binder.setAllowedFields("idMesa");
    }

    @ModelAttribute("filtro")
    FiltroRecepcionForm filtroInicial() {
        var filtro = new FiltroRecepcionForm();
        filtro.setFecha(LocalDate.now(reloj));
        return filtro;
    }

    @ModelAttribute("estadosFiltro")
    List<EstadoReserva> estadosFiltro() {
        return ESTADOS_FILTRO;
    }

    @GetMapping({"/recepcion", "/recepcion/reservas"})
    public String panel(@Valid @ModelAttribute("filtro") FiltroRecepcionForm filtro,
                        BindingResult errores, Model modelo, Authentication usuario) {
        modelo.addAttribute("puedeGestionar", tienePermisoGestion(usuario));
        if (errores.hasErrors()) {
            modelo.addAttribute("reservas", List.of());
            modelo.addAttribute("totalReservas", 0L);
            modelo.addAttribute("pendientes", 0L);
            modelo.addAttribute("confirmadas", 0L);
            modelo.addAttribute("canceladas", 0L);
            return "recepcion/panel";
        }

        var conteos = recepcion.contarEstados(filtro.getFecha());
        modelo.addAttribute("totalReservas", conteos.values().stream().mapToLong(Long::longValue).sum());
        modelo.addAttribute("pendientes", conteos.getOrDefault(EstadoReserva.PENDIENTE, 0L));
        modelo.addAttribute("confirmadas", conteos.getOrDefault(EstadoReserva.CONFIRMADA, 0L));
        modelo.addAttribute("canceladas", conteos.getOrDefault(EstadoReserva.CANCELADA, 0L));
        modelo.addAttribute("reservas", recepcion.listar(filtro));
        return "recepcion/panel";
    }

    @GetMapping("/recepcion/reservas/{id}/detalle")
    public String detalle(@PathVariable long id, Model modelo, HttpServletResponse respuesta,
                          Authentication usuario) {
        var reserva = recepcion.detalle(id);
        if (reserva.isEmpty()) {
            respuesta.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return "error/404";
        }
        var formulario = new ReubicarReservaForm();
        return cargarDetalle(reserva.get().idReserva(), formulario, null, modelo, respuesta, usuario);
    }

    @PostMapping("/recepcion/reservas/{id}/confirmar")
    public String confirmar(@PathVariable long id,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                            RedirectAttributes redireccion, HttpServletRequest solicitud) {
        recepcion.confirmar(id);
        redireccion.addFlashAttribute("exitoAccion", "La reserva quedó confirmada.");
        redireccion.addAttribute("fecha", (fecha == null ? fechaHoy() : fecha).toString());
        solicitud.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
        return "redirect:/recepcion/reservas";
    }

    @PostMapping("/recepcion/reservas/{id}/reubicar")
    public String reubicar(@PathVariable long id,
                           @Valid @ModelAttribute("reubicacion") ReubicarReservaForm formulario,
                           BindingResult errores, Model modelo, HttpServletResponse respuesta,
                           Authentication usuario, HttpServletRequest solicitud) {
        if (!errores.hasErrors()) {
            recepcion.reubicar(id, formulario);
            solicitud.setAttribute(View.RESPONSE_STATUS_ATTRIBUTE, HttpStatus.SEE_OTHER);
            return "redirect:/recepcion/reservas/" + id + "/detalle?reubicada";
        }
        return cargarDetalle(id, formulario, errores, modelo, respuesta, usuario);
    }

    private String cargarDetalle(long id, ReubicarReservaForm formulario, BindingResult errores,
                                 Model modelo, HttpServletResponse respuesta, Authentication usuario) {
        var reserva = recepcion.detalle(id);
        if (reserva.isEmpty()) {
            respuesta.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return "error/404";
        }
        var fila = reserva.get();
        modelo.addAttribute("reserva", fila);
        modelo.addAttribute("reubicacion", formulario);
        modelo.addAttribute("puedeGestionar", tienePermisoGestion(usuario));
        modelo.addAttribute("reubicada", false);
        if (errores != null && errores.hasErrors()) modelo.addAttribute("org.springframework.validation.BindingResult.reubicacion", errores);

        boolean consultarAlternativas = tienePermisoGestion(usuario) && usuario.getAuthorities().stream()
            .anyMatch(a -> "CONSULTAR_DISPONIBILIDAD".equals(a.getAuthority()));
        if (consultarAlternativas && (fila.estado() == EstadoReserva.PENDIENTE || fila.estado() == EstadoReserva.CONFIRMADA)) {
            var consulta = new ConsultaDisponibilidadForm();
            consulta.setFecha(fila.fecha());
            consulta.setHoraInicio(fila.horaInicio());
            consulta.setHoraFin(fila.horaFin());
            consulta.setPersonas(fila.personas());
            try {
                modelo.addAttribute("mesasDisponibles", disponibilidad.consultar(consulta).stream()
                    .filter(mesa -> mesa.idMesa() != fila.idMesa()).toList());
            } catch (ConsultaDisponibilidadException excepcion) {
                modelo.addAttribute("mesasDisponibles", List.of());
                modelo.addAttribute("errorDisponibilidad", "No se pudieron consultar mesas alternativas en este momento.");
                if (excepcion.tipo() == ConsultaDisponibilidadException.Tipo.NO_DISPONIBLE) {
                    respuesta.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                }
            }
        } else {
            modelo.addAttribute("mesasDisponibles", List.of());
            if (tienePermisoGestion(usuario) && !consultarAlternativas) {
                modelo.addAttribute("errorDisponibilidad", "Tu cuenta no tiene permiso para consultar mesas alternativas.");
            }
        }
        return "recepcion/detalle";
    }

    private boolean tienePermisoGestion(Authentication usuario) {
        return usuario != null && usuario.getAuthorities().stream()
            .anyMatch(autoridad -> "GESTIONAR_RESERVAS_TODAS".equals(autoridad.getAuthority()));
    }

    private LocalDate fechaHoy() {
        return LocalDate.now(reloj);
    }
}
