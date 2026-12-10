package com.lamesa.controller;

import com.lamesa.dto.BusquedaClienteForm;
import com.lamesa.dto.CriterioCliente;
import com.lamesa.service.BusquedaClienteService;
import jakarta.validation.Valid;
import java.util.Arrays;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
@Profile("mysql")
@PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('BUSCAR_CLIENTES')")
public class BusquedaClienteController {
    private final BusquedaClienteService clientes;

    public BusquedaClienteController(BusquedaClienteService clientes) {
        this.clientes = clientes;
    }

    @InitBinder("busqueda")
    void camposPermitidos(WebDataBinder binder) {
        binder.setAllowedFields("criterio", "texto");
    }

    @GetMapping("/recepcion/clientes")
    public String buscar(@Valid @ModelAttribute("busqueda") BusquedaClienteForm form,
                         BindingResult errores, Model modelo) {
        modelo.addAttribute("criterios", Arrays.asList(CriterioCliente.values()));
        modelo.addAttribute("resultados", java.util.List.of());
        boolean intento = form.getCriterio() != null || (form.getTexto() != null && !form.getTexto().isBlank());
        modelo.addAttribute("busquedaRealizada", intento);
        if (!intento) return "recepcion/buscar-clientes";
        if (errores.hasErrors()) return "recepcion/buscar-clientes";
        try {
            var encontrados = clientes.buscar(form);
            modelo.addAttribute("resultados", encontrados);
            modelo.addAttribute("sinResultados", encontrados.isEmpty());
        } catch (BusquedaClienteService.BusquedaInvalidaException exception) {
            errores.rejectValue(exception.campo(), "busqueda.invalida", exception.getMessage());
        }
        return "recepcion/buscar-clientes";
    }

    @GetMapping("/recepcion/clientes/{id}/detalle")
    public String detalle(@PathVariable long id, Model modelo) {
        modelo.addAttribute("cliente", clientes.detalle(id));
        return "recepcion/detalle-cliente";
    }
}
