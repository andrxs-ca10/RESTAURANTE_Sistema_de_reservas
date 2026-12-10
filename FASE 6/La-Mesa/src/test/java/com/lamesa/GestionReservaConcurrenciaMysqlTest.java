package com.lamesa;

import com.lamesa.dto.ModificarReservaForm;
import com.lamesa.exception.ReservaReglaException;
import com.lamesa.service.GestionReservaService;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import static org.assertj.core.api.Assertions.*;

/**
 * B11: concurrencia real (transacciones independientes confirmadas). Reutiliza los ayudantes y la limpieza de
 * NotificacionBaseMysqlTest: clientes y mesas nuevos; al terminar, reservas canceladas y mesas inactivas.
 */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@TestPropertySource(properties = "la-mesa.mail.modo=local")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class GestionReservaConcurrenciaMysqlTest extends NotificacionBaseMysqlTest {
    @Autowired GestionReservaService gestion;

    ModificarReservaForm hacia(int mesa, long idReservaBase, String inicio, String fin) {
        var base = formulario(mesa);
        var form = new ModificarReservaForm();
        form.setIdMesa(mesa);form.setFecha(base.getFecha());
        form.setHoraInicio(LocalTime.parse(inicio));form.setHoraFin(LocalTime.parse(fin));form.setPersonas(2);
        return form;
    }

    /** Ejecuta dos operaciones a la vez, cada una con la identidad de su titular. */
    List<Object> simultaneas(long clienteUno, Callable<Object> uno, long clienteDos, Callable<Object> dos) throws Exception {
        var barrera = new CyclicBarrier(2);
        var hilos = Executors.newFixedThreadPool(2);
        try {
            Future<Object> a = hilos.submit(() -> ejecutar(clienteUno, barrera, uno));
            Future<Object> b = hilos.submit(() -> ejecutar(clienteDos, barrera, dos));
            return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        } finally {
            hilos.shutdownNow();
        }
    }
    Object ejecutar(long cliente, CyclicBarrier barrera, Callable<Object> accion) {
        try {
            como(cliente);
            barrera.await(10, TimeUnit.SECONDS);
            return accion.call();
        } catch (Exception error) {
            return error;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test void dosModificacionesAlMismoHuecoSoloConfirmanUna() throws Exception {
        long c1 = cliente();long c2 = cliente();int destino = mesa();
        long r1 = crearConfirmando(c1, mesa()).idReserva();
        long r2 = crearConfirmando(c2, mesa()).idReserva();
        var resultados = simultaneas(c1, () -> gestion.modificarPropia(r1, hacia(destino, r1, "18:00", "19:00")),
                                     c2, () -> gestion.modificarPropia(r2, hacia(destino, r2, "18:30", "19:30")));
        assertThat(resultados.stream().filter(r -> r instanceof ReservaReglaException)).hasSize(1);
        assertThat(resultados.stream().filter(r -> r instanceof Exception)).allMatch(r -> r instanceof ReservaReglaException);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND estado IN ('PENDIENTE','CONFIRMADA')",
            Integer.class, destino)).isEqualTo(1);
    }

    @Test void modificarYCancelarALaVezSeSerializanSinEstadosInconsistentes() throws Exception {
        long c = cliente();int m = mesa();
        var creada = crearConfirmando(c, m);
        long id = creada.idReserva();
        var resultados = simultaneas(c, () -> gestion.modificarPropia(id, hacia(m, id, "18:00", "19:00")),
                                     c, () -> gestion.cancelarPropia(id));
        // La cancelación siempre se aplica; la modificación ocurre antes o es rechazada por el estado terminal.
        assertThat(resultados.get(1)).isNotInstanceOf(Exception.class);
        assertThat(resultados.get(0)).satisfiesAnyOf(r -> assertThat(r).isNotInstanceOf(Exception.class),
            r -> assertThat(r).isInstanceOf(ReservaReglaException.class));
        var fila = jdbc.queryForMap("SELECT estado, codigo_unico FROM reservas WHERE id_reserva=?", id);
        assertThat(fila.get("estado")).isEqualTo("CANCELADA");
        assertThat(fila.get("codigo_unico")).isEqualTo(creada.codigoUnico());
    }
}
