package com.lamesa.controller;

import com.lamesa.dto.CrearMesaForm;
import com.lamesa.dto.EditarMesaForm;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.service.MesaService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@Profile("mysql")
@PreAuthorize("hasAnyRole('RECEPCIONISTA','ADMINISTRADOR') and hasAuthority('GESTIONAR_MESAS')")
public class MesaController {
    private final MesaService mesas;

    public MesaController(MesaService mesas) {
        this.mesas = mesas;
    }

    @InitBinder("crearMesa")
    void camposAlta(WebDataBinder binder) {
        binder.setAllowedFields("numero", "capacidad", "ubicacion");
    }

    @InitBinder("editarMesa")
    void camposEdicion(WebDataBinder binder) {
        binder.setAllowedFields("numero", "capacidad", "ubicacion", "estado");
    }

    @GetMapping("/recepcion/mesas")
    public String listar(Model modelo) {
        modelo.addAttribute("crearMesa", new CrearMesaForm());
        cargarMesas(modelo);
        return "recepcion/mesas";
    }

    @PostMapping("/recepcion/mesas")
    public ModelAndView crear(@Valid @ModelAttribute("crearMesa") CrearMesaForm form,
                              BindingResult errores, Model modelo) {
        if (errores.hasErrors()) {
            cargarMesas(modelo);
            return new ModelAndView("recepcion/mesas", modelo.asMap());
        }
        try {
            mesas.crear(form);
            return new ModelAndView(redireccionar("/recepcion/mesas?creada"));
        } catch (DatoDuplicadoException exception) {
            errores.rejectValue(exception.campo(), "duplicado", exception.getMessage());
            cargarMesas(modelo);
            return new ModelAndView("recepcion/mesas", modelo.asMap());
        }
    }

    @GetMapping("/recepcion/mesas/{id}/editar")
    public String formularioEdicion(@PathVariable long id, Model modelo) {
        var mesa = mesas.obtener(id);
        var form = new EditarMesaForm();
        form.setNumero(mesa.numero());
        form.setCapacidad(mesa.capacidad());
        form.setUbicacion(mesa.ubicacion());
        modelo.addAttribute("mesa", mesa);
        modelo.addAttribute("editarMesa", form);
        return "recepcion/editar-mesa";
    }

    @PostMapping("/recepcion/mesas/{id}/editar")
    public ModelAndView editar(@PathVariable long id, @Valid @ModelAttribute("editarMesa") EditarMesaForm form,
                               BindingResult errores, Model modelo) {
        if (errores.hasErrors()) {
            modelo.addAttribute("mesa", mesas.obtener(id));
            return new ModelAndView("recepcion/editar-mesa", modelo.asMap());
        }
        try {
            mesas.editar(id, form);
            return new ModelAndView(redireccionar("/recepcion/mesas?actualizada"));
        } catch (DatoDuplicadoException exception) {
            errores.rejectValue(exception.campo(), "duplicado", exception.getMessage());
        } catch (MesaService.MesaReglaException exception) {
            errores.rejectValue(exception.campo(), "regla", exception.getMessage());
        }
        modelo.addAttribute("mesa", mesas.obtener(id));
        return new ModelAndView("recepcion/editar-mesa", modelo.asMap());
    }

    private void cargarMesas(Model modelo) {
        modelo.addAttribute("mesas", mesas.listar());
    }

    private RedirectView redireccionar(String ruta) {
        RedirectView vista = new RedirectView(ruta);
        vista.setStatusCode(HttpStatus.SEE_OTHER);
        return vista;
    }
}
