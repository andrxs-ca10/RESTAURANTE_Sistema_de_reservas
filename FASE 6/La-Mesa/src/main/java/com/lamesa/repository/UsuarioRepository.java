package com.lamesa.repository;

import com.lamesa.model.Cuenta;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository @Profile("mysql")
public class UsuarioRepository {
    private final JdbcTemplate jdbc;
    public UsuarioRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public Optional<Cuenta> porCorreo(String correo) { return buscar("u.correo=?",correo); }
    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public Optional<Cuenta> porId(long id) { return buscar("u.id_usuario=?",id); }
    private Optional<Cuenta> buscar(String condicion,Object valor) {
        var cuentas=jdbc.query("SELECT u.*,r.nombre AS rol FROM usuarios u JOIN roles r ON r.id_rol=u.id_rol WHERE "+condicion,
            (rs,n) -> new Cuenta(rs.getLong("id_usuario"),rs.getString("nombre"),rs.getString("correo"),rs.getString("telefono"),rs.getString("contrasena_hash"),rs.getString("estado"),rs.getString("rol"),rs.getObject("bloqueado_hasta",java.time.LocalDateTime.class),java.util.List.of()),valor);
        return cuentas.stream().findFirst().map(c -> new Cuenta(c.id(),c.nombre(),c.correo(),c.telefono(),c.hash(),c.estado(),c.rol(),c.bloqueo(),
            jdbc.queryForList("SELECT p.nombre FROM usuarios u JOIN roles_permisos rp ON rp.id_rol=u.id_rol JOIN permisos p ON p.id_permiso=rp.id_permiso WHERE u.id_usuario=? ORDER BY p.nombre",String.class,c.id())));
    }
}
