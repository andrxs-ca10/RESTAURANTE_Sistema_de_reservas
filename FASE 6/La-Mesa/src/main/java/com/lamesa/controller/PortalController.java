package com.lamesa.controller;

import com.lamesa.dto.PerfilForm;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.security.DestinoPortal;
import com.lamesa.service.*;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller @Profile("mysql")
public class PortalController {
    private final UsuarioRepository usuarios;private final AuthService auth;private final JdbcTemplate jdbc;private final PermisosService permisos;
    public PortalController(UsuarioRepository usuarios,AuthService auth,JdbcTemplate jdbc,PermisosService permisos){this.usuarios=usuarios;this.auth=auth;this.jdbc=jdbc;this.permisos=permisos;}
    @GetMapping("/panel") String panel(@AuthenticationPrincipal UsuarioAutenticado u,Model m){
        String destino=DestinoPortal.para(u);
        if(!"/panel".equals(destino))return "redirect:"+destino;
        m.addAttribute("cuenta",usuarios.porId(u.id()).orElseThrow());
        return "auth/panel";
    }
    @GetMapping("/admin") String portal(@AuthenticationPrincipal UsuarioAutenticado u,Model m){m.addAttribute("cuenta",usuarios.porId(u.id()).orElseThrow());return "auth/panel";}
    @GetMapping("/mi-perfil") @PreAuthorize("hasAuthority('EDITAR_PERFIL_PROPIO')")
    String perfil(@AuthenticationPrincipal UsuarioAutenticado u,Model m){
        var c=usuarios.porId(u.id()).orElseThrow();var f=new PerfilForm();f.setNombre(c.nombre());f.setCorreo(c.correo());f.setTelefono(c.telefono());m.addAttribute("form",f);return "auth/perfil";
    }
    @PostMapping("/mi-perfil") String actualizar(@Valid @ModelAttribute("form") PerfilForm f,BindingResult errores){
        if(errores.hasErrors())return "auth/perfil";
        try{auth.actualizarPerfil(f);return "redirect:/mi-perfil?guardado";}
        catch(DatoDuplicadoException e){errores.rejectValue(e.campo(),"duplicado",e.getMessage());return "auth/perfil";}
    }
    @GetMapping("/cliente/reservas/{id}") @ResponseBody @PreAuthorize("hasAuthority('GESTIONAR_RESERVAS_PROPIAS')")
    ResponseEntity<Map<String,Object>> reservaPropia(@PathVariable long id) {
        var filas=jdbc.queryForList("SELECT codigo_unico,fecha,hora_inicio,hora_fin,numero_personas,estado FROM reservas WHERE id_reserva=? AND id_cliente=?",id,AuthService.identidad());
        return filas.isEmpty()?ResponseEntity.notFound().build():ResponseEntity.ok(filas.getFirst());
    }
    @GetMapping("/admin/permisos") @PreAuthorize("hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    String permisos(Model m){
        var roles=jdbc.queryForList("SELECT * FROM roles ORDER BY id_rol");
        roles.forEach(r -> r.put("asignados",jdbc.queryForList("SELECT id_permiso FROM roles_permisos WHERE id_rol=?",Integer.class,r.get("id_rol"))));
        m.addAttribute("roles",roles);m.addAttribute("permisos",jdbc.queryForList("SELECT * FROM permisos ORDER BY id_permiso"));return "admin/permisos";
    }
    @PostMapping("/admin/permisos/{rol}") String guardarPermisos(@PathVariable int rol,@RequestParam(required=false) List<Integer> seleccion){permisos.cambiarPermisos(rol,seleccion);return "redirect:/admin/permisos?guardado";}
    @GetMapping("/admin/usuarios") @PreAuthorize("hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    String cuentas(Model m){m.addAttribute("usuarios",jdbc.queryForList("SELECT id_usuario,nombre,correo,estado,id_rol FROM usuarios ORDER BY id_usuario"));m.addAttribute("roles",jdbc.queryForList("SELECT * FROM roles"));return "admin/usuarios";}
    @PostMapping("/admin/usuarios/{id}") String guardarCuenta(@PathVariable long id,@RequestParam int rol,@RequestParam String estado){permisos.cambiarCuenta(id,rol,estado);return "redirect:/admin/usuarios?guardado";}
    @GetMapping("/admin/auditoria") @PreAuthorize("hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    String auditoria(Model m){m.addAttribute("registros",jdbc.queryForList("SELECT r.id_registro,u.nombre AS responsable,r.descripcion,r.fecha_hora FROM registros_cambio r JOIN usuarios u ON u.id_usuario=r.id_usuario_responsable ORDER BY id_registro DESC LIMIT 100"));return "admin/auditoria";}
}
