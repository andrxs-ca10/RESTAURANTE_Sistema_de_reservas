package com.lamesa.security;

import com.lamesa.repository.UsuarioRepository;
import com.lamesa.service.SeguridadCuentaService;
import java.time.Clock;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration @Profile("mysql") @EnableMethodSecurity
public class IamConfig {
    @Bean SessionRegistry registroSesiones() { return new SessionRegistryImpl(); }
    @Bean HttpSessionEventPublisher eventosSesiones() { return new HttpSessionEventPublisher(); }
    @Bean BCryptPasswordEncoder codificadorContrasenasIam() { return new BCryptPasswordEncoder(12); }
    @Bean DaoAuthenticationProvider proveedor(UsuariosDetailsService usuarios,BCryptPasswordEncoder encoder) {
        var proveedor=new DaoAuthenticationProvider(usuarios);proveedor.setPasswordEncoder(encoder);
        proveedor.setHideUserNotFoundExceptions(true);
        // Verificar la contraseña antes del estado reduce diferencias temporales para cuentas bloqueadas/inactivas.
        proveedor.setPreAuthenticationChecks(u -> {});
        proveedor.setPostAuthenticationChecks(new org.springframework.security.authentication.AccountStatusUserDetailsChecker());
        return proveedor;
    }
    @Bean SecurityFilterChain filtrosIam(HttpSecurity http,UsuarioRepository usuarios,Clock reloj,SeguridadCuentaService cuentas,SessionRegistry sesiones) throws Exception {
        http.authorizeHttpRequests(r -> r
            .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
            .requestMatchers("/","/login","/registro","/recuperar/**","/css/**","/js/**","/img/**","/fonts/**","/error").permitAll()
            .requestMatchers(HttpMethod.GET,"/estado/vivo","/estado/listo").permitAll()
            .requestMatchers("/disponibilidad", "/disponibilidad/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAnyRole("CLIENTE","RECEPCIONISTA","ADMINISTRADOR"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("CONSULTAR_DISPONIBILIDAD")))
            .requestMatchers("/admin/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("ADMINISTRADOR"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("GESTIONAR_USUARIOS_ROLES")))
            .requestMatchers("/recepcion/mesas", "/recepcion/mesas/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAnyRole("RECEPCIONISTA","ADMINISTRADOR"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("GESTIONAR_MESAS")))
            .requestMatchers("/recepcion/clientes", "/recepcion/clientes/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAnyRole("RECEPCIONISTA","ADMINISTRADOR"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("BUSCAR_CLIENTES")))
            .requestMatchers("/recepcion", "/recepcion/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAnyRole("RECEPCIONISTA","ADMINISTRADOR"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("VER_PANEL_RESERVAS")))
            .requestMatchers("/cliente/**").access(org.springframework.security.authorization.AuthorizationManagers.allOf(
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasRole("CLIENTE"),
                org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority("GESTIONAR_RESERVAS_PROPIAS")))
            .requestMatchers("/mi-perfil").hasAuthority("EDITAR_PERFIL_PROPIO")
            .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").loginProcessingUrl("/login")
                .successHandler((req,res,auth) -> {
                    var u=(UsuarioAutenticado)auth.getPrincipal();cuentas.exito(u.id());
                    String ruta=DestinoPortal.para(u);
                    res.sendRedirect(ruta);
                })
                .failureHandler((req,res,e) -> {cuentas.fallo(req.getParameter("username"));res.sendRedirect("/login?error");}))
            .logout(l -> l.logoutUrl("/logout").logoutSuccessUrl("/?salida").invalidateHttpSession(true).deleteCookies("JSESSIONID"))
            .exceptionHandling(e -> e.accessDeniedPage("/error/403"))
            .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'")))
            .sessionManagement(s -> s.sessionFixation(f -> f.migrateSession()).maximumSessions(3).sessionRegistry(sesiones).expiredUrl("/login?actualizada"));
        http.addFilterBefore(new VigenciaSesionFilter(usuarios,reloj),UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
