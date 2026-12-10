package com.lamesa.repository;

import com.lamesa.dto.ClienteResumen;
import com.lamesa.dto.CriterioCliente;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class BusquedaClienteRepository {
    private static final RowMapper<ClienteResumen> MAPA_CLIENTE = (fila, numeroFila) -> new ClienteResumen(
        fila.getLong("id_usuario"), fila.getString("nombre"), fila.getString("telefono"),
        fila.getString("correo"), fila.getString("estado"));

    private final JdbcTemplate jdbc;

    public BusquedaClienteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ClienteResumen> buscar(CriterioCliente criterio, String texto) {
        String columna = switch (criterio) {
            case NOMBRE -> "nombre";
            case TELEFONO -> "telefono";
            case CORREO -> "correo";
        };
        String expresion = criterio == CriterioCliente.TELEFONO
            ? "LOCATE(?, u.telefono) > 0"
            : "LOCATE(LOWER(?), LOWER(u." + columna + ")) > 0";
        String sql = "SELECT u.id_usuario, u.nombre, u.telefono, u.correo, u.estado "
            + "FROM usuarios u JOIN roles r ON r.id_rol = u.id_rol "
            + "WHERE r.nombre = ? AND " + expresion + " ORDER BY u.nombre, u.id_usuario";
        return jdbc.query(sql, MAPA_CLIENTE, "CLIENTE", texto);
    }

    public Optional<ClienteResumen> porIdCliente(long idCliente) {
        return jdbc.query("SELECT u.id_usuario, u.nombre, u.telefono, u.correo, u.estado "
                + "FROM usuarios u JOIN roles r ON r.id_rol = u.id_rol "
                + "WHERE u.id_usuario = ? AND r.nombre = ?", MAPA_CLIENTE, idCliente, "CLIENTE")
            .stream().findFirst();
    }
}
