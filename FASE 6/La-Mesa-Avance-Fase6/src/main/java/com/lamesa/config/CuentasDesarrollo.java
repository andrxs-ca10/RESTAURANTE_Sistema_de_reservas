package com.lamesa.config;

import com.lamesa.validation.PoliticaContrasena;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component @Profile("dev & mysql & !prod") @Order(20)
public class CuentasDesarrollo implements ApplicationRunner {
    private final Environment env;private final JdbcTemplate jdbc;private final BCryptPasswordEncoder encoder;
    public CuentasDesarrollo(Environment env,JdbcTemplate jdbc,BCryptPasswordEncoder encoder){this.env=env;this.jdbc=jdbc;this.encoder=encoder;}
    @Override public void run(ApplicationArguments args) {
        if(!env.getProperty("DEMO_ACCOUNTS_ENABLED",Boolean.class,false))return;
        preparar("admin@restaurante.test","ADMIN","DEMO_ADMIN_PASSWORD");
        preparar("recepcion@restaurante.test","RECEP","DEMO_RECEPCION_PASSWORD");
        preparar("ana.torres@correo.test","C1","DEMO_CLIENTE_PASSWORD");
    }
    private void preparar(String correo,String marcador,String variable) {
        String original="$2b$10$HASH_FICTICIO_"+marcador;
        if(jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE correo=? AND contrasena_hash=?",Integer.class,correo,original)==0)return;
        String clave=env.getProperty(variable);
        if(!PoliticaContrasena.valida(clave))throw new IllegalStateException("Configurar contraseña de demostración válida en archivo privado");
        jdbc.update("UPDATE usuarios SET contrasena_hash=? WHERE correo=? AND contrasena_hash=?",encoder.encode(clave),correo,original);
    }
}
