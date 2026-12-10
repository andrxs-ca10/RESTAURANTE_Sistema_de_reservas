package com.lamesa.repository;

import com.lamesa.dto.NotificacionVista;
import com.lamesa.model.EstadoEnvio;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** Persistencia de notificaciones (B12). Consultas parametrizadas; la bandeja siempre filtra por titular. */
@Repository
@Profile("mysql")
public class NotificacionRepository {
    /** Datos mínimos para entregar una notificación: el correo solo circula entre componentes internos. */
    public record DatosEntrega(long idNotificacion, EstadoEnvio estado, String mensaje, String codigoReserva, String correo) { }

    private final JdbcTemplate jdbc;

    public NotificacionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Datos de la reserva para redactar el mensaje; se leen en la misma transacción de creación. */
    public record DatosReserva(String codigo, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) { }

    public Optional<DatosReserva> datosReserva(long idReserva) {
        return jdbc.query("SELECT codigo_unico, fecha, hora_inicio, hora_fin FROM reservas WHERE id_reserva=?",
            (f, n) -> new DatosReserva(f.getString("codigo_unico"), f.getObject("fecha", LocalDate.class),
                f.getObject("hora_inicio", LocalTime.class), f.getObject("hora_fin", LocalTime.class)), idReserva)
            .stream().findFirst();
    }

    public Optional<Long> buscarPorReserva(long idReserva) {
        return jdbc.query("SELECT id_notificacion FROM notificaciones WHERE id_reserva=?",
            (f, n) -> f.getLong(1), idReserva).stream().findFirst();
    }

    /** UNIQUE(id_reserva) del esquema protege contra filas repetidas; el llamador maneja la clave duplicada. */
    public long insertar(long idReserva, String tipo, String mensaje) {
        var claves = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO notificaciones(id_reserva, tipo, mensaje) VALUES(?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, idReserva); ps.setString(2, tipo); ps.setString(3, mensaje);
            return ps;
        }, claves);
        Number clave = claves.getKey();
        if (clave == null || clave.longValue() <= 0) {
            throw new DataRetrievalFailureException("MySQL no devolvió el identificador de la notificación.");
        }
        return clave.longValue();
    }

    public Optional<DatosEntrega> datosEntrega(long idNotificacion) {
        return jdbc.query("""
            SELECT n.id_notificacion, n.estado_envio, n.mensaje, r.codigo_unico, u.correo
              FROM notificaciones n
              JOIN reservas r ON r.id_reserva = n.id_reserva
              JOIN usuarios u ON u.id_usuario = r.id_cliente
             WHERE n.id_notificacion = ?
            """, (f, n) -> new DatosEntrega(f.getLong("id_notificacion"), EstadoEnvio.valueOf(f.getString("estado_envio")),
                f.getString("mensaje"), f.getString("codigo_unico"), f.getString("correo")), idNotificacion)
            .stream().findFirst();
    }

    /** Solo una fila PENDIENTE cambia de estado; una entrega ya resuelta no se sobrescribe. */
    public int marcar(long idNotificacion, EstadoEnvio estado, LocalDateTime fechaEnvio) {
        return jdbc.update("UPDATE notificaciones SET estado_envio=?, fecha_envio=? WHERE id_notificacion=? AND estado_envio='PENDIENTE'",
            estado.name(), fechaEnvio, idNotificacion);
    }

    /** v_notificaciones_cliente no expone id_reserva: se complementa con notificaciones por id_notificacion. */
    public List<NotificacionVista> listarPropias(long idCliente) {
        return jdbc.query("""
            SELECT v.id_notificacion, n.id_reserva, v.codigo_qr, v.fecha, v.hora_inicio, v.tipo, v.mensaje,
                   v.fecha_envio, v.estado_envio
              FROM v_notificaciones_cliente v
              JOIN notificaciones n ON n.id_notificacion = v.id_notificacion
             WHERE v.id_cliente = ?
             ORDER BY v.id_notificacion DESC
            """, (f, n) -> new NotificacionVista(f.getLong("id_notificacion"), f.getLong("id_reserva"), f.getString("codigo_qr"),
                f.getObject("fecha", LocalDate.class), f.getObject("hora_inicio", LocalTime.class), f.getString("tipo"),
                f.getString("mensaje"), f.getObject("fecha_envio", LocalDateTime.class),
                EstadoEnvio.valueOf(f.getString("estado_envio"))), idCliente);
    }
}
