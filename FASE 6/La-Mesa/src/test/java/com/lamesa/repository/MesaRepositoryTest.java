package com.lamesa.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.KeyHolder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MesaRepositoryTest {
    private JdbcTemplate jdbc;
    private MesaRepository repositorio;

    @BeforeEach void preparar() {
        jdbc = mock(JdbcTemplate.class);
        repositorio = new MesaRepository(jdbc);
    }

    @Test void insertaConParametrosOmitiendoElEstadoYDevuelveGeneratedKey() throws Exception {
        when(jdbc.update(any(PreparedStatementCreator.class), any(KeyHolder.class))).thenAnswer(invocacion -> {
            PreparedStatementCreator creador = invocacion.getArgument(0);
            KeyHolder claves = invocacion.getArgument(1);
            Connection conexion = mock(Connection.class);
            PreparedStatement sentencia = mock(PreparedStatement.class);
            String sql = "INSERT INTO mesas(numero, capacidad, ubicacion) VALUES(?, ?, ?)";
            when(conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)).thenReturn(sentencia);

            creador.createPreparedStatement(conexion);
            claves.getKeyList().add(Map.<String, Object>of("GENERATED_KEY", 876));

            verify(conexion).prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            verify(sentencia).setInt(1, 23);
            verify(sentencia).setInt(2, 5);
            verify(sentencia).setString(3, "Salón");
            return 1;
        });

        assertThat(repositorio.insertar(23, 5, "Salón")).isEqualTo(876L);
    }

    @Test void edicionSinEstadoNoActualizaLaColumnaEstado() {
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        assertThat(repositorio.actualizar(8, 23, 5, "Salón", null)).isEqualTo(1);

        verify(jdbc).update("UPDATE mesas SET numero = ?, capacidad = ?, ubicacion = ? WHERE id_mesa = ?",
            23, 5, "Salón", 8);
    }

    @Test void estadoOpcionalSeEnviaComoParametro() {
        when(jdbc.update(anyString(), any(Object[].class))).thenReturn(1);

        assertThat(repositorio.actualizar(8, 23, 5, "Salón", "INACTIVA")).isEqualTo(1);

        verify(jdbc).update("UPDATE mesas SET numero = ?, capacidad = ?, ubicacion = ?, estado = ? WHERE id_mesa = ?",
            23, 5, "Salón", "INACTIVA", 8);
    }
}
