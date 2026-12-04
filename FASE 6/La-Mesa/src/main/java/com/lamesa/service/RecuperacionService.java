package com.lamesa.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

@Service @Profile("mysql")
public class RecuperacionService {
    private final JdbcTemplate jdbc;private final Clock reloj;private final byte[] secreto;
    private final BCryptPasswordEncoder encoder;private final CorreoRecuperacionService correo;private final SesionesService sesiones;
    private final SecureRandom random=new SecureRandom();private final int minutos,intentos,solicitudes,cooldown,origenLimite;
    public RecuperacionService(JdbcTemplate jdbc,Clock reloj,BCryptPasswordEncoder encoder,CorreoRecuperacionService correo,SesionesService sesiones,
        @Value("${RECOVERY_SECRET}") String secreto,@Value("${la-mesa.iam.recuperacion-minutos:15}") int minutos,
        @Value("${la-mesa.iam.recuperacion-intentos:5}") int intentos,@Value("${la-mesa.iam.recuperacion-solicitudes-hora:5}") int solicitudes,
        @Value("${la-mesa.iam.recuperacion-espera-segundos:60}") int cooldown,@Value("${la-mesa.iam.recuperacion-origen-hora:20}") int origenLimite) {
        if(!secreto.matches("[a-fA-F0-9]{64,}"))throw new IllegalStateException("RECOVERY_SECRET requiere al menos 32 bytes hexadecimales independientes");
        this.jdbc=jdbc;this.reloj=reloj;this.encoder=encoder;this.correo=correo;this.sesiones=sesiones;this.secreto=HexFormat.of().parseHex(secreto);
        this.minutos=minutos;this.intentos=intentos;this.solicitudes=solicitudes;this.cooldown=cooldown;this.origenLimite=origenLimite;
    }
    private byte[] hmac(String tipo,String valor) {
        try {var mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secreto,"HmacSHA256"));return mac.doFinal((tipo+"\0"+valor).getBytes(StandardCharsets.UTF_8));}
        catch(GeneralSecurityException e){throw new IllegalStateException(e);}
    }
    private LocalDateTime ahora(){return LocalDateTime.now(reloj);}
    private LocalDateTime fecha(Object v){return v instanceof java.sql.Timestamp t?t.toLocalDateTime():(LocalDateTime)v;}
    private void bloquear(byte[] clave) {
        jdbc.update("INSERT IGNORE INTO limites_recuperacion(clave) VALUES(?)",clave);
        jdbc.queryForList("SELECT clave FROM limites_recuperacion WHERE clave=? FOR UPDATE",clave);
    }
    @Transactional public String solicitar(String email,String origen) {
        String id=UUID.randomUUID().toString();email=AuthService.correo(email);
        // La collation académica ignora acentos: limitar por el correo canónico evita alias de la misma cuenta.
        var identificados=jdbc.queryForList("SELECT id_usuario,correo FROM usuarios WHERE correo=? AND estado='ACTIVO'",email);
        if(!identificados.isEmpty())email=(String)identificados.getFirst().get("correo");
        byte[] cuenta=hmac("correo",email), ip=hmac("origen",origen);
        bloquear(ip);
        if(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE origen_hmac=? AND creado>?",Integer.class,ip,ahora().minusHours(1))>=origenLimite)return id;
        bloquear(cuenta);
        var ultimas=jdbc.queryForList("SELECT creado FROM recuperaciones_acceso WHERE correo_hmac=? ORDER BY creado DESC LIMIT 1",cuenta);
        if(!ultimas.isEmpty() && fecha(ultimas.getFirst().get("creado")).isAfter(ahora().minusSeconds(cooldown)))return id;
        if(jdbc.queryForObject("SELECT COUNT(*) FROM recuperaciones_acceso WHERE correo_hmac=? AND creado>?",Integer.class,cuenta,ahora().minusHours(1))>=solicitudes)return id;
        Long usuario=identificados.isEmpty()?null:((Number)identificados.getFirst().get("id_usuario")).longValue();
        String codigo=String.format(Locale.ROOT,"%06d",random.nextInt(1_000_000));
        jdbc.update("UPDATE recuperaciones_acceso SET usado=TRUE WHERE correo_hmac=? AND usado=FALSE",cuenta);
        jdbc.update("INSERT INTO recuperaciones_acceso(id,id_usuario,correo_hmac,origen_hmac,codigo_hmac,creado,valido_hasta) VALUES(?,?,?,?,?,?,?)",
            id,usuario,cuenta,ip,hmac("codigo",id+":"+codigo),ahora(),ahora().plusMinutes(minutos));
        String destinatario=email;
        if(usuario!=null)TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            @Override public void afterCommit(){
                try{correo.enviar(id,destinatario,codigo,minutos);}catch(org.springframework.core.task.TaskRejectedException e){org.slf4j.LoggerFactory.getLogger(getClass()).warn("Cola de correo temporalmente llena");}
            }
        });
        return id;
    }
    private boolean verdadero(Object v) { return Boolean.TRUE.equals(v) || v instanceof Number n && n.intValue()!=0; }
    private boolean disponible(Map<String,Object> fila) {
        return !verdadero(fila.get("usado")) && fecha(fila.get("valido_hasta")).isAfter(ahora())
            && ((Number)fila.get("intentos")).intValue()<intentos;
    }
    @Transactional public Optional<String> verificar(String id,String codigo) {
        if(id==null || codigo==null || !codigo.matches("[0-9]{6}"))return Optional.empty();
        var filas=jdbc.queryForList("SELECT * FROM recuperaciones_acceso WHERE id=? FOR UPDATE",id);
        if(filas.isEmpty())return Optional.empty();var f=filas.getFirst();
        if(!disponible(f) || verdadero(f.get("verificado")))return Optional.empty();
        jdbc.update("UPDATE recuperaciones_acceso SET intentos=intentos+1 WHERE id=?",id);
        if(f.get("id_usuario")==null || !MessageDigest.isEqual((byte[])f.get("codigo_hmac"),hmac("codigo",id+":"+codigo)))return Optional.empty();
        byte[] token=new byte[32];random.nextBytes(token);String concesion=HexFormat.of().formatHex(token);
        jdbc.update("UPDATE recuperaciones_acceso SET verificado=TRUE,concesion_hmac=? WHERE id=?",hmac("concesion",concesion),id);
        return Optional.of(concesion);
    }
    @Transactional public boolean completar(String id,String concesion,String nueva,String confirmacion) {
        if(id==null || concesion==null || !com.lamesa.validation.PoliticaContrasena.valida(nueva) || !nueva.equals(confirmacion))return false;
        var filas=jdbc.queryForList("SELECT * FROM recuperaciones_acceso WHERE id=? FOR UPDATE",id);
        if(filas.isEmpty())return false;var f=filas.getFirst();
        // El último intento válido también puede completar; ya no hay verificaciones posteriores.
        if(verdadero(f.get("usado")) || !fecha(f.get("valido_hasta")).isAfter(ahora()) || !verdadero(f.get("verificado")) || f.get("id_usuario")==null
            || !MessageDigest.isEqual((byte[])f.get("concesion_hmac"),hmac("concesion",concesion)))return false;
        long usuario=((Number)f.get("id_usuario")).longValue();
        int actualizado=jdbc.update("UPDATE usuarios SET contrasena_hash=?,intentos_fallidos=0,bloqueado_hasta=NULL WHERE id_usuario=? AND estado='ACTIVO'",encoder.encode(nueva),usuario);
        if(actualizado!=1)return false;
        jdbc.update("UPDATE recuperaciones_acceso SET usado=TRUE,concesion_hmac=NULL WHERE id_usuario=?",usuario);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){@Override public void afterCommit(){sesiones.invalidar(usuario);}});
        return true;
    }
}
