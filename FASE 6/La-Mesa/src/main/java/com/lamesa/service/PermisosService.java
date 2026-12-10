package com.lamesa.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/** Cambios administrativos de rol y permisos sobre el motor RBAC existente. */
@Service
@Profile("mysql")
public class PermisosService {
    private static final int MAX_PERMISOS_POR_SOLICITUD = 256;

    private final JdbcTemplate jdbc;
    private final AuditService auditoria;
    private final SesionesService sesiones;

    public PermisosService(JdbcTemplate jdbc, AuditService auditoria, SesionesService sesiones) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.sesiones = sesiones;
    }

    @PreAuthorize("hasRole('ADMINISTRADOR') and hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    public void cambiarPermisos(int rol, List<Integer> permisos) {
        if (rol <= 0) {
            throw new IllegalArgumentException("Rol o permisos inválidos.");
        }
        List<Integer> lista = permisos == null ? List.of() : new ArrayList<>(permisos);
        if (lista.size() > MAX_PERMISOS_POR_SOLICITUD
                || lista.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(lista).size() != lista.size()) {
            throw new IllegalArgumentException("Rol o permisos inválidos.");
        }
        Set<Integer> seleccion = Set.copyOf(lista);

        boolean cambio = Boolean.TRUE.equals(auditoria.comoResponsable(() -> {
            var roles = jdbc.queryForList("SELECT id_rol FROM roles WHERE id_rol=? FOR UPDATE", Integer.class, rol);
            if (roles.isEmpty()) {
                throw new IllegalArgumentException("Rol o permisos inválidos.");
            }
            var existentes = new HashSet<>(jdbc.queryForList("SELECT id_permiso FROM permisos", Integer.class));
            if (!existentes.containsAll(seleccion)) {
                throw new IllegalArgumentException("Rol o permisos inválidos.");
            }

            var actuales = new HashSet<>(jdbc.queryForList(
                "SELECT id_permiso FROM roles_permisos WHERE id_rol=?", Integer.class, rol));
            actuales.stream().filter(id -> !seleccion.contains(id))
                .forEach(id -> jdbc.update("DELETE FROM roles_permisos WHERE id_rol=? AND id_permiso=?", rol, id));
            seleccion.stream().filter(id -> !actuales.contains(id))
                .forEach(id -> jdbc.update("INSERT INTO roles_permisos(id_rol,id_permiso) VALUES(?,?)", rol, id));
            return !actuales.equals(seleccion);
        }));

        if (cambio) {
            jdbc.queryForList("SELECT id_usuario FROM usuarios WHERE id_rol=?", Long.class, rol)
                .forEach(sesiones::invalidar);
        }
    }

    @PreAuthorize("hasRole('ADMINISTRADOR') and hasAuthority('GESTIONAR_USUARIOS_ROLES')")
    public void cambiarCuenta(long usuario, int rol, String estado) {
        if (usuario <= 0 || usuario > Integer.MAX_VALUE || rol <= 0
                || !("ACTIVO".equals(estado) || "INACTIVO".equals(estado))) {
            throw new IllegalArgumentException("Estado, rol o cuenta inválidos.");
        }

        boolean cambio = Boolean.TRUE.equals(auditoria.comoResponsable(() -> {
            var roles = jdbc.queryForList(
                "SELECT id_rol FROM roles WHERE id_rol=? AND nombre IN ('CLIENTE','RECEPCIONISTA','ADMINISTRADOR')",
                Integer.class, rol);
            var cuentas = jdbc.query(
                "SELECT id_rol,estado FROM usuarios WHERE id_usuario=? FOR UPDATE",
                (rs, fila) -> new CuentaActual(rs.getInt("id_rol"), rs.getString("estado")), usuario);
            if (roles.isEmpty() || cuentas.isEmpty()) {
                throw new IllegalArgumentException("Estado, rol o cuenta inválidos.");
            }

            CuentaActual actual = cuentas.getFirst();
            boolean modificado = actual.rolId() != rol || !estado.equals(actual.estado());
            if (modificado) {
                jdbc.update("UPDATE usuarios SET id_rol=?,estado=? WHERE id_usuario=?", rol, estado, usuario);
                if (!estado.equals(actual.estado())) {
                    jdbc.update("CALL sp_registrar_cambio(?,?)", usuario, "Estado de cuenta cambiado a " + estado);
                }
            }
            return modificado;
        }));

        if (cambio) {
            sesiones.invalidar(usuario);
        }
    }

    private record CuentaActual(int rolId, String estado) { }
}
