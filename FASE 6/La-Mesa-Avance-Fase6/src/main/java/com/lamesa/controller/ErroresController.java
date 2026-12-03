package com.lamesa.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.*;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller @Profile("mysql")
public class ErroresController implements ErrorController {
    @RequestMapping("/error/403") @ResponseStatus(org.springframework.http.HttpStatus.FORBIDDEN)
    String prohibido(){return "error/403";}
    @RequestMapping("/error") String error(HttpServletRequest req,HttpServletResponse res,Model m) {
        Object valor=req.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);int codigo=valor instanceof Integer n?n:500;
        res.setStatus(codigo);m.addAttribute("codigo",codigo);
        return codigo==403?"error/403":codigo==404?"error/404":"error/general";
    }
}
