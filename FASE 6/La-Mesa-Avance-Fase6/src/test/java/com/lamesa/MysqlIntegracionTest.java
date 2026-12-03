package com.lamesa;

import com.lamesa.repository.EsquemaRepository;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.assertThat;

/** Opt-in: solo lectura sobre una instancia MySQL de pruebas previamente instalada. */
@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
class MysqlIntegracionTest {
    @Autowired EsquemaRepository esquema;
    @Autowired JdbcTemplate jdbc;
    @Autowired Clock reloj;

    @Test void validaContratoConexionYDisponibilidad() {
        esquema.verificar();
        assertThat(jdbc.queryForObject("SELECT @@session.time_zone", String.class)).isEqualTo("-05:00");
        assertThat(jdbc.queryForObject("SELECT @usuario_actual", String.class)).isNull();
        assertThat(esquema.responde()).isTrue();
        var resultado = jdbc.queryForList("CALL sp_mesas_disponibles(?, ?, ?, ?)",
            Date.valueOf(LocalDate.now(reloj).plusDays(7)), "13:00:00", "14:00:00", 2);
        assertThat(resultado).allSatisfy(mesa ->
            assertThat(((Number) mesa.get("capacidad")).intValue()).isGreaterThanOrEqualTo(2));
    }
}
