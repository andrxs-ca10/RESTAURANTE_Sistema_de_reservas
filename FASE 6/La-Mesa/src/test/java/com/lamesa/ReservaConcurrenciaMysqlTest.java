package com.lamesa;

import com.lamesa.exception.ReservaReglaException;
import com.lamesa.service.TraductorErroresReserva;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.SQLErrorCodeSQLExceptionTranslator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Pruebas SQL reales; no implementan ReservaService ni acreditan concurrencia HTTP. */
@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class ReservaConcurrenciaMysqlTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired PlatformTransactionManager manager;
    @Autowired TraductorErroresReserva traductor;
    static final AtomicInteger NUMEROS = new AtomicInteger(900_000_000 + java.util.concurrent.ThreadLocalRandom.current().nextInt(90_000_000));
    LocalDate dia;
    int cliente;
    static final String INSERTAR = "INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,?,?,?,2)";

    @BeforeEach void preparar() {
        dia = jdbc.queryForObject("SELECT CURRENT_DATE", LocalDate.class).plusDays(20);
        cliente = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Integer.class);
    }

    int mesa() {
        int numero = NUMEROS.incrementAndGet();
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion) VALUES(?,4,'Fixture B04 aislado')", numero);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    int reserva(int mesa, String inicio, String fin) {
        var key = new GeneratedKeyHolder();
        jdbc.update(c -> {
            var p = c.prepareStatement(INSERTAR, Statement.RETURN_GENERATED_KEYS);
            p.setInt(1, cliente);p.setInt(2, mesa);p.setObject(3, dia);p.setString(4, inicio);p.setString(5, fin);
            return p;
        }, key);
        return key.getKey().intValue();
    }
    String codigo(int id) { return jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, id); }
    int secuencia() { return jdbc.queryForObject("SELECT ultimo FROM secuencias_reserva WHERE id_secuencia=1", Integer.class); }
    int activas(int mesa, String inicio, String fin) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND fecha=? AND estado IN ('PENDIENTE','CONFIRMADA') AND hora_inicio<? AND hora_fin>?", Integer.class, mesa, dia, fin, inicio);
    }
    void insertar(Connection c, int mesa, String inicio, String fin) throws SQLException {
        try (var p = c.prepareStatement(INSERTAR)) {
            p.setInt(1, cliente);p.setInt(2, mesa);p.setObject(3, dia);p.setString(4, inicio);p.setString(5, fin);p.executeUpdate();
        }
    }
    static void ejecutar(Connection c, String sql, int id) throws SQLException {
        try (var p = c.prepareStatement(sql)) { p.setInt(1, id);p.executeUpdate(); }
    }
    static void bloquear(Connection c, int mesa) throws SQLException {
        try (var p = c.prepareStatement("SELECT id_mesa FROM mesas WHERE id_mesa=? FOR UPDATE")) {
            p.setInt(1, mesa);try (var filas = p.executeQuery()) { if (!filas.next()) throw new IllegalStateException("Falta fixture de mesa"); }
        }
    }
    Resultado rechazo(SQLException sql) {
        var traducido = new SQLErrorCodeSQLExceptionTranslator("MySQL").translate("prueba SQL B04", null, sql);
        if (traducido == null) traducido = new DataAccessResourceFailureException("Fallo de prueba SQL", sql);
        return new Resultado(false, sql.getErrorCode(), sql.getSQLState(), traductor.traducir(traducido));
    }
    record Resultado(boolean confirmada, int codigoSql, String estadoSql, RuntimeException publico) { }
    @FunctionalInterface interface AccionSql { void ejecutar(Connection c) throws Exception; }

    /** Sesión exclusiva de prueba: restaura timeout, aislamiento y autocommit al devolver la conexión. */
    final class Sesion implements AutoCloseable {
        final Connection c;
        final int timeoutAnterior;
        final int aislamientoAnterior;
        final boolean autoAnterior;
        Sesion() throws SQLException {
            c = dataSource.getConnection();
            try (var p = c.createStatement();var rs = p.executeQuery("SELECT @@session.innodb_lock_wait_timeout")) {
                rs.next();timeoutAnterior = rs.getInt(1);
            }
            aislamientoAnterior = c.getTransactionIsolation();autoAnterior = c.getAutoCommit();
            c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);c.setAutoCommit(false);timeout(3);
        }
        void timeout(int segundos) throws SQLException {
            try (var p = c.prepareStatement("SET SESSION innodb_lock_wait_timeout=?")) { p.setInt(1, segundos);p.execute(); }
        }
        @Override public void close() throws SQLException {
            try { c.rollback(); }
            finally {
                try { timeout(timeoutAnterior);c.setTransactionIsolation(aislamientoAnterior);c.setAutoCommit(autoAnterior); }
                finally { c.close(); }
            }
        }
    }
    List<Resultado> competir(AccionSql primera, AccionSql segunda) throws Exception {
        var listas = new CountDownLatch(2);var salida = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tareas = List.of(primera, segunda).stream().map(accion -> pool.submit(() -> {
                try (var sesion = new Sesion()) {
                    // Ambas transacciones establecen una foto anterior antes de cualquier escritura.
                    try (var p = sesion.c.createStatement();var rs = p.executeQuery("SELECT COUNT(*) FROM reservas")) { rs.next(); }
                    listas.countDown();
                    if (!salida.await(8, TimeUnit.SECONDS)) throw new IllegalStateException("Barrera de prueba agotada");
                    try {
                        accion.ejecutar(sesion.c);sesion.c.commit();
                        return new Resultado(true, 0, "", null);
                    } catch (SQLException error) { sesion.c.rollback();return rechazo(error); }
                }
            })).toList();
            try { assertThat(listas.await(8, TimeUnit.SECONDS)).isTrue(); }
            finally { salida.countDown(); }
            return List.of(tareas.get(0).get(15, TimeUnit.SECONDS), tareas.get(1).get(15, TimeUnit.SECONDS));
        }
    }
    void unaSolaOperacion(List<Resultado> resultados) {
        assertThat(resultados).extracting(Resultado::confirmada).containsExactlyInAnyOrder(true, false);
        Resultado rechazo = resultados.stream().filter(r -> !r.confirmada()).findFirst().orElseThrow();
        assertThat(rechazo.codigoSql()).isIn(1644, 1213, 1205);
        assertThat(rechazo.publico()).isInstanceOf(ReservaReglaException.class).hasNoCause();
    }

    @RepeatedTest(3) void insercionesConcurrentesConFotoAntiguaNoDuplicanReservas() throws Exception {
        int mesa = mesa(), antes = secuencia();
        var resultados = competir(c -> insertar(c, mesa, "13:00", "14:00"), c -> insertar(c, mesa, "13:30", "14:30"));
        unaSolaOperacion(resultados);
        assertThat(activas(mesa, "13:00", "14:30")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=?", Integer.class, mesa)).isEqualTo(1);
        assertThat(secuencia()).isEqualTo(antes + 1);
        assertThat(jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_mesa=?", String.class, mesa)).startsWith("RES-");
    }

    @Test @Transactional void intervalosContiguosSonCompatiblesYConservanCodigosDistintos() {
        int mesa = mesa();int a = reserva(mesa, "13:00", "14:00"), b = reserva(mesa, "14:00", "15:00");
        assertThat(activas(mesa, "13:00", "15:00")).isEqualTo(2);
        assertThat(codigo(a)).isNotEqualTo(codigo(b));
    }

    @Test void excepcionTraducidaConservaRollbackDeReservaSecuenciaYOtrasEscrituras() {
        int mesa = mesa(), antes = secuencia();
        var transaccion = new TransactionTemplate(manager);
        assertThatThrownBy(() -> transaccion.executeWithoutResult(status -> {
            reserva(mesa, "13:00", "14:00");
            jdbc.update("UPDATE mesas SET ubicacion='Cambio transaccional B04' WHERE id_mesa=?", mesa);
            try { jdbc.update("UPDATE mesas SET capacidad=0 WHERE id_mesa=?", mesa); }
            catch (DataAccessException error) { throw traductor.traducir(error); }
        })).isInstanceOfSatisfying(ReservaReglaException.class,
            e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.REGLA_NEGOCIO));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=?", Integer.class, mesa)).isZero();
        assertThat(secuencia()).isEqualTo(antes);
        assertThat(jdbc.queryForObject("SELECT ubicacion FROM mesas WHERE id_mesa=?", String.class, mesa)).isEqualTo("Fixture B04 aislado");
    }

    @ParameterizedTest @ValueSource(strings = {"CANCELADA", "FINALIZADA"}) @Transactional
    void estadosTerminalesNoSeReactivanNiEditan(String estado) {
        int id = reserva(mesa(), "13:00", "14:00");String codigo = codigo(id);
        if (estado.equals("FINALIZADA")) jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_reserva=?", id);
        jdbc.update("UPDATE reservas SET estado=? WHERE id_reserva=?", estado, id);
        var error = catchThrowableOfType(DataAccessException.class, () -> jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_reserva=?", id));
        assertThat(traductor.traducir(error)).isInstanceOf(ReservaReglaException.class).hasNoCause();
        assertThatThrownBy(() -> jdbc.update("UPDATE reservas SET hora_fin='14:30' WHERE id_reserva=?", id)).isInstanceOf(DataAccessException.class);
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id)).isEqualTo(estado);
    }

    @Test @Transactional void reubicacionYModificacionRevalidanSinAlterarElCodigo() {
        int origen = mesa(), destino = mesa();
        int a = reserva(origen, "13:00", "14:00"), b = reserva(destino, "13:00", "14:00");String codigo = codigo(a);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservas SET id_mesa=? WHERE id_reserva=?", destino, a)).isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("SELECT id_mesa FROM reservas WHERE id_reserva=?", Integer.class, a)).isEqualTo(origen);
        jdbc.update("UPDATE reservas SET id_mesa=?,hora_inicio='15:00',hora_fin='16:00' WHERE id_reserva=?", destino, a);
        assertThat(codigo(a)).isEqualTo(codigo);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservas SET hora_inicio='13:30',hora_fin='14:30' WHERE id_reserva=?", a)).isInstanceOf(DataAccessException.class);
        assertThat(codigo(b)).isNotEqualTo(codigo);
        assertThat(activas(destino, "13:00", "16:00")).isEqualTo(2);
    }

    @Test void dosReubicacionesConcurrentesNoOcupanElMismoDestino() throws Exception {
        int origenA = mesa(), origenB = mesa(), destino = mesa();
        int a = reserva(origenA, "13:00", "14:00"), b = reserva(origenB, "13:00", "14:00");
        String codigoA = codigo(a), codigoB = codigo(b);
        unaSolaOperacion(competir(c -> { try(var p=c.prepareStatement("UPDATE reservas SET id_mesa=? WHERE id_reserva=?")){p.setInt(1,destino);p.setInt(2,a);p.executeUpdate();} },
            c -> { try(var p=c.prepareStatement("UPDATE reservas SET id_mesa=? WHERE id_reserva=?")){p.setInt(1,destino);p.setInt(2,b);p.executeUpdate();} }));
        assertThat(activas(destino, "13:00", "14:00")).isEqualTo(1);
        assertThat(codigo(a)).isEqualTo(codigoA);assertThat(codigo(b)).isEqualTo(codigoB);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_reserva IN (?,?)", Integer.class, a, b)).isEqualTo(2);
    }

    @Test void modificacionesConcurrentesNoCreanDosIntervalosIncompatibles() throws Exception {
        int mesa = mesa(), a = reserva(mesa, "13:00", "14:00"), b = reserva(mesa, "15:00", "16:00");
        String codigoA = codigo(a), codigoB = codigo(b);
        unaSolaOperacion(competir(c -> ejecutar(c, "UPDATE reservas SET hora_inicio='14:00',hora_fin='15:00' WHERE id_reserva=?", a),
            c -> ejecutar(c, "UPDATE reservas SET hora_inicio='14:00',hora_fin='15:00' WHERE id_reserva=?", b)));
        assertThat(activas(mesa, "14:00", "15:00")).isEqualTo(1);
        assertThat(codigo(a)).isEqualTo(codigoA);assertThat(codigo(b)).isEqualTo(codigoB);
    }

    @Test @Transactional void codigoEIdentificadorSonInmutables() {
        int id = reserva(mesa(), "13:00", "14:00");String codigo = codigo(id);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservas SET codigo_unico='B04-no-permitido' WHERE id_reserva=?", id)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE reservas SET id_reserva=id_reserva+1000000 WHERE id_reserva=?", id)).isInstanceOf(DataAccessException.class);
        assertThat(codigo(id)).isEqualTo(codigo);
    }

    @Test @Transactional void capacidadYConfirmacionFueraDeServicioSonReglasNoSoloSolapamientos() {
        int mesa = mesa(), id = reserva(mesa, "13:00", "14:00");
        var capacidad = catchThrowableOfType(DataAccessException.class, () -> jdbc.update("UPDATE reservas SET numero_personas=99 WHERE id_reserva=?", id));
        jdbc.update("UPDATE mesas SET estado='INACTIVA' WHERE id_mesa=?", mesa);
        var confirmar = catchThrowableOfType(DataAccessException.class, () -> jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_reserva=?", id));
        for (var error : List.of(capacidad, confirmar)) {
            var publico = traductor.traducir(error);
            assertThat(publico).isInstanceOfSatisfying(ReservaReglaException.class,
                e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.REGLA_NEGOCIO));
            assertThat(publico.getMessage()).doesNotContain("ocupada", "SQLSTATE");
        }
        assertThat(jdbc.queryForObject("SELECT numero_personas FROM reservas WHERE id_reserva=?", Integer.class, id)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id)).isEqualTo("PENDIENTE");
    }

    @Test void lockWaitTimeoutEsReproducibleYExigeRollbackExplicito() throws Exception {
        int mesa = mesa(), auxiliar = NUMEROS.incrementAndGet();
        try (var titular = new Sesion();var espera = new Sesion()) {
            bloquear(titular.c, mesa);espera.timeout(1);
            try (var p = espera.c.prepareStatement("INSERT INTO mesas(numero,capacidad,ubicacion) VALUES(?,4,'B04 rollback timeout')")) {p.setInt(1,auxiliar);p.executeUpdate();}
            Resultado resultado;
            try { ejecutar(espera.c, "UPDATE mesas SET ubicacion='No debe persistir' WHERE id_mesa=?", mesa);throw new AssertionError("Debió esperar el bloqueo"); }
            catch (SQLException error) { resultado = rechazo(error);espera.c.rollback(); }
            assertThat(resultado.codigoSql()).isEqualTo(1205);
            assertThat(resultado.publico()).isInstanceOfSatisfying(ReservaReglaException.class,
                e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.CONFLICTO_TEMPORAL));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mesas WHERE numero=?", Integer.class, auxiliar)).isZero();
        assertThat(jdbc.queryForObject("SELECT ubicacion FROM mesas WHERE id_mesa=?", String.class, mesa)).isEqualTo("Fixture B04 aislado");
    }

    @Test void deadlockRealSeTraduceSinReintentosAutomaticos() throws Exception {
        assumeTrue(jdbc.queryForObject("SELECT @@global.innodb_deadlock_detect", Boolean.class), "Detección de deadlocks desactivada; no se modifica la configuración global.");
        int a = mesa(), b = mesa();var primeras = new CountDownLatch(2);
        var resultados = competir(c -> { bloquear(c, a);primeras.countDown();assertThat(primeras.await(5,TimeUnit.SECONDS)).isTrue();bloquear(c, b); },
            c -> { bloquear(c, b);primeras.countDown();assertThat(primeras.await(5,TimeUnit.SECONDS)).isTrue();bloquear(c, a); });
        assertThat(resultados).extracting(Resultado::confirmada).containsExactlyInAnyOrder(true,false);
        var rechazo = resultados.stream().filter(x -> !x.confirmada()).findFirst().orElseThrow();
        assertThat(rechazo.codigoSql()).isEqualTo(1213);assertThat(rechazo.estadoSql()).isEqualTo("40001");
        assertThat(rechazo.publico()).isInstanceOfSatisfying(ReservaReglaException.class,
            e -> assertThat(e.tipo()).isEqualTo(ReservaReglaException.Tipo.CONFLICTO_TEMPORAL));
    }
}
