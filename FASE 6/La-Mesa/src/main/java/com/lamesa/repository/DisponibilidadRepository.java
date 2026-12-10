package com.lamesa.repository;

import com.lamesa.dto.IntervaloReserva;
import com.lamesa.dto.MesaDisponible;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class DisponibilidadRepository {
    private final JdbcTemplate jdbc;

    public DisponibilidadRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<MesaDisponible> consultar(IntervaloReserva intervalo) {
        return jdbc.query("CALL sp_mesas_disponibles(?,?,?,?)", statement -> {
            statement.setObject(1, intervalo.fecha());
            statement.setObject(2, intervalo.horaInicio());
            statement.setObject(3, intervalo.horaFin());
            statement.setInt(4, intervalo.personas());
        }, (row, numeroFila) -> new MesaDisponible(row.getLong("id_mesa"), row.getInt("numero"),
            row.getInt("capacidad"), row.getString("ubicacion")));
    }
}
