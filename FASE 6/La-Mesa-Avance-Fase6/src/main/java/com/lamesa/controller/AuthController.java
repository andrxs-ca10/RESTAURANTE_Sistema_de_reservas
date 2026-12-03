package com.lamesa.controller;

import com.lamesa.dto.*;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller @Profile("mysql")
public class AuthController {
    private final AuthService auth;private final RecuperacionService recuperacion;
    public AuthController(AuthService auth,RecuperacionService recuperacion){this.auth=auth;this.recuperacion=recuperacion;}
    @InitBinder void campos(org.springframework.web.bind.WebDataBinder b){b.setAllowedFields("nombre","telefono","correo","contrasena","confirmacion");}
    @GetMapping("/") String inicio(){return "public/inicio";}
    @GetMapping("/login") String login(){return "auth/login";}
    @GetMapping("/registro") String registro(Model m){m.addAttribute("form",new RegistroForm());return "auth/registro";}
    @PostMapping("/registro") String registrar(@Valid @ModelAttribute("form") RegistroForm f,BindingResult errores) {
        if(errores.hasErrors())return "auth/registro";
        try {auth.registrar(f);return "redirect:/login?registro";}
        catch(DatoDuplicadoException e){errores.rejectValue(e.campo(),"duplicado",e.getMessage());return "auth/registro";}
    }
    @GetMapping("/recuperar") String solicitar(){return "auth/recuperar";}
    @PostMapping("/recuperar") String enviar(@RequestParam(defaultValue="") String correo,HttpServletRequest request,Model m) {
        if(correo.length()>120 || !correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")){m.addAttribute("error","Ingresa un correo válido");return "auth/recuperar";}
        var s=request.getSession();s.removeAttribute("concesion");s.removeAttribute("recuperacionLista");
        s.setAttribute("recuperacionId",recuperacion.solicitar(correo,request.getRemoteAddr()));
        return "redirect:/recuperar/codigo";
    }
    @GetMapping("/recuperar/codigo") String codigo(HttpSession s){return s.getAttribute("recuperacionId")==null?"redirect:/recuperar":"auth/codigo";}
    @PostMapping("/recuperar/codigo") String verificar(@RequestParam(defaultValue="") String codigo,HttpSession s,Model m) {
        var concesion=recuperacion.verificar((String)s.getAttribute("recuperacionId"),codigo);
        if(concesion.isEmpty()){m.addAttribute("error","Código incorrecto, vencido o sin intentos disponibles. Solicita uno nuevo.");return "auth/codigo";}
        s.setAttribute("concesion",concesion.get());return "redirect:/recuperar/nueva";
    }
    @GetMapping("/recuperar/nueva") String nueva(HttpSession s,Model m){
        if(s.getAttribute("concesion")==null)return "redirect:/recuperar";
        m.addAttribute("form",new ClaveForm());return "auth/nueva";
    }
    @PostMapping("/recuperar/nueva") String completar(@Valid @ModelAttribute("form") ClaveForm f,BindingResult errores,HttpSession s,Model m){
        if(errores.hasErrors())return "auth/nueva";
        boolean ok=recuperacion.completar((String)s.getAttribute("recuperacionId"),(String)s.getAttribute("concesion"),f.getContrasena(),f.getConfirmacion());
        if(!ok){m.addAttribute("error","El proceso venció o ya fue utilizado. Solicita un nuevo código.");return "auth/nueva";}
        s.removeAttribute("recuperacionId");s.removeAttribute("concesion");s.setAttribute("recuperacionLista",true);
        return "redirect:/recuperar/listo";
    }
    @GetMapping("/recuperar/listo") String listo(HttpSession s){return Boolean.TRUE.equals(s.getAttribute("recuperacionLista"))?"auth/listo":"redirect:/recuperar";}
}
