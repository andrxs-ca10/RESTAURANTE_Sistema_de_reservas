package com.lamesa.security;

import com.lamesa.repository.UsuarioRepository;
import java.time.Clock;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

@Service @Profile("mysql")
public class UsuariosDetailsService implements UserDetailsService {
    private final UsuarioRepository usuarios;
    private final Clock reloj;
    public UsuariosDetailsService(UsuarioRepository usuarios,Clock reloj) { this.usuarios=usuarios;this.reloj=reloj; }
    @Override public UserDetails loadUserByUsername(String correo) {
        return new UsuarioAutenticado(usuarios.porCorreo(correo.strip().toLowerCase(Locale.ROOT))
            .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas")),reloj);
    }
}
