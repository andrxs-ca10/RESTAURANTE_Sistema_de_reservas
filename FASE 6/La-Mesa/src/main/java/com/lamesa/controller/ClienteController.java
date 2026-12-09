package com.lamesa.controller;

import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.ConsultaReservaService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/** Pantallas 05 y 09 y detalle propio. El JSON GET /cliente/reservas/{id} sigue en PortalController. */
@Controller
@Profile("mysql")
public class ClienteController {
    private final ConsultaReservaService consultas;
    private final UsuarioRepository usuarios;

    public ClienteController(ConsultaReservaService consultas, UsuarioRepository usuarios) {
        this.consultas = consultas;
        this.usuarios = usuarios;
    }

    @GetMapping("/cliente")
    public String dashboard(@AuthenticationPrincipal UsuarioAutenticado usuario, Model modelo) {
        modelo.addAttribute("cuenta", usuarios.porId(usuario.id()).orElseThrow());
        modelo.addAttribute("proxima", consultas.proximaPropia().orElse(null));
        return "cliente/dashboard";
    }

    @GetMapping("/cliente/reservas")
    public String historial(Model modelo) {
        modelo.addAttribute("reservas", consultas.historialPropio());
        return "cliente/historial";
    }

    @GetMapping("/cliente/reservas/{id}/detalle")
    public String detalle(@PathVariable long id, Model modelo) {
        // Ajena o inexistente responden igual: 404 sin confirmar la existencia de reservas de otros clientes.
        modelo.addAttribute("reserva", consultas.detallePropio(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "cliente/detalle";
    }
}
