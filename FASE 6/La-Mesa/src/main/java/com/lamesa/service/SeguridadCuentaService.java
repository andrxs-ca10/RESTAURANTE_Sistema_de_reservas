package com.lamesa.service;

import java.time.*;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Profile("mysql")
public class SeguridadCuentaService {
    private final JdbcTemplate jdbc; private final Clock reloj;
    private final int limite,minutos;
    public SeguridadCuentaService(JdbcTemplate jdbc,Clock reloj,@Value("${la-mesa.iam.intentos:5}") int limite,@Value("${la-mesa.iam.bloqueo-minutos:15}") int minutos) {
        this.jdbc=jdbc;this.reloj=reloj;this.limite=limite;this.minutos=minutos;
    }
    @Transactional public void fallo(String correo) {
        if(correo==null || correo.length()>120)return;
        var filas=jdbc.queryForList("SELECT id_usuario,intentos_fallidos,bloqueado_hasta,estado FROM usuarios WHERE correo=? FOR UPDATE",correo.strip().toLowerCase(Locale.ROOT));
        if(filas.isEmpty())return;
        var f=filas.getFirst();if(!"ACTIVO".equals(f.get("estado")))return;
        Object valorBloqueo=f.get("bloqueado_hasta");
        LocalDateTime bloqueo=valorBloqueo instanceof java.sql.Timestamp t?t.toLocalDateTime():(LocalDateTime)valorBloqueo;
        var ahora=LocalDateTime.now(reloj);
        if(bloqueo!=null && bloqueo.isAfter(ahora))return;
        int intentos=bloqueo!=null?1:((Number)f.get("intentos_fallidos")).intValue()+1;
        jdbc.update("UPDATE usuarios SET intentos_fallidos=?,bloqueado_hasta=? WHERE id_usuario=?",intentos,intentos>=limite?ahora.plusMinutes(minutos):null,f.get("id_usuario"));
    }
    @Transactional public void exito(long id) {
        jdbc.update("UPDATE usuarios SET intentos_fallidos=0,bloqueado_hasta=NULL WHERE id_usuario=?",id);
    }
}
