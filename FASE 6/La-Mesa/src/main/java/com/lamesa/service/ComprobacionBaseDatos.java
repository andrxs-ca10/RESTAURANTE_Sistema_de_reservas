package com.lamesa.service;

import com.lamesa.repository.EsquemaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("mysql")
@org.springframework.core.annotation.Order(0)
public class ComprobacionBaseDatos implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ComprobacionBaseDatos.class);
    private final EsquemaRepository esquema;
    private volatile boolean validado;

    public ComprobacionBaseDatos(EsquemaRepository esquema) {
        this.esquema = esquema;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            esquema.verificar();
            validado = true;
            LOG.info("Conexión MySQL y contrato estructural verificados; reglas de negocio requieren pruebas de integración.");
        } catch (org.springframework.dao.DataAccessException exception) {
            // Evita incluir URL, usuario o mensajes del proveedor en este diagnóstico.
            throw new IllegalStateException("No se pudo comprobar MySQL. Revisar DB_URL, DB_USER, DB_PASSWORD y permisos localmente.");
        }
    }

    public boolean disponible() {
        return validado && esquema.responde();
    }
}
