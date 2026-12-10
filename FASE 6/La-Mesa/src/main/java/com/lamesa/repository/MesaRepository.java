package com.lamesa.repository;

import com.lamesa.dto.MesaVista;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class MesaRepository {
    private static final RowMapper<MesaVista> MAPA_MESA = (fila, numeroFila) -> new MesaVista(
        fila.getLong("id_mesa"), fila.getInt("numero"), fila.getInt("capacidad"),
        fila.getString("ubicacion"), fila.getString("estado"));

    private final JdbcTemplate jdbc;

    public MesaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MesaVista> listar() {
        return jdbc.query("SELECT id_mesa, numero, capacidad, ubicacion, estado FROM mesas ORDER BY numero",
            MAPA_MESA);
    }

    public Optional<MesaVista> porId(int idMesa) {
        return jdbc.query("SELECT id_mesa, numero, capacidad, ubicacion, estado FROM mesas WHERE id_mesa = ?",
            MAPA_MESA, idMesa).stream().findFirst();
    }

    /** Bloquea la fila durante la edición; los triggers SQL siguen siendo la autoridad de negocio. */
    public Optional<MesaVista> porIdParaEditar(int idMesa) {
        return jdbc.query("SELECT id_mesa, numero, capacidad, ubicacion, estado FROM mesas "
                + "WHERE id_mesa = ? FOR UPDATE", MAPA_MESA, idMesa).stream().findFirst();
    }

    public long insertar(int numero, int capacidad, String ubicacion) {
        KeyHolder claves = new GeneratedKeyHolder();
        jdbc.update((Connection conexion) -> {
            PreparedStatement sentencia = conexion.prepareStatement(
                "INSERT INTO mesas(numero, capacidad, ubicacion) VALUES(?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS);
            sentencia.setInt(1, numero);
            sentencia.setInt(2, capacidad);
            sentencia.setString(3, ubicacion);
            return sentencia;
        }, claves);
        Number clave = claves.getKey();
        if (clave == null) throw new IllegalStateException("MySQL no devolvió la clave de la mesa creada.");
        return clave.longValue();
    }

    public int actualizar(int idMesa, int numero, int capacidad, String ubicacion, String estado) {
        if (estado == null) {
            return jdbc.update("UPDATE mesas SET numero = ?, capacidad = ?, ubicacion = ? WHERE id_mesa = ?",
                numero, capacidad, ubicacion, idMesa);
        }
        return jdbc.update("UPDATE mesas SET numero = ?, capacidad = ?, ubicacion = ?, estado = ? "
                + "WHERE id_mesa = ?", numero, capacidad, ubicacion, estado, idMesa);
    }
}
