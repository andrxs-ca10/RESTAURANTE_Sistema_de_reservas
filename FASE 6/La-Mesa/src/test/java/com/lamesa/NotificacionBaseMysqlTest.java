package com.lamesa;

import com.lamesa.dto.CrearReservaForm;
import com.lamesa.dto.ReservaResumen;
import com.lamesa.repository.UsuarioRepository;
import com.lamesa.security.UsuarioAutenticado;
import com.lamesa.service.ReservaService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.fail;

/**
 * Ayudantes comunes de B12. La entrega ocurre después de un commit real, por lo que estas pruebas confirman datos:
 * usan clientes y mesas nuevos y, al terminar, cancelan sus reservas y desactivan sus mesas para no alterar la
 * disponibilidad de otras pruebas ni el historial de las cuentas de demostración.
 */
abstract class NotificacionBaseMysqlTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarios;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired Clock reloj;
    @Autowired ReservaService reservas;
    @Autowired PlatformTransactionManager transacciones;
    final List<Integer> mesasCreadas = new ArrayList<>();

    @AfterEach void restaurarDatosCompartidos() {
        SecurityContextHolder.clearContext();
        for (int mesa : mesasCreadas) {
            jdbc.update("UPDATE reservas SET estado='CANCELADA' WHERE id_mesa=? AND estado IN ('PENDIENTE','CONFIRMADA')", mesa);
            jdbc.update("UPDATE mesas SET estado='INACTIVA' WHERE id_mesa=?", mesa);
        }
    }

    long cliente() {
        String correo = "notificacion-" + UUID.randomUUID() + "@test.test";
        String telefono = Long.toString(ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L));
        jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) SELECT ?,?,?,?,id_rol FROM roles WHERE nombre='CLIENTE'",
            "Cliente Notificaciones", correo, telefono, encoder.encode("Clave-" + UUID.randomUUID()));
        return jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo=?", Long.class, correo);
    }
    String correo(long cliente) { return jdbc.queryForObject("SELECT correo FROM usuarios WHERE id_usuario=?", String.class, cliente); }

    int mesa() {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,4,'Fixture B12','LIBRE')", numero);
        int id = jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
        mesasCreadas.add(id);
        return id;
    }

    void como(long cliente) {
        var u = new UsuarioAutenticado(usuarios.porId(cliente).orElseThrow(), reloj);
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(u, null, u.getAuthorities()));
    }

    CrearReservaForm formulario(int mesa) {
        var form = new CrearReservaForm();
        form.setIdMesa(mesa);
        form.setFecha(LocalDate.now(reloj.withZone(ZoneId.of("America/Bogota"))).plusDays(30));
        form.setHoraInicio(LocalTime.of(13, 0));
        form.setHoraFin(LocalTime.of(14, 0));
        form.setPersonas(2);
        return form;
    }

    /** Crea la reserva con ReservaService en una transacción propia que se confirma. */
    ReservaResumen crearConfirmando(long cliente, int mesa) {
        como(cliente);
        return new TransactionTemplate(transacciones).execute(estado -> reservas.crear(formulario(mesa)));
    }

    <T> T enTransaccion(java.util.function.Function<TransactionStatus, T> accion) {
        return new TransactionTemplate(transacciones).execute(accion::apply);
    }

    long notificacionDe(long idReserva) {
        return jdbc.queryForObject("SELECT id_notificacion FROM notificaciones WHERE id_reserva=?", Long.class, idReserva);
    }
    String estadoEnvio(long idNotificacion) {
        return jdbc.queryForObject("SELECT estado_envio FROM notificaciones WHERE id_notificacion=?", String.class, idNotificacion);
    }

    static void esperar(String descripcion, BooleanSupplier condicion) throws InterruptedException {
        long limite = System.nanoTime() + 8_000_000_000L;
        while (System.nanoTime() < limite) {
            if (condicion.getAsBoolean()) return;
            Thread.sleep(50);
        }
        fail("No se cumplió a tiempo: " + descripcion);
    }
}
