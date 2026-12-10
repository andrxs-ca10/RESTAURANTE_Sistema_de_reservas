package com.lamesa;

import com.lamesa.dto.CrearMesaForm;
import com.lamesa.dto.EditarMesaForm;
import com.lamesa.exception.DatoDuplicadoException;
import com.lamesa.repository.MesaRepository;
import com.lamesa.service.MesaService;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

/**
 * Pruebas de carrera de B06 sobre MySQL aislado. Reutilizan y restauran mesas
 * existentes para no requerir DELETE ni alterar los permisos del usuario web.
 */
@SpringBootTest
@ActiveProfiles({"mysql", "dev"})
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
    named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class GestionMesasConcurrenciaMysqlTest {
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

    @Autowired JdbcTemplate jdbc;
    @Autowired MesaService servicio;
    @MockitoSpyBean MesaRepository mesas;

    private final Map<Integer, Integer> numerosOriginales = new LinkedHashMap<>();
    private Integer mesaReducidaId;
    private Integer capacidadOriginal;
    private Integer mesaReservaId;
    private LocalDate fechaReservaTemporal;

    @AfterEach
    void restaurarFixtures() {
        SecurityContextHolder.clearContext();
        if (mesaReservaId != null && fechaReservaTemporal != null) {
            jdbc.update("UPDATE reservas SET estado = 'CANCELADA' "
                    + "WHERE id_mesa = ? AND fecha = ? AND estado IN ('PENDIENTE', 'CONFIRMADA')",
                mesaReservaId, java.sql.Date.valueOf(fechaReservaTemporal));
        }
        if (mesaReducidaId != null && capacidadOriginal != null) {
            jdbc.update("UPDATE mesas SET capacidad = ? WHERE id_mesa = ?", capacidadOriginal, mesaReducidaId);
        }
        numerosOriginales.forEach((idMesa, numero) ->
            jdbc.update("UPDATE mesas SET numero = ? WHERE id_mesa = ?", numero, idMesa));
    }

    @Test
    void altaSimultaneaConNumeroYaRegistradoSeRechazaSinFilasDuplicadas() throws Exception {
        int numero = 1;

        List<Boolean> guardadas = competir(
            () -> comoRecepcionista(() -> crear(numero, "Alta duplicada concurrente A")),
            () -> comoRecepcionista(() -> crear(numero, "Alta duplicada concurrente B")));

        assertThat(guardadas).containsExactlyInAnyOrder(false, false);
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM mesas WHERE numero = ?", Integer.class, numero)).isEqualTo(1);
    }

    @Test
    void numeroDuplicadoEnEdicionesSimultaneasConservaUnSoloGanador() throws Exception {
        MesaOriginal primera = mesaPorNumero(1);
        MesaOriginal segunda = mesaPorNumero(2);
        numerosOriginales.put(primera.id(), primera.numero());
        numerosOriginales.put(segunda.id(), segunda.numero());
        int numeroDestino = numeroLibre();

        List<Boolean> guardadas = competir(
            () -> comoRecepcionista(() -> editar(primera, numeroDestino)),
            () -> comoRecepcionista(() -> editar(segunda, numeroDestino)));

        assertThat(guardadas).containsExactlyInAnyOrder(true, false);
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM mesas WHERE numero = ?", Integer.class, numeroDestino)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM mesas WHERE id_mesa IN (?, ?) AND numero = ?",
            Integer.class, primera.id(), segunda.id(), numeroDestino)).isEqualTo(1);
    }

    @Test
    void reduccionConcurrenteYReservaActivaSeSerializanSinCapacidadIncompatible() throws Exception {
        MesaOriginal mesa = mesaDisponibleParaPrueba();
        mesaReducidaId = mesa.id();
        capacidadOriginal = mesa.capacidad();
        mesaReservaId = mesa.id();
        fechaReservaTemporal = LocalDate.now(ZONA_BOGOTA).plusDays(30);
        int idCliente = jdbc.queryForObject(
            "SELECT id_usuario FROM usuarios WHERE correo = 'ana.torres@correo.test'", Integer.class);

        var bloqueoAdquirido = new CountDownLatch(1);
        var permitirEdicion = new CountDownLatch(1);
        var reservaIniciada = new CountDownLatch(1);
        var reservaTerminada = new CountDownLatch(1);
        var errorReserva = new AtomicReference<Throwable>();
        doAnswer(invocacion -> {
            @SuppressWarnings("unchecked")
            Optional<com.lamesa.dto.MesaVista> resultado =
                (Optional<com.lamesa.dto.MesaVista>) invocacion.callRealMethod();
            if (invocacion.getArgument(0, Integer.class) == mesa.id()) {
                bloqueoAdquirido.countDown();
                if (!permitirEdicion.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("La prueba no liberó el bloqueo de la mesa a tiempo.");
                }
            }
            return resultado;
        }).when(mesas).porIdParaEditar(mesa.id());

        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        try {
            Future<?> edicion = ejecutor.submit(() -> comoRecepcionista(() -> {
                EditarMesaForm form = formularioEdicion(mesa, mesa.numero(), 2);
                servicio.editar(mesa.id(), form);
                return null;
            }));

            assertThat(bloqueoAdquirido.await(10, TimeUnit.SECONDS)).isTrue();
            Future<Boolean> reserva = ejecutor.submit(() -> {
                reservaIniciada.countDown();
                try {
                    jdbc.update("INSERT INTO reservas(id_cliente, id_mesa, fecha, hora_inicio, hora_fin, "
                            + "numero_personas, estado) VALUES (?, ?, ?, '13:00:00', '14:00:00', 4, 'CONFIRMADA')",
                        idCliente, mesa.id(), java.sql.Date.valueOf(fechaReservaTemporal));
                    return true;
                } catch (DataAccessException excepcion) {
                    errorReserva.set(excepcion);
                    return false;
                } finally {
                    reservaTerminada.countDown();
                }
            });

            assertThat(reservaIniciada.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(reservaTerminada.await(200, TimeUnit.MILLISECONDS)).isFalse();
            permitirEdicion.countDown();

            edicion.get(15, TimeUnit.SECONDS);
            assertThat(reserva.get(15, TimeUnit.SECONDS)).isFalse();
            assertThat(esReglaMySql(errorReserva.get())).isTrue();
            assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservas WHERE id_mesa = ? AND fecha = ? "
                    + "AND estado IN ('PENDIENTE', 'CONFIRMADA')",
                Integer.class, mesa.id(), java.sql.Date.valueOf(fechaReservaTemporal))).isZero();
            assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM reservas r JOIN mesas m ON m.id_mesa = r.id_mesa "
                    + "WHERE r.id_mesa = ? AND r.estado IN ('PENDIENTE', 'CONFIRMADA') "
                    + "AND TIMESTAMP(r.fecha, r.hora_fin) > NOW() AND r.numero_personas > m.capacidad",
                Integer.class, mesa.id())).isZero();
        } finally {
            permitirEdicion.countDown();
            ejecutor.shutdownNow();
            ejecutor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private boolean crear(int numero, String ubicacion) {
        CrearMesaForm form = new CrearMesaForm();
        form.setNumero(numero);
        form.setCapacidad(4);
        form.setUbicacion(ubicacion);
        try {
            servicio.crear(form);
            return true;
        } catch (DatoDuplicadoException duplicado) {
            return false;
        }
    }

    private boolean editar(MesaOriginal mesa, int numero) {
        try {
            servicio.editar(mesa.id(), formularioEdicion(mesa, numero, mesa.capacidad()));
            return true;
        } catch (DatoDuplicadoException duplicado) {
            return false;
        }
    }

    private EditarMesaForm formularioEdicion(MesaOriginal mesa, int numero, int capacidad) {
        EditarMesaForm form = new EditarMesaForm();
        form.setNumero(numero);
        form.setCapacidad(capacidad);
        form.setUbicacion(mesa.ubicacion());
        return form;
    }

    private MesaOriginal mesaPorNumero(int numero) {
        return jdbc.queryForObject("SELECT id_mesa, numero, capacidad, ubicacion FROM mesas WHERE numero = ?",
            (fila, numeroFila) -> new MesaOriginal(fila.getInt("id_mesa"), fila.getInt("numero"),
                fila.getInt("capacidad"), fila.getString("ubicacion")), numero);
    }

    private MesaOriginal mesaDisponibleParaPrueba() {
        return jdbc.query("SELECT m.id_mesa, m.numero, m.capacidad, m.ubicacion FROM mesas m "
                + "WHERE m.capacidad >= 4 AND m.estado IN ('LIBRE', 'RESERVADA', 'OCUPADA') "
                + "AND NOT EXISTS (SELECT 1 FROM reservas r WHERE r.id_mesa = m.id_mesa "
                + "AND r.estado IN ('PENDIENTE', 'CONFIRMADA') AND TIMESTAMP(r.fecha, r.hora_fin) > NOW()) "
                + "ORDER BY m.numero LIMIT 1",
            (fila, numeroFila) -> new MesaOriginal(fila.getInt("id_mesa"), fila.getInt("numero"),
                fila.getInt("capacidad"), fila.getString("ubicacion")))
            .stream().findFirst().orElseThrow(
                () -> new IllegalStateException("No se encontró una mesa de prueba sin reservas activas."));
    }

    private int numeroLibre() {
        for (int intento = 0; intento < 100; intento++) {
            int numero = ThreadLocalRandom.current().nextInt(1_500_000_000, 2_000_000_000);
            Integer existentes = jdbc.queryForObject(
                "SELECT COUNT(*) FROM mesas WHERE numero = ?", Integer.class, numero);
            if (existentes != null && existentes == 0) return numero;
        }
        throw new IllegalStateException("No se encontró un número de mesa libre para la prueba.");
    }

    private <T> T comoRecepcionista(Callable<T> operacion) throws Exception {
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
            "B06-concurrencia", null,
            AuthorityUtils.createAuthorityList("ROLE_RECEPCIONISTA", "GESTIONAR_MESAS")));
        SecurityContextHolder.setContext(contexto);
        try {
            return operacion.call();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private <T> List<T> competir(Callable<T> primera, Callable<T> segunda) throws Exception {
        CountDownLatch listas = new CountDownLatch(2);
        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        try {
            Future<T> futuroPrimero = ejecutor.submit(() -> ejecutarTrasBarrera(primera, listas, inicio));
            Future<T> futuroSegundo = ejecutor.submit(() -> ejecutarTrasBarrera(segunda, listas, inicio));
            assertThat(listas.await(10, TimeUnit.SECONDS)).isTrue();
            inicio.countDown();
            return List.of(futuroPrimero.get(15, TimeUnit.SECONDS), futuroSegundo.get(15, TimeUnit.SECONDS));
        } finally {
            inicio.countDown();
            ejecutor.shutdownNow();
            ejecutor.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    private <T> T ejecutarTrasBarrera(Callable<T> operacion, CountDownLatch listas, CountDownLatch inicio)
        throws Exception {
        listas.countDown();
        if (!inicio.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("La barrera de concurrencia no fue liberada.");
        }
        return operacion.call();
    }

    private boolean esReglaMySql(Throwable error) {
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && sql.getErrorCode() == 1644
                && "45000".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private record MesaOriginal(int id, int numero, int capacidad, String ubicacion) { }
}
