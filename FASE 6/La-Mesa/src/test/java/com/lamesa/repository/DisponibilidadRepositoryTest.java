package com.lamesa.repository;

import com.lamesa.dto.IntervaloReserva;
import com.lamesa.dto.MesaDisponible;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.RowMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DisponibilidadRepositoryTest {
    @Test @SuppressWarnings({"unchecked", "rawtypes"})
    void enlazaParametrosTipadosYMapeaSoloLasColumnasDelContrato() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        var mapper = ArgumentCaptor.forClass(RowMapper.class);
        var setter = ArgumentCaptor.forClass(PreparedStatementSetter.class);
        when(jdbc.query(eq("CALL sp_mesas_disponibles(?,?,?,?)"), any(PreparedStatementSetter.class), any(RowMapper.class)))
            .thenReturn(List.of());
        var intervalo = new IntervaloReserva(LocalDate.of(2030, 1, 15), LocalTime.of(13, 0), LocalTime.of(14, 0), 4);
        assertThat(new DisponibilidadRepository(jdbc).consultar(intervalo)).isEmpty();
        verify(jdbc).query(eq("CALL sp_mesas_disponibles(?,?,?,?)"), setter.capture(), mapper.capture());
        var statement = mock(PreparedStatement.class);setter.getValue().setValues(statement);
        verify(statement).setObject(1, intervalo.fecha());
        verify(statement).setObject(2, intervalo.horaInicio());
        verify(statement).setObject(3, intervalo.horaFin());
        verify(statement).setInt(4, 4);
        var row = mock(ResultSet.class);
        when(row.getLong("id_mesa")).thenReturn(7L);when(row.getInt("numero")).thenReturn(9);
        when(row.getInt("capacidad")).thenReturn(4);when(row.getString("ubicacion")).thenReturn("Terraza");
        assertThat(mapper.getValue().mapRow(row, 0)).isEqualTo(new MesaDisponible(7L, 9, 4, "Terraza"));
        verifyNoMoreInteractions(jdbc);
    }
}
