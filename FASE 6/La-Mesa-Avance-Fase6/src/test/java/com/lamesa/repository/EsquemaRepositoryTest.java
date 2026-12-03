package com.lamesa.repository;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class EsquemaRepositoryTest {
    private Connection motor(String producto, int major, int minor, String version) throws Exception {
        var conexion = mock(Connection.class);
        var metadata = mock(DatabaseMetaData.class);
        when(conexion.getMetaData()).thenReturn(metadata);
        when(metadata.getDatabaseProductName()).thenReturn(producto);
        when(metadata.getDatabaseMajorVersion()).thenReturn(major);
        when(metadata.getDatabaseMinorVersion()).thenReturn(minor);
        when(metadata.getDatabaseProductVersion()).thenReturn(version);
        return conexion;
    }

    @Test void rechazaMotoresSustitutos() throws Exception {
        var conexion = motor("H2", 2, 0, "2.3.0");
        assertThatThrownBy(() -> EsquemaRepository.verificarMotor(conexion)).isInstanceOf(IllegalStateException.class);
    }

    @Test void rechazaMysqlSinCheckEfectivos() throws Exception {
        var conexion = motor("MySQL", 8, 0, "8.0.15");
        assertThatThrownBy(() -> EsquemaRepository.verificarMotor(conexion)).isInstanceOf(IllegalStateException.class);
    }

    @Test void aceptaVersionMinima() throws Exception {
        var conexion = motor("MySQL", 8, 0, "8.0.16");
        assertThatCode(() -> EsquemaRepository.verificarMotor(conexion)).doesNotThrowAnyException();
    }

    private EsquemaRepository repositorio(Connection conexion) {
        var jdbc = mock(JdbcTemplate.class);
        when(jdbc.execute(org.mockito.ArgumentMatchers.<ConnectionCallback<Void>>any()))
            .thenAnswer(invocacion -> {
                ConnectionCallback<Void> callback = invocacion.getArgument(0);
                return callback.doInConnection(conexion);
            });
        return new EsquemaRepository(jdbc);
    }

    @Test void rechazaCatalogoDistintoSinConsultarDatos() throws Exception {
        var conexion = motor("MySQL", 8, 0, "8.0.45");
        when(conexion.getCatalog()).thenReturn("otra_base");
        assertThatThrownBy(() -> repositorio(conexion).verificar())
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("reservas_restaurante");
        verify(conexion, never()).prepareStatement(anyString());
    }

    @Test void rechazaEsquemaSinTablasOriginales() throws Exception {
        var conexion = motor("MySQL", 8, 0, "8.0.45");
        when(conexion.getCatalog()).thenReturn("reservas_restaurante");
        var statement = mock(java.sql.PreparedStatement.class);
        var rows = mock(java.sql.ResultSet.class);
        when(conexion.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(false);
        assertThatThrownBy(() -> repositorio(conexion).verificar())
            .isInstanceOf(IllegalStateException.class).hasMessageContaining("TABLE").hasMessageContaining("reservas");
    }
}
