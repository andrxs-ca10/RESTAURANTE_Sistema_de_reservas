package com.lamesa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** Punto de entrada del monolito modular. IAM se implementará en la etapa 3. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class LaMesaApplication {
    public static void main(String[] args) {
        SpringApplication.run(LaMesaApplication.class, args);
    }
}
