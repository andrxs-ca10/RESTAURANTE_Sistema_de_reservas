package com.lamesa.repository;

import com.lamesa.dto.HistorialReservaItem;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lecturas de reservas propias. v_historial_cliente no expone id_reserva, hora_fin ni fecha_creacion:
 * se complementa con reservas mediante el código único y el mismo cliente. La vista no aísla clientes,
 * por eso toda consulta filtra por el id de cliente recibido del servicio (identidad de la sesión).
 */
@Repository
@Profile("mysql")
public class ConsultaReservaRepository {
    private static final String BASE = """
        SELECT r.id_reserva, h.codigo_unico, h.mesa, h.fecha, h.hora_inicio, r.hora_fin,
               h.numero_personas, h.estado, r.fecha_creacion
          FROM v_historial_cliente h
          JOIN reservas r ON r.codigo_unico = h.codigo_unico AND r.id_cliente = h.id_cliente
         WHERE h.id_cliente = ?
        """;

    private final JdbcTemplate jdbc;

    public ConsultaReservaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<HistorialReservaItem> historial(long idCliente) {
        return jdbc.query(BASE + " ORDER BY h.fecha DESC, h.hora_inicio DESC, r.id_reserva DESC",
            this::fila, idCliente);
    }

    public Optional<HistorialReservaItem> detalle(long idCliente, long idReserva) {
        return jdbc.query(BASE + " AND r.id_reserva = ?", this::fila, idCliente, idReserva).stream().findFirst();
    }

    /** Reserva activa más cercana que aún no ha terminado, según la fecha y hora de Bogotá recibidas. */
    public Optional<HistorialReservaItem> proxima(long idCliente, LocalDate hoy, LocalTime ahora) {
        return jdbc.query(BASE + """
                 AND h.estado IN ('PENDIENTE', 'CONFIRMADA')
                 AND (h.fecha > ? OR (h.fecha = ? AND r.hora_fin > ?))
               ORDER BY h.fecha, h.hora_inicio, r.id_reserva
               LIMIT 1
              """, this::fila, idCliente, hoy, hoy, ahora).stream().findFirst();
    }

    private HistorialReservaItem fila(ResultSet row, int numero) throws SQLException {
        return new HistorialReservaItem(row.getLong("id_reserva"), row.getString("codigo_unico"),
            row.getInt("mesa"), row.getObject("fecha", LocalDate.class),
            row.getObject("hora_inicio", LocalTime.class), row.getObject("hora_fin", LocalTime.class),
            row.getInt("numero_personas"), row.getString("estado"),
            row.getObject("fecha_creacion", LocalDateTime.class));
    }
}
