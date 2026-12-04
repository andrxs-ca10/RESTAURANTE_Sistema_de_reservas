package com.lamesa.service;

import com.lamesa.security.UsuarioAutenticado;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

@Service @Profile("mysql")
public class SesionesService {
    private final SessionRegistry sesiones;
    public SesionesService(SessionRegistry sesiones) { this.sesiones=sesiones; }
    public void invalidar(long id) {
        for(var principal:sesiones.getAllPrincipals()) if(principal instanceof UsuarioAutenticado u && u.id()==id)
            sesiones.getAllSessions(principal,false).forEach(org.springframework.security.core.session.SessionInformation::expireNow);
    }
    public void invalidarTodas() {
        sesiones.getAllPrincipals().forEach(p -> sesiones.getAllSessions(p,false).forEach(org.springframework.security.core.session.SessionInformation::expireNow));
    }
}
