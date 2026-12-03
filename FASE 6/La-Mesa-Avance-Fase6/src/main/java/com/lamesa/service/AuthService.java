package com.lamesa.service;

import com.lamesa.dto.*;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.validation.PoliticaContrasena;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("mysql")
public class AuthService {
    private final JdbcTemplate jdbc;private final BCryptPasswordEncoder encoder;
    public AuthService(JdbcTemplate jdbc,BCryptPasswordEncoder encoder) {this.jdbc=jdbc;this.encoder=encoder;}
    public static long identidad() {
        var a=SecurityContextHolder.getContext().getAuthentication();
        if(a==null || !(a.getPrincipal() instanceof UsuarioAutenticado u)) throw new org.springframework.security.access.AccessDeniedException("Sesión requerida");
        return u.id();
    }
    public static String correo(String c) {return c.strip().toLowerCase(Locale.ROOT);}
    public static String telefono(String t) {return t.replaceAll("[()\\s-]","");}
    private DatoDuplicadoException duplicado(DuplicateKeyException e) {
        return new DatoDuplicadoException(e.getMostSpecificCause().getMessage().contains("uq_usuarios_telefono")?"telefono":"correo");
    }
    @Transactional public void registrar(RegistroForm form) {
        if(!PoliticaContrasena.valida(form.getContrasena()) || !form.isCoinciden()) throw new IllegalArgumentException("Contraseña no válida");
        try {
            int n=jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT ?,?,?,?,id_rol FROM roles WHERE nombre='CLIENTE'",
                form.getNombre().strip(),correo(form.getCorreo()),telefono(form.getTelefono()),encoder.encode(form.getContrasena()));
            if(n!=1)throw new IllegalStateException("Falta rol CLIENTE");
        } catch(DuplicateKeyException e) {throw duplicado(e);}
    }
    @Transactional @PreAuthorize("hasAuthority('EDITAR_PERFIL_PROPIO')")
    public void actualizarPerfil(PerfilForm form) {
        try { jdbc.update("UPDATE usuarios SET nombre=?,correo=?,telefono=? WHERE id_usuario=?",form.getNombre().strip(),correo(form.getCorreo()),telefono(form.getTelefono()),identidad()); }
        catch(DuplicateKeyException e){throw duplicado(e);}
    }
}
