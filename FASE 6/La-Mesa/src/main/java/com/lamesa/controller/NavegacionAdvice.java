package com.lamesa.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Solo visibilidad de enlaces; la autorización continúa en filtros y servicios. */
@ControllerAdvice
@Profile("mysql")
public class NavegacionAdvice {
    @ModelAttribute("rutaVista")
    public String ruta(HttpServletRequest solicitud) {
        return solicitud.getRequestURI().substring(solicitud.getContextPath().length());
    }

    @ModelAttribute("accesosVista")
    public Set<String> accesos(Authentication usuario) {
        return usuario == null ? Set.of() : usuario.getAuthorities().stream()
            .map(a -> a.getAuthority()).collect(Collectors.toUnmodifiableSet());
    }
}
