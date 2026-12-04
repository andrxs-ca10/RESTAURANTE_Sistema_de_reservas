package com.lamesa.security;

import com.lamesa.repository.UsuarioRepository;
import java.io.IOException;
import java.time.Clock;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Revalida permisos y estado incluso si un cambio se realiza directamente desde Workbench. */
public class VigenciaSesionFilter extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;
    private final Clock reloj;
    public VigenciaSesionFilter(UsuarioRepository usuarios,Clock reloj) { this.usuarios=usuarios;this.reloj=reloj; }
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
        if(req.getServletPath().equals("/login") && req.getMethod().equals("POST")) {
            String correo=req.getParameter("username"), clave=req.getParameter("password");
            if(correo==null || correo.length()>120 || clave==null || clave.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72) {
                res.sendRedirect("/login?error");return;
            }
        }
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth!=null && auth.getPrincipal() instanceof UsuarioAutenticado u) {
            try {
                var actual=usuarios.porId(u.id());
                if(actual.isEmpty() || !actual.get().activa() || actual.get().bloqueada(reloj) || !u.version().equals(UsuarioAutenticado.version(actual.get()))) {
                    var sesion=req.getSession(false);if(sesion!=null)sesion.invalidate();
                    SecurityContextHolder.clearContext();res.sendRedirect("/login?actualizada");return;
                }
            } catch(org.springframework.dao.DataAccessException e) { res.sendError(503);return; }
        }
        chain.doFilter(req,res);
    }
}
