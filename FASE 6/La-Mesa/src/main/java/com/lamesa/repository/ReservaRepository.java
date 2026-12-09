package com.lamesa.repository;

import com.lamesa.dto.CrearReservaForm;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.model.EstadoReserva;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class ReservaRepository {
    private static final String INSERTAR = """
        INSERT INTO reservas (id_cliente, id_mesa, fecha, hora_inicio, hora_fin, numero_personas)
        VALUES (?, ?, ?, ?, ?, ?)
        """;
    private static final String BUSCAR_PROPIA = """
        SELECT r.id_reserva, r.codigo_unico, r.id_mesa, m.numero AS numero_mesa,
               r.fecha, r.hora_inicio, r.hora_fin, r.numero_personas, r.estado, r.fecha_creacion
          FROM reservas r
          JOIN mesas m ON m.id_mesa = r.id_mesa
         WHERE r.id_reserva = ? AND r.id_cliente = ?
        """;

    private final JdbcTemplate jdbc;

    public ReservaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** El trigger SQL genera el código/estado y valida la reserva de forma atómica. */
    public long insertar(long idClienteInterno, CrearReservaForm form) {
        if (idClienteInterno <= 0 || idClienteInterno > Integer.MAX_VALUE
                || form == null || form.getIdMesa() <= 0 || form.getIdMesa() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Los identificadores de la reserva no son válidos.");
        }

        var claves = new GeneratedKeyHolder();
        PreparedStatementCreator insertar = conexion -> {
            PreparedStatement sentencia = conexion.prepareStatement(INSERTAR, Statement.RETURN_GENERATED_KEYS);
            sentencia.setLong(1, idClienteInterno);
            sentencia.setLong(2, form.getIdMesa());
            sentencia.setObject(3, form.getFecha());
            sentencia.setObject(4, form.getHoraInicio());
            sentencia.setObject(5, form.getHoraFin());
            sentencia.setInt(6, form.getPersonas());
            return sentencia;
        };
        jdbc.update(insertar, claves);

        Number clave = claves.getKey();
        if (clave == null || clave.longValue() <= 0 || clave.longValue() > Integer.MAX_VALUE) {
            throw new DataRetrievalFailureException("MySQL no devolvió el identificador de la reserva creada.");
        }
        return clave.longValue();
    }

    public Optional<ReservaResumen> buscarPropia(long idReserva, long idClienteInterno) {
        List<ReservaResumen> resultados = jdbc.query(BUSCAR_PROPIA, (fila, numeroFila) -> new ReservaResumen(
            fila.getLong("id_reserva"),
            fila.getString("codigo_unico"),
            fila.getLong("id_mesa"),
            fila.getInt("numero_mesa"),
            fila.getObject("fecha", java.time.LocalDate.class),
            fila.getObject("hora_inicio", java.time.LocalTime.class),
            fila.getObject("hora_fin", java.time.LocalTime.class),
            fila.getInt("numero_personas"),
            EstadoReserva.valueOf(fila.getString("estado")),
            fila.getObject("fecha_creacion", java.time.LocalDateTime.class)
        ), idReserva, idClienteInterno);
        return resultados.stream().findFirst();
    }
}
