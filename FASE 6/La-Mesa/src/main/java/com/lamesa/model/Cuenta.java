package com.lamesa.model;

import java.time.LocalDateTime;
import java.util.List;

public record Cuenta(long id, String nombre, String correo, String telefono, String hash,
                     String estado, String rol, LocalDateTime bloqueo, List<String> permisos) {
    public boolean activa() { return "ACTIVO".equals(estado); }
    public boolean bloqueada(java.time.Clock reloj) { return bloqueo != null && bloqueo.isAfter(LocalDateTime.now(reloj)); }
}
