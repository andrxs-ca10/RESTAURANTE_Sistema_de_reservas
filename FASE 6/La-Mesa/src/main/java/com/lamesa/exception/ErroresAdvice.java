package com.lamesa.exception;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@ControllerAdvice @Profile("mysql")
public class ErroresAdvice {
    @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    String datos(Model m){m.addAttribute("codigo",400);return "error/general";}
    @ExceptionHandler(org.springframework.dao.DataAccessException.class) @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    String datosNoDisponibles(Model m){m.addAttribute("codigo",503);return "error/general";}
}
