package com.lamesa.service;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service @Profile("mysql")
public class PermisosService {
    private final JdbcTemplate jdbc;private final AuditService auditoria;private final SesionesService sesiones;
    public PermisosService(JdbcTemplate jdbc,AuditService auditoria,SesionesService sesiones) {this.jdbc=jdbc;this.auditoria=auditoria;this.sesiones=sesiones;}
    @PreAuthorize("hasRole('ADMINISTRADOR') and hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    public void cambiarPermisos(int rol,List<Integer> permisos) {
        if(permisos==null)permisos=List.of();var seleccion=new HashSet<>(permisos);
        var existentes=new HashSet<>(jdbc.queryForList("SELECT id_permiso FROM permisos",Integer.class));
        if(!existentes.containsAll(seleccion) || jdbc.queryForObject("SELECT COUNT(*) FROM roles WHERE id_rol=?",Integer.class,rol)!=1) throw new IllegalArgumentException("Rol o permisos inválidos");
        auditoria.comoResponsable(() -> {
            jdbc.queryForList("SELECT id_rol FROM roles WHERE id_rol=? FOR UPDATE",rol);
            var actuales=new HashSet<>(jdbc.queryForList("SELECT id_permiso FROM roles_permisos WHERE id_rol=?",Integer.class,rol));
            actuales.stream().filter(p -> !seleccion.contains(p)).forEach(p -> jdbc.update("DELETE FROM roles_permisos WHERE id_rol=? AND id_permiso=?",rol,p));
            seleccion.stream().filter(p -> !actuales.contains(p)).forEach(p -> jdbc.update("INSERT INTO roles_permisos(id_rol,id_permiso) VALUES(?,?)",rol,p));
            return null;
        });
        jdbc.queryForList("SELECT id_usuario FROM usuarios WHERE id_rol=?",Long.class,rol).forEach(sesiones::invalidar);
    }
    @PreAuthorize("hasRole('ADMINISTRADOR') and hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    public void cambiarCuenta(long usuario,int rol,String estado) {
        if(!Set.of("ACTIVO","INACTIVO").contains(estado) || jdbc.queryForObject("SELECT COUNT(*) FROM roles WHERE id_rol=? AND nombre IN ('CLIENTE','RECEPCIONISTA','ADMINISTRADOR')",Integer.class,rol)!=1)
            throw new IllegalArgumentException("Estado o rol inválido");
        auditoria.comoResponsable(() -> {
            var filas=jdbc.queryForList("SELECT estado FROM usuarios WHERE id_usuario=? FOR UPDATE",usuario);
            if(filas.isEmpty())throw new IllegalArgumentException("Cuenta no encontrada");
            jdbc.update("UPDATE usuarios SET id_rol=?,estado=? WHERE id_usuario=?",rol,estado,usuario);
            if(!estado.equals(filas.getFirst().get("estado")))jdbc.update("CALL sp_registrar_cambio(?,?)",usuario,"Estado de cuenta cambiado a "+estado);
            return null;
        });
        sesiones.invalidar(usuario);
    }
}
