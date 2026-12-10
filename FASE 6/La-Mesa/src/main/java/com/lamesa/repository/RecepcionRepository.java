package com.lamesa.repository;

import com.lamesa.dto.FiltroRecepcionForm;
import com.lamesa.dto.ReservaRecepcionItem;
import com.lamesa.model.EstadoReserva;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class RecepcionRepository {
    private static final String PROYECCION = """
        SELECT r.id_reserva, r.id_mesa, r.codigo_unico, m.numero AS numero_mesa, m.ubicacion,
               u.nombre AS nombre_cliente, u.telefono AS telefono_cliente, r.fecha,
               r.hora_inicio, r.hora_fin, r.numero_personas, r.estado, r.fecha_creacion
          FROM reservas r
          JOIN mesas m ON m.id_mesa = r.id_mesa
          JOIN usuarios u ON u.id_usuario = r.id_cliente
        """;
    private static final String ORDEN = " ORDER BY r.hora_inicio, m.numero, r.id_reserva";

    private final JdbcTemplate jdbc;

    public RecepcionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ReservaRecepcionItem> listar(FiltroRecepcionForm filtro) {
        String sql = PROYECCION + " WHERE r.fecha = ?"
            + (filtro.getEstado() == null ? "" : " AND r.estado = ?") + ORDEN;
        return jdbc.query(sql, sentencia -> {
            sentencia.setObject(1, filtro.getFecha());
            if (filtro.getEstado() != null) sentencia.setString(2, filtro.getEstado().name());
        }, this::mapear);
    }

    /** Conteos del día completo; no dependen del filtro activo en la tabla. */
    public Map<EstadoReserva, Long> contarEstados(java.time.LocalDate fecha) {
        var conteos = new EnumMap<EstadoReserva, Long>(EstadoReserva.class);
        for (EstadoReserva estado : EstadoReserva.values()) conteos.put(estado, 0L);
        org.springframework.jdbc.core.RowCallbackHandler lector = fila ->
            conteos.put(EstadoReserva.valueOf(fila.getString("estado")), fila.getLong("cantidad"));
        jdbc.query("SELECT estado, COUNT(*) AS cantidad FROM reservas WHERE fecha=? GROUP BY estado", lector,
            java.sql.Date.valueOf(fecha));
        return Map.copyOf(conteos);
    }

    public Optional<ReservaRecepcionItem> buscar(long idReserva) {
        return jdbc.query(PROYECCION + " WHERE r.id_reserva = ?", this::mapear, idReserva)
            .stream().findFirst();
    }

    /** Bloquea la fila de la reserva antes de aplicar una acción del personal. */
    public Optional<EstadoReserva> bloquearEstado(long idReserva) {
        return jdbc.query("SELECT estado FROM reservas WHERE id_reserva=? FOR UPDATE",
                (fila, numeroFila) -> EstadoReserva.valueOf(fila.getString("estado")), idReserva)
            .stream().findFirst();
    }

    public boolean confirmarPendiente(long idReserva) {
        return jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_reserva=? AND estado='PENDIENTE'", idReserva) == 1;
    }

    public boolean cambiarMesa(long idReserva, long idMesa) {
        return jdbc.update("UPDATE reservas SET id_mesa=? WHERE id_reserva=? AND estado IN ('PENDIENTE','CONFIRMADA')",
            idMesa, idReserva) == 1;
    }

    private ReservaRecepcionItem mapear(java.sql.ResultSet fila, int numeroFila) throws java.sql.SQLException {
        return new ReservaRecepcionItem(
            fila.getLong("id_reserva"), fila.getLong("id_mesa"), fila.getString("codigo_unico"),
            fila.getInt("numero_mesa"), fila.getString("ubicacion"), fila.getString("nombre_cliente"),
            fila.getString("telefono_cliente"), fila.getObject("fecha", java.time.LocalDate.class),
            fila.getObject("hora_inicio", java.time.LocalTime.class), fila.getObject("hora_fin", java.time.LocalTime.class),
            fila.getInt("numero_personas"), EstadoReserva.valueOf(fila.getString("estado")),
            fila.getObject("fecha_creacion", java.time.LocalDateTime.class));
    }
}
