package com.lamesa.security;

import com.lamesa.model.Cuenta;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.ArrayList;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class UsuarioAutenticado extends User {
    private final long id;
    private final String rol;
    private final String version;
    public UsuarioAutenticado(Cuenta c, Clock reloj) {
        super(c.correo(), c.hash(), c.activa(), true, true, !c.bloqueada(reloj), autoridades(c));
        id=c.id(); rol=c.rol(); version=version(c);
    }
    private static java.util.List<SimpleGrantedAuthority> autoridades(Cuenta c) {
        var result=new ArrayList<SimpleGrantedAuthority>();
        result.add(new SimpleGrantedAuthority("ROLE_"+c.rol()));
        c.permisos().forEach(p -> result.add(new SimpleGrantedAuthority(p)));
        return result;
    }
    public long id() { return id; }
    public String rol() { return rol; }
    public String version() { return version; }
    /** Huella estándar para detectar cambios externos sin guardar otra copia del hash en sesión. */
    public static String version(Cuenta c) {
        try {
            String valor=c.correo()+"\n"+c.hash()+"\n"+c.rol()+"\n"+c.estado()+"\n"+String.join(",",c.permisos());
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch(java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
