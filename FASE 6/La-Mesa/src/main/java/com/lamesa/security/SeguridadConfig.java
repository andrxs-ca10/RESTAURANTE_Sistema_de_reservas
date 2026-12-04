package com.lamesa.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/** Cierre preventivo: no existen aún login ni operaciones de negocio. CSRF sigue activo. */
@Configuration
@org.springframework.context.annotation.Profile("!mysql")
public class SeguridadConfig {
    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(r -> r
                .requestMatchers(HttpMethod.GET, "/estado/vivo", "/estado/listo").permitAll()
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint((request, response, exception) ->
                response.sendError(403)))
            .build();
    }

    @Bean
    BCryptPasswordEncoder codificadorContrasenas() {
        return new BCryptPasswordEncoder(12);
    }
}
