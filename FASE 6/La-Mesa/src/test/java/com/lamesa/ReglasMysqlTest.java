package com.lamesa;

import java.sql.*;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;

/** Se ejecuta únicamente contra el contenedor independiente la-mesa-mysql-it. */
@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named="LA_MESA_DB_RULES", matches="true")
class ReglasMysqlTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    LocalDate futuro() { return LocalDate.now(java.time.ZoneId.of("America/Bogota")).plusDays(20); }
    int cliente() { return jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'",Integer.class); }
    int mesa(int numero) { return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?",Integer.class,numero); }
    int reservar(int mesa,String inicio,String fin,int personas) {
        jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,?,?,?,?)",cliente(),mesa,futuro(),inicio,fin,personas);
        return jdbc.queryForObject("SELECT MAX(id_reserva) FROM reservas WHERE id_cliente=?",Integer.class,cliente());
    }
    void rechaza(Runnable accion) {
        var e=catchThrowableOfType(org.springframework.dao.DataAccessException.class,accion::run);
        assertThat(e).isNotNull();assertThat(e.getMostSpecificCause()).isInstanceOf(SQLException.class);
        assertThat(((SQLException)e.getMostSpecificCause()).getErrorCode()).isIn(1062,3819,1644,1452);
    }

    @Test @Transactional void unicidadCorreoTelefonoMesaYCapacidadPositiva() {
        rechaza(() -> jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT nombre,correo,'3999999999',contrasena_hash,id_rol FROM usuarios WHERE correo='ana.torres@correo.test'"));
        rechaza(() -> jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT nombre,'duplicado@test.test',telefono,contrasena_hash,id_rol FROM usuarios WHERE correo='ana.torres@correo.test'"));
        rechaza(() -> jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion) VALUES(1,2,'prueba')"));
        rechaza(() -> jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion) VALUES(99990,0,'prueba')"));
    }

    @Test @Transactional void validaCapacidadHorarioAnticipacionYMesasFueraServicio() {
        rechaza(() -> reservar(mesa(1),"13:00","14:00",99));
        rechaza(() -> reservar(mesa(1),"09:00","10:00",2));
        rechaza(() -> reservar(mesa(7),"13:00","14:00",2));
        jdbc.update("UPDATE mesas SET estado='INACTIVA' WHERE numero=1");
        rechaza(() -> reservar(mesa(1),"13:00","14:00",2));
        rechaza(() -> jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,CURRENT_DATE - INTERVAL 1 DAY,'13:00','14:00',2)",cliente(),mesa(2)));
    }

    @Test @Transactional void conflictoContiguidadCodigoCancelacionHistorialYTransiciones() {
        int id=reservar(mesa(3),"13:00","14:00",2);
        String codigo=jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?",String.class,id);
        assertThat(codigo).startsWith("RES-");
        rechaza(() -> reservar(mesa(3),"13:30","14:30",2));
        int contigua=reservar(mesa(3),"14:00","15:00",2);
        assertThat(jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?",String.class,contigua)).isNotEqualTo(codigo);
        jdbc.update("UPDATE reservas SET estado='CANCELADA' WHERE id_reserva=?",id);
        assertThat(jdbc.queryForList("CALL sp_mesas_disponibles(?,?,?,?)",futuro(),"13:00","14:00",2))
            .anySatisfy(m -> assertThat(((Number)m.get("id_mesa")).intValue()).isEqualTo(mesa(3)));
        reservar(mesa(3),"13:00","14:00",2);
        rechaza(() -> jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_reserva=?",id));
        var prohibida=catchThrowableOfType(org.springframework.dao.DataAccessException.class,() -> jdbc.update("DELETE FROM reservas WHERE id_reserva=?",id));
        assertThat(prohibida).isNotNull();assertThat(((SQLException)prohibida.getMostSpecificCause()).getErrorCode()).isEqualTo(1142);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_reserva=?",Integer.class,id)).isEqualTo(1);
    }

    @Test @Transactional void modificaReubicaYRevalida() {
        int id=reservar(mesa(1),"13:00","14:00",2);
        reservar(mesa(2),"13:00","14:00",2);
        rechaza(() -> jdbc.update("UPDATE reservas SET id_mesa=? WHERE id_reserva=?",mesa(2),id));
        jdbc.update("UPDATE reservas SET id_mesa=?,hora_inicio='15:00',hora_fin='16:00' WHERE id_reserva=?",mesa(2),id);
        assertThat(jdbc.queryForObject("SELECT id_mesa FROM reservas WHERE id_reserva=?",Integer.class,id)).isEqualTo(mesa(2));
        rechaza(() -> jdbc.update("UPDATE reservas SET numero_personas=99 WHERE id_reserva=?",id));
        jdbc.update("CALL sp_sincronizar_estados_mesas()");
    }

    @Test @Transactional void permisosOriginalesYAuditoriaExigenResponsable() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM permisos",Integer.class)).isEqualTo(9);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM roles_permisos",Integer.class)).isEqualTo(17);
        int id=cliente();
        rechaza(() -> jdbc.update("UPDATE usuarios SET id_rol=(SELECT id_rol FROM roles WHERE nombre='RECEPCIONISTA') WHERE id_usuario=?",id));
        jdbc.execute("SET @usuario_actual=(SELECT id_usuario FROM usuarios WHERE correo='admin@restaurante.test')");
        try {
            jdbc.update("UPDATE usuarios SET id_rol=(SELECT id_rol FROM roles WHERE nombre='RECEPCIONISTA') WHERE id_usuario=?",id);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM registros_cambio WHERE id_usuario_afectado=?",Integer.class,id)).isPositive();
        } finally { jdbc.execute("SET @usuario_actual=NULL"); }
    }

    @Test void concurrenciaDosConexionesSoloUnaReserva() throws Exception {
        assertThat(System.getenv("DB_URL")).contains(":3326/");
        int numero=100000+ThreadLocalRandom.current().nextInt(100000000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion) VALUES(?,4,'Integración aislada')",numero);
        int mesa=mesa(numero), usuario=cliente();
        var salida=new CountDownLatch(1);
        Callable<Boolean> intento=() -> {
            try(var c=dataSource.getConnection()) {
                c.setAutoCommit(false);
                salida.await(10,TimeUnit.SECONDS);
                try(var p=c.prepareStatement("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,?,?,?,?)")) {
                    p.setInt(1,usuario);p.setInt(2,mesa);p.setObject(3,futuro());p.setString(4,"13:00");p.setString(5,"14:00");p.setInt(6,2);
                    p.executeUpdate();c.commit();return true;
                } catch(SQLException e) {
                    c.rollback();
                    assertThat(e.getSQLState()).isIn("45000","40001");return false;
                }
            }
        };
        try(var pool=Executors.newFixedThreadPool(2)) {
            var uno=pool.submit(intento);var dos=pool.submit(intento);salida.countDown();
            assertThat(List.of(uno.get(20,TimeUnit.SECONDS),dos.get(20,TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,false);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND estado IN ('PENDIENTE','CONFIRMADA')",Integer.class,mesa)).isEqualTo(1);
    }
}
