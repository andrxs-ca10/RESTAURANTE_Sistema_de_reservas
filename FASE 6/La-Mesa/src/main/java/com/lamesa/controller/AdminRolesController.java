package com.lamesa.controller;

import com.lamesa.dto.ConfirmarCuentaForm;
import com.lamesa.dto.ConfirmarPermisosForm;
import com.lamesa.repository.AdminRolesRepository;
import com.lamesa.repository.AdminRolesRepository.PermisoAdmin;
import com.lamesa.service.PermisosService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

/** Flujos B09 de revisión y confirmación, sin duplicar los mappings compartidos del portal. */
@Controller
@Profile("mysql")
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMINISTRADOR') and hasAuthority('GESTIONAR_USUARIOS_ROLES')")
public class AdminRolesController {
    private final AdminRolesRepository repositorio;
    private final PermisosService permisos;

    public AdminRolesController(AdminRolesRepository repositorio, PermisosService permisos) {
        this.repositorio = repositorio;
        this.permisos = permisos;
    }

    @InitBinder("permisosForm")
    void acotarFormularioPermisos(WebDataBinder binder) {
        binder.setAllowedFields("seleccion");
    }

    @InitBinder("cuentaForm")
    void acotarFormularioCuenta(WebDataBinder binder) {
        binder.setAllowedFields("rol", "estado");
    }

    @PostMapping("/permisos/{rol}/confirmar")
    String revisarPermisos(@PathVariable int rol,
            @Valid @ModelAttribute("permisosForm") ConfirmarPermisosForm formulario,
            BindingResult errores, Model modelo) {
        var rolActual = repositorio.rol(rol).orElseThrow(() -> noEncontrado());
        if (errores.hasErrors()) {
            throw solicitudInvalida();
        }

        List<Integer> idsElegidos = formulario.getSeleccion() == null ? List.of() : formulario.getSeleccion();
        List<PermisoAdmin> todos = repositorio.permisos();
        Set<Integer> idsExistentes = todos.stream().map(PermisoAdmin::id).collect(Collectors.toSet());
        if (!idsExistentes.containsAll(idsElegidos)) {
            throw solicitudInvalida();
        }
        Set<Integer> asignados = repositorio.permisosAsignados(rol);
        Set<Integer> elegidos = Set.copyOf(idsElegidos);
        modelo.addAttribute("rol", rolActual);
        modelo.addAttribute("actuales", filtrar(todos, asignados));
        modelo.addAttribute("seleccionados", filtrar(todos, elegidos));
        modelo.addAttribute("agregados", filtrar(todos, diferencia(elegidos, asignados)));
        modelo.addAttribute("retirados", filtrar(todos, diferencia(asignados, elegidos)));
        return "admin/permisos-confirmar";
    }

    @PostMapping("/permisos/{rol}/guardar")
    String guardarPermisos(@PathVariable int rol,
            @Valid @ModelAttribute("permisosForm") ConfirmarPermisosForm formulario,
            BindingResult errores) {
        if (repositorio.rol(rol).isEmpty()) {
            throw noEncontrado();
        }
        if (errores.hasErrors()) {
            throw solicitudInvalida();
        }
        List<Integer> ids = formulario.getSeleccion() == null ? List.of() : formulario.getSeleccion();
        permisos.cambiarPermisos(rol, ids);
        return "redirect:/admin/permisos?guardado";
    }

    @PostMapping("/usuarios/{id}/confirmar")
    String revisarCuenta(@PathVariable long id,
            @Valid @ModelAttribute("cuentaForm") ConfirmarCuentaForm formulario,
            BindingResult errores, Model modelo) {
        var cuenta = repositorio.cuenta(id).orElseThrow(() -> noEncontrado());
        if (errores.hasErrors() || formulario.getRol() == null) {
            throw solicitudInvalida();
        }
        var rolNuevo = repositorio.rol(Math.toIntExact(formulario.getRol())).orElseThrow(() -> solicitudInvalida());
        boolean rolPermitido = repositorio.rolesPermitidos().stream().anyMatch(rol -> rol.id() == rolNuevo.id());
        if (!rolPermitido) {
            throw solicitudInvalida();
        }
        modelo.addAttribute("cuenta", cuenta);
        modelo.addAttribute("rolNuevo", rolNuevo);
        modelo.addAttribute("estadoNuevo", formulario.getEstado());
        modelo.addAttribute("cuentaForm", formulario);
        return "admin/usuarios-confirmar";
    }

    @PostMapping("/usuarios/{id}/guardar")
    String guardarCuenta(@PathVariable long id,
            @Valid @ModelAttribute("cuentaForm") ConfirmarCuentaForm formulario,
            BindingResult errores) {
        if (errores.hasErrors() || formulario.getRol() == null) {
            throw solicitudInvalida();
        }
        try {
            permisos.cambiarCuenta(id, Math.toIntExact(formulario.getRol()), formulario.getEstado());
        } catch (ArithmeticException e) {
            throw solicitudInvalida();
        }
        return "redirect:/admin/usuarios?guardado";
    }

    @GetMapping("/auditoria/bitacora")
    String bitacora(Model modelo) {
        modelo.addAttribute("registros", repositorio.auditoriaReciente());
        return "admin/auditoria-lista";
    }

    @GetMapping("/auditoria/registros/{id}")
    String detalleAuditoria(@PathVariable int id, Model modelo) {
        if (id <= 0) {
            throw noEncontrado();
        }
        modelo.addAttribute("registro", repositorio.registro(id).orElseThrow(() -> noEncontrado()));
        return "admin/auditoria-detalle";
    }

    private static Set<Integer> diferencia(Set<Integer> izquierda, Set<Integer> derecha) {
        return izquierda.stream().filter(id -> !derecha.contains(id)).collect(Collectors.toSet());
    }

    private static List<PermisoAdmin> filtrar(List<PermisoAdmin> permisos, Set<Integer> ids) {
        return permisos.stream().filter(permiso -> ids.contains(permiso.id())).toList();
    }

    private static ResponseStatusException noEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static ResponseStatusException solicitudInvalida() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Formulario inválido.");
    }
}
