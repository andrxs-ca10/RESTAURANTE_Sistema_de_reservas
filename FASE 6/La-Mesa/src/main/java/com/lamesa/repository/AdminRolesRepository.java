package com.lamesa.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Consultas acotadas para la revisión de roles, cuentas y trazabilidad B09. */
@Repository
@Profile("mysql")
public class AdminRolesRepository {
    private static final RowMapper<RolAdmin> MAPEAR_ROL = (rs, fila) -> new RolAdmin(
        rs.getInt("id_rol"), rs.getString("nombre"));
    private static final RowMapper<PermisoAdmin> MAPEAR_PERMISO = (rs, fila) -> new PermisoAdmin(
        rs.getInt("id_permiso"), rs.getString("nombre"), rs.getString("descripcion"));
    private static final RowMapper<CuentaAdmin> MAPEAR_CUENTA = (rs, fila) -> new CuentaAdmin(
        rs.getLong("id_usuario"), rs.getString("nombre"), rs.getString("estado"),
        rs.getInt("id_rol"), rs.getString("nombre_rol"));
    private static final RowMapper<RegistroAdmin> MAPEAR_REGISTRO = AdminRolesRepository::mapearRegistro;

    private final JdbcTemplate jdbc;

    public AdminRolesRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<RolAdmin> rolesPermitidos() {
        return jdbc.query("SELECT id_rol,nombre FROM roles "
            + "WHERE nombre IN ('CLIENTE','RECEPCIONISTA','ADMINISTRADOR') ORDER BY nombre", MAPEAR_ROL);
    }

    public Optional<RolAdmin> rol(int id) {
        return jdbc.query("SELECT id_rol,nombre FROM roles WHERE id_rol=?", MAPEAR_ROL, id)
            .stream().findFirst();
    }

    public List<PermisoAdmin> permisos() {
        return jdbc.query("SELECT id_permiso,nombre,descripcion FROM permisos ORDER BY nombre", MAPEAR_PERMISO);
    }

    public Set<Integer> permisosAsignados(int rol) {
        return Set.copyOf(jdbc.queryForList(
            "SELECT id_permiso FROM roles_permisos WHERE id_rol=? ORDER BY id_permiso", Integer.class, rol));
    }

    public Optional<CuentaAdmin> cuenta(long id) {
        return jdbc.query("SELECT u.id_usuario,u.nombre,u.estado,u.id_rol,r.nombre AS nombre_rol "
            + "FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE u.id_usuario=?",
            MAPEAR_CUENTA, id).stream().findFirst();
    }

    public List<RegistroAdmin> auditoriaReciente() {
        return jdbc.query("SELECT c.id_registro,c.id_usuario_afectado,c.descripcion,c.fecha_hora,"
            + "responsable.nombre AS responsable,afectado.nombre AS afectado "
            + "FROM registros_cambio c "
            + "JOIN usuarios responsable ON responsable.id_usuario=c.id_usuario_responsable "
            + "LEFT JOIN usuarios afectado ON afectado.id_usuario=c.id_usuario_afectado "
            + "ORDER BY c.id_registro DESC LIMIT 100", MAPEAR_REGISTRO);
    }

    public Optional<RegistroAdmin> registro(int id) {
        return jdbc.query("SELECT c.id_registro,c.id_usuario_afectado,c.descripcion,c.fecha_hora,"
            + "responsable.nombre AS responsable,afectado.nombre AS afectado "
            + "FROM registros_cambio c "
            + "JOIN usuarios responsable ON responsable.id_usuario=c.id_usuario_responsable "
            + "LEFT JOIN usuarios afectado ON afectado.id_usuario=c.id_usuario_afectado "
            + "WHERE c.id_registro=?", MAPEAR_REGISTRO, id).stream().findFirst();
    }

    private static RegistroAdmin mapearRegistro(ResultSet rs, int fila) throws SQLException {
        Integer afectadoId = rs.getObject("id_usuario_afectado", Integer.class);
        String nombreAfectado = rs.getString("afectado");
        String etiquetaAfectado = afectadoId == null
            ? "Cambio de rol o permiso"
            : nombreAfectado == null ? "Usuario #" + afectadoId : nombreAfectado;
        return new RegistroAdmin(rs.getInt("id_registro"), rs.getString("responsable"),
            afectadoId, etiquetaAfectado, rs.getString("descripcion"),
            rs.getTimestamp("fecha_hora").toLocalDateTime());
    }

    public record RolAdmin(int id, String nombre) { }
    public record PermisoAdmin(int id, String nombre, String descripcion) { }
    public record CuentaAdmin(long id, String nombre, String estado, int rolId, String rolNombre) { }
    public record RegistroAdmin(int id, String responsable, Integer afectadoId, String afectado,
            String descripcion, java.time.LocalDateTime fechaHora) { }
}
