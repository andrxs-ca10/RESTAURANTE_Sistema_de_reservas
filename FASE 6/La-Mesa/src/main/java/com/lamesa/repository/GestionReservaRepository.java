package com.lamesa.repository;

import com.lamesa.dto.ModificarReservaForm;
import com.lamesa.model.EstadoReserva;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Escrituras de modificación/cancelación propias (B11). Toda sentencia incluye id + propietario; el trigger
 * trg_reserva_bu revalida horario, anticipación, capacidad, servicio, cruces y transiciones (RN-05/08/09).
 */
@Repository
@Profile("mysql")
public class GestionReservaRepository {
    private final JdbcTemplate jdbc;

    public GestionReservaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Bloquea la fila del titular dentro de la transacción del servicio. */
    public Optional<EstadoReserva> bloquearPropia(long idReserva, long idCliente) {
        return jdbc.query("SELECT estado FROM reservas WHERE id_reserva=? AND id_cliente=? FOR UPDATE",
            (f, n) -> EstadoReserva.valueOf(f.getString("estado")), idReserva, idCliente).stream().findFirst();
    }

    /** No toca codigo_unico, id_cliente ni estado. */
    public int modificar(long idReserva, long idCliente, ModificarReservaForm form) {
        return jdbc.update("""
            UPDATE reservas SET id_mesa=?, fecha=?, hora_inicio=?, hora_fin=?, numero_personas=?
             WHERE id_reserva=? AND id_cliente=? AND estado IN ('PENDIENTE', 'CONFIRMADA')
            """, form.getIdMesa(), form.getFecha(), form.getHoraInicio(), form.getHoraFin(), form.getPersonas(),
            idReserva, idCliente);
    }

    /** Conserva la fila y su historial: nunca DELETE. */
    public int cancelar(long idReserva, long idCliente) {
        return jdbc.update("UPDATE reservas SET estado='CANCELADA' WHERE id_reserva=? AND id_cliente=? AND estado IN ('PENDIENTE', 'CONFIRMADA')",
            idReserva, idCliente);
    }
}
