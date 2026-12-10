package com.lamesa.controller;

import com.lamesa.service.NotificacionReservaService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Bandeja 05B del titular (B12); solo lectura, sin estados de leído/no leído inexistentes en el esquema. */
@Controller
@Profile("mysql")
public class NotificacionController {
    private final NotificacionReservaService notificaciones;

    public NotificacionController(NotificacionReservaService notificaciones) {
        this.notificaciones = notificaciones;
    }

    @GetMapping("/cliente/notificaciones")
    public String bandeja(Model modelo) {
        modelo.addAttribute("notificaciones", notificaciones.listarPropias());
        return "cliente/notificaciones";
    }
}
