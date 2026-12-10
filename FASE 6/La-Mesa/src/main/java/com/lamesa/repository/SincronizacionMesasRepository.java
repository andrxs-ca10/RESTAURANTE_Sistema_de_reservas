package com.lamesa.repository;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Delega el cálculo exclusivamente al procedimiento académico existente. */
@Repository
@Profile("mysql")
public class SincronizacionMesasRepository {
    private final JdbcTemplate jdbc;

    public SincronizacionMesasRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void sincronizar() {
        jdbc.execute("CALL sp_sincronizar_estados_mesas()");
    }
}
