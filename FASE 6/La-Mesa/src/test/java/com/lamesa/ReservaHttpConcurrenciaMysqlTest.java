package com.lamesa;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;

/** Servidor TCP, login/CSRF reales y commits del servicio; sin transacción externa ni repositorios simulados. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@Import(ReservaHttpConcurrenciaMysqlTest.Instrumentacion.class)
class ReservaHttpConcurrenciaMysqlTest {
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");
    private static final AtomicReference<PuntoInsercion> PUNTO = new AtomicReference<>();
    @LocalServerPort int puerto;
    @Autowired JdbcTemplate jdbc;
    int mesa;
    LocalDate fecha;

    @BeforeEach
    void preparar() {
        PUNTO.set(null);
        fecha = jdbc.queryForObject("SELECT CURRENT_DATE + INTERVAL 3 DAY", LocalDate.class);
        mesa = nuevaMesa();
    }

    @AfterEach
    void liberarInstrumentacion() { PUNTO.set(null); }

    @RepeatedTest(5)
    void dosPostEnTransaccionesIndependientesSoloConfirmanUnaReserva() throws Exception {
        var uno = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var dos = loginOtro();
        long antes = secuencia();
        var punto = new PuntoInsercion(new CyclicBarrier(2), null);
        PUNTO.set(punto);
        List<HttpResponse<String>> respuestas;
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var a = hilos.submit(() -> crear(uno, "13:00", "14:00", ""));
            var b = hilos.submit(() -> crear(dos, "13:00", "14:00", ""));
            respuestas = List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        } finally { PUNTO.set(null); }
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(303, 409);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(cantidad()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND estado IN ('PENDIENTE','CONFIRMADA')", Integer.class, mesa)).isEqualTo(1);
        assertThat(secuencia()).isEqualTo(antes + 1);
        String codigo = jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_mesa=?", String.class, mesa);
        assertThat(codigo).startsWith("RES-").endsWith(String.format("%05d", antes + 1));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE codigo_unico=?", Integer.class, codigo)).isEqualTo(1);
        var exito = respuestas.stream().filter(r -> r.statusCode() == 303).findFirst().orElseThrow();
        var titular = respuestas.get(0).statusCode() == 303 ? uno : dos;
        var ajeno = respuestas.get(0).statusCode() == 303 ? dos : uno;
        String detalle = exito.headers().firstValue("location").orElseThrow();
        assertThat(detalle).endsWith("/comprobante");
        assertThat(get(titular, detalle).statusCode()).isEqualTo(200);
        assertThat(get(ajeno, detalle).statusCode()).isEqualTo(404);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones n JOIN reservas r ON r.id_reserva=n.id_reserva WHERE r.id_mesa=?", Integer.class, mesa)).isEqualTo(1);
    }

    @Test
    void intervalosContiguosConcurrentesPuedenCoexistir() throws Exception {
        var uno = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var dos = loginOtro();
        long antes = secuencia();
        var punto = new PuntoInsercion(new CyclicBarrier(2), null);
        PUNTO.set(punto);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var a = hilos.submit(() -> crear(uno, "13:00", "14:00", ""));
            var b = hilos.submit(() -> crear(dos, "14:00", "15:00", ""));
            assertThat(a.get(30, TimeUnit.SECONDS).statusCode()).isEqualTo(303);
            assertThat(b.get(30, TimeUnit.SECONDS).statusCode()).isEqualTo(303);
        } finally { PUNTO.set(null); }
        assertThat(punto.conexiones).hasSize(2);
        assertThat(cantidad()).isEqualTo(2);
        assertThat(secuencia()).isEqualTo(antes + 2);
    }

    @Test
    void seleccionPreviaSeRevalidaAlGuardar() throws Exception {
        var uno = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var dos = loginOtro();
        var seleccion = get(uno, "/cliente/reservas/nueva?" + datos("13:00", "14:00"));
        assertThat(seleccion.statusCode()).isEqualTo(200);
        assertThat(seleccion.body()).contains("Confirmar reserva", "Fixture HTTP B04");
        assertThat(crear(dos, "13:00", "14:00", "").statusCode()).isEqualTo(303);
        var conflicto = crear(uno, "13:00", "14:00", "");
        assertThat(conflicto.statusCode()).isEqualTo(409);
        sinDetallesInternos(conflicto);
        assertThat(cantidad()).isEqualTo(1);
    }

    @Test
    void falloTecnicoMySqlDespuesDeInsertarRevierteFilaYSecuencia() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long antes = secuencia();
        var punto = new PuntoInsercion(null, MomentoFallo.DESPUES);
        PUNTO.set(punto);
        HttpResponse<String> respuesta;
        try { respuesta = crear(cliente, "13:00", "14:00", ""); }
        finally { PUNTO.set(null); }
        assertThat(respuesta.statusCode()).isEqualTo(503);
        assertThat(punto.escrituras).isEqualTo(1);
        sinDetallesInternos(respuesta);
        assertThat(cantidad()).isZero();
        assertThat(secuencia()).isEqualTo(antes);
        assertThat(crear(cliente, "13:00", "14:00", "").statusCode()).isEqualTo(303);
        assertThat(cantidad()).isEqualTo(1);
        assertThat(secuencia()).isEqualTo(antes + 1);
    }

    @Test
    void falloTecnicoMySqlAntesDeInsertarEs503YNo409() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long antes = secuencia();
        PUNTO.set(new PuntoInsercion(null, MomentoFallo.ANTES));
        HttpResponse<String> respuesta;
        try { respuesta = crear(cliente, "13:00", "14:00", ""); }
        finally { PUNTO.set(null); }
        assertThat(respuesta.statusCode()).isEqualTo(503);
        sinDetallesInternos(respuesta);
        assertThat(cantidad()).isZero();
        assertThat(secuencia()).isEqualTo(antes);
    }

    @Test
    void timeoutRealDeBloqueoResponde409SinEscriturasParciales() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long antes = secuencia();
        try (var bloqueo = jdbc.getDataSource().getConnection()) {
            bloqueo.setAutoCommit(false);
            try {
                try (var s = bloqueo.prepareStatement("SELECT id_mesa FROM mesas WHERE id_mesa=? FOR UPDATE")) {
                    s.setInt(1, mesa);
                    try (var r = s.executeQuery()) {
                        assertThat(r.next()).isTrue();
                    }
                }
                PUNTO.set(new PuntoInsercion(null, MomentoFallo.TIMEOUT));
                var respuesta = crear(cliente, "13:00", "14:00", "");
                assertThat(respuesta.statusCode()).isEqualTo(409);
                sinDetallesInternos(respuesta);
            } finally {
                PUNTO.set(null);
                bloqueo.rollback();
                bloqueo.setAutoCommit(true);
            }
        }
        assertThat(cantidad()).isZero();
        assertThat(secuencia()).isEqualTo(antes);
    }

    @Test
    void identidadCsrfRolPermisoYBindingAcotadoEnHttpReal() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        assertThat(post(cliente.http, "/cliente/reservas", datos("13:00", "14:00")).statusCode()).isEqualTo(403);
        assertThat(post(cliente.http, "/cliente/reservas", datos("13:00", "14:00") + "&_csrf=alterado").statusCode()).isEqualTo(403);
        assertThat(post(cliente.http, "/cliente/reservas", datos("13:00", "14:00").replace("personas=2", "personas=0")
            + "&_csrf=" + codificar(cliente.csrf)).statusCode()).isEqualTo(200);
        var admin = login("admin@restaurante.test", "DEMO_ADMIN_PASSWORD");
        assertThat(crear(admin, "13:00", "14:00", "").statusCode()).isEqualTo(403);
        var anonimo = nuevoHttp();
        String token = token(get(anonimo, "/login").body());
        assertThat(post(anonimo, "/cliente/reservas", datos("13:00", "14:00") + "&_csrf=" + codificar(token)).statusCode()).isEqualTo(302);
        var recepcion = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        assertThat(crear(recepcion, "13:00", "14:00", "").statusCode()).isEqualTo(403);
        assertThat(cantidad()).isZero();
        assertThat(crear(cliente, "13:00", "14:00", "&idCliente=1&codigoUnico=INJECTADO&estado=CANCELADA&idReserva=1").statusCode()).isEqualTo(303);
        var fila = jdbc.queryForMap("SELECT id_cliente,codigo_unico,estado FROM reservas WHERE id_mesa=?", mesa);
        long titular = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Long.class);
        assertThat(((Number) fila.get("id_cliente")).longValue()).isEqualTo(titular);
        assertThat(fila.get("codigo_unico")).asString().startsWith("RES-");
        assertThat(fila.get("estado")).isEqualTo("PENDIENTE");
    }

    @RepeatedTest(3)
    void dosReubicacionesConcurrentesSoloAsignanUnaReservaALaMesaDestino() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        int originalDos = nuevaMesa();
        int destino = nuevaMesa();
        long idUno = reservar(cliente, mesa);
        long idDos = reservar(cliente, originalDos);
        String codigoUno = codigo(idUno);
        String codigoDos = codigo(idDos);
        long antes = secuencia();
        var uno = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var dos = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "UPDATE reservas SET id_mesa");
        var respuestas = simultaneas(punto, () -> mover(uno, idUno, destino, ""), () -> mover(dos, idDos, destino, ""));
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(303, 409);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(activas(destino)).isEqualTo(1);
        assertThat(mesaDe(idUno)).isIn(mesa, destino);
        assertThat(mesaDe(idDos)).isIn(originalDos, destino);
        assertThat(codigo(idUno)).isEqualTo(codigoUno);
        assertThat(codigo(idDos)).isEqualTo(codigoDos);
        assertThat(secuencia()).isEqualTo(antes);
    }

    @RepeatedTest(3)
    void creacionYReubicacionConcurrentesRevalidanLaMismaMesaDestino() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var otro = loginOtro();
        long id = reservar(cliente, mesa);
        String codigo = codigo(id);
        int destino = nuevaMesa();
        long antes = secuencia();
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "INSERT INTO reservas", "UPDATE reservas SET id_mesa");
        var respuestas = simultaneas(punto, () -> crearEn(otro, destino), () -> mover(personal, id, destino, ""));
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(303, 409);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(activas(destino)).isEqualTo(1);
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(secuencia()).isEqualTo(antes + (respuestas.get(0).statusCode() == 303 ? 1 : 0));
        assertThat(mesaDe(id)).isEqualTo(respuestas.get(1).statusCode() == 303 ? destino : mesa);
    }

    @Test
    void confirmacionYReubicacionDeLaMismaReservaSeSerializanSinPerderCambios() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        String codigo = codigo(id);
        long antes = secuencia();
        int destino = nuevaMesa();
        var uno = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var dos = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "SELECT estado FROM reservas");
        var respuestas = simultaneas(punto, () -> confirmar(uno, id), () -> mover(dos, id, destino, ""));
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactly(303, 303);
        assertThat(punto.conexiones).hasSize(2);
        assertThat(mesaDe(id)).isEqualTo(destino);
        assertThat(estado(id)).isEqualTo("CONFIRMADA");
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(secuencia()).isEqualTo(antes);
    }

    @Test
    void confirmacionConcurrenteEsIdempotente() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        String codigo = codigo(id);
        long antes = secuencia();
        var uno = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var dos = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "SELECT estado FROM reservas");
        assertThat(simultaneas(punto, () -> confirmar(uno, id), () -> confirmar(dos, id)))
            .extracting(HttpResponse::statusCode).containsExactly(303, 303);
        assertThat(punto.conexiones).hasSize(2);
        assertThat(estado(id)).isEqualTo("CONFIRMADA");
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(secuencia()).isEqualTo(antes);
    }

    @ParameterizedTest
    @ValueSource(strings = {"confirmar", "reubicar"})
    void falloTecnicoPosteriorAlUpdateB07RevierteEstadoMesaYCodigo(String accion) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        String codigo = codigo(id);
        int destino = nuevaMesa();
        long antes = secuencia();
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(null, MomentoFallo.DESPUES, "UPDATE reservas SET");
        PUNTO.set(punto);
        HttpResponse<String> respuesta;
        try { respuesta = accion.equals("confirmar") ? confirmar(personal, id) : mover(personal, id, destino, ""); }
        finally { PUNTO.set(null); }
        assertThat(respuesta.statusCode()).isEqualTo(503);
        assertThat(punto.escrituras).isEqualTo(1);
        sinDetallesInternos(respuesta);
        assertThat(mesaDe(id)).isEqualTo(mesa);
        assertThat(estado(id)).isEqualTo("PENDIENTE");
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(activas(destino)).isZero();
        assertThat(secuencia()).isEqualTo(antes);
    }

    @Test
    void confirmarMesaFueraDeServicioEs409SinModificarLaReserva() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        jdbc.update("UPDATE mesas SET estado='MANTENIMIENTO' WHERE id_mesa=?", mesa);
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var respuesta = confirmar(personal, id);
        assertThat(respuesta.statusCode()).isEqualTo(409);
        sinDetallesInternos(respuesta);
        assertThat(estado(id)).isEqualTo("PENDIENTE");
    }

    @Test
    void accionesB07ProtegenCsrfRolCamposEInexistentesEnHttpReal() throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        int destino = nuevaMesa();
        String codigo = codigo(id);
        long titular = jdbc.queryForObject("SELECT id_cliente FROM reservas WHERE id_reserva=?", Long.class, id);
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        assertThat(get(personal, "/recepcion").body()).contains("Reservas del día", "/recepcion/mesas", "/recepcion/clientes");
        assertThat(get(cliente, "/recepcion").statusCode()).isEqualTo(403);
        assertThat(confirmar(cliente, id).statusCode()).isEqualTo(403);
        assertThat(mover(cliente, id, destino, "").statusCode()).isEqualTo(403);
        assertThat(post(personal.http, "/recepcion/reservas/" + id + "/confirmar", "").statusCode()).isEqualTo(403);
        assertThat(post(personal.http, "/recepcion/reservas/" + id + "/reubicar", "idMesa=" + destino).statusCode()).isEqualTo(403);
        assertThat(confirmar(personal, Integer.MAX_VALUE).statusCode()).isEqualTo(404);
        assertThat(mover(personal, Integer.MAX_VALUE, destino, "").statusCode()).isEqualTo(404);
        assertThat(mover(personal, id, destino, "&idCliente=1&codigoUnico=ALTERADO&estado=CANCELADA&fecha=2000-01-01").statusCode()).isEqualTo(303);
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(estado(id)).isEqualTo("PENDIENTE");
        assertThat(jdbc.queryForObject("SELECT id_cliente FROM reservas WHERE id_reserva=?", Long.class, id)).isEqualTo(titular);
        assertThat(jdbc.queryForObject("SELECT fecha FROM reservas WHERE id_reserva=?", LocalDate.class, id)).isEqualTo(fecha);
    }

    @ParameterizedTest
    @ValueSource(strings = {"crear", "modificar", "reubicar"})
    void modificacionCompitePorDestinoConCreacionGestionYRecepcion(String rival) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var otro = loginOtro();
        long propia = reservar(cliente, mesa);
        int origen = nuevaMesa();
        long ajena = reservar(otro, origen);
        int destino = nuevaMesa();
        String codigoPropia = codigo(propia), codigoAjena = codigo(ajena);
        long titular = titular(propia), antes = secuencia();
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "INSERT INTO reservas", "UPDATE reservas SET id_mesa");
        var respuestas = simultaneas(punto, () -> modificar(cliente, propia, destino), () -> switch (rival) {
            case "crear" -> crearEn(otro, destino);
            case "modificar" -> modificar(otro, ajena, destino);
            default -> mover(personal, ajena, destino, "");
        });
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(303, 409);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(activas(destino)).isEqualTo(1);
        assertThat(mesaDe(propia)).isEqualTo(respuestas.get(0).statusCode() == 303 ? destino : mesa);
        assertThat(codigo(propia)).isEqualTo(codigoPropia);
        assertThat(codigo(ajena)).isEqualTo(codigoAjena);
        assertThat(titular(propia)).isEqualTo(titular);
        assertThat(secuencia()).isEqualTo(antes + (rival.equals("crear") && respuestas.get(1).statusCode() == 303 ? 1 : 0));
        sinCruces(destino);
    }

    @ParameterizedTest
    @ValueSource(strings = {"confirmar", "reubicar", "modificar", "cancelar"})
    void cancelacionSeSerializaConLasAccionesDeGestionYRecepcion(String accion) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var segundaSesion = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        long id = reservar(cliente, mesa);
        int destino = nuevaMesa();
        String codigo = codigo(id);
        long titular = titular(id), antes = secuencia();
        int avisos = avisos(id);
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "SELECT estado FROM reservas");
        var respuestas = simultaneas(punto, () -> cancelar(cliente, id), () -> switch (accion) {
            case "confirmar" -> confirmar(personal, id);
            case "reubicar" -> mover(personal, id, destino, "");
            case "modificar" -> modificar(segundaSesion, id, destino);
            default -> cancelar(segundaSesion, id);
        });
        if (accion.equals("cancelar")) {
            assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(303, 409);
        } else {
            assertThat(respuestas.get(0).statusCode()).isEqualTo(303);
            assertThat(respuestas.get(1).statusCode()).isIn(303, 409);
        }
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(estado(id)).isEqualTo("CANCELADA");
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(titular(id)).isEqualTo(titular);
        assertThat(secuencia()).isEqualTo(antes);
        assertThat(avisos(id)).isEqualTo(avisos);
        assertThat(activas(mesa)).isZero();
        assertThat(activas(destino)).isZero();
        assertThat(modificar(cliente, id, mesa).statusCode()).isEqualTo(409);
        assertThat(confirmar(personal, id).statusCode()).isEqualTo(409);
        assertThat(estado(id)).isEqualTo("CANCELADA");
    }

    @ParameterizedTest
    @ValueSource(strings = {"confirmar", "reubicar"})
    void modificacionYRecepcionSobreMismaReservaConservanLaEscrituraSerializada(String accion) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        long id = reservar(cliente, mesa);
        int destinoCliente = nuevaMesa(), destinoPersonal = nuevaMesa();
        String codigo = codigo(id);
        long antes = secuencia();
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "SELECT estado FROM reservas");
        var respuestas = simultaneas(punto, () -> modificar(cliente, id, destinoCliente),
            () -> accion.equals("confirmar") ? confirmar(personal, id) : mover(personal, id, destinoPersonal, ""));
        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactly(303, 303);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        if (accion.equals("confirmar")) {
            assertThat(estado(id)).isEqualTo("CONFIRMADA");
            assertThat(mesaDe(id)).isEqualTo(destinoCliente);
        } else {
            assertThat(estado(id)).isEqualTo("PENDIENTE");
            assertThat(mesaDe(id)).isIn(destinoCliente, destinoPersonal);
            assertThat(activas(destinoCliente) + activas(destinoPersonal)).isEqualTo(1);
        }
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(secuencia()).isEqualTo(antes);
        sinCruces(destinoCliente); sinCruces(destinoPersonal);
    }

    @ParameterizedTest
    @ValueSource(strings = {"crear", "modificar", "reubicar"})
    void cancelacionConcurrenteLiberaElIntervaloSinReservasSuperpuestas(String accion) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        var otro = loginOtro();
        var personal = login("recepcion@restaurante.test", "DEMO_RECEPCION_PASSWORD");
        long id = reservar(cliente, mesa);
        int origen = nuevaMesa();
        long segunda = reservar(otro, origen);
        String codigo = codigo(id);
        long antes = secuencia();
        // Antes de los bloqueos: una carrera puede rechazar el hueco aún ocupado o verlo liberado.
        var punto = new PuntoInsercion(new CyclicBarrier(2), null, "SELECT estado FROM reservas", "INSERT INTO reservas");
        var respuestas = simultaneas(punto, () -> cancelar(cliente, id), () -> switch (accion) {
            case "crear" -> crearEn(otro, mesa);
            case "modificar" -> modificar(otro, segunda, mesa);
            default -> mover(personal, segunda, mesa, "");
        });
        assertThat(respuestas.get(0).statusCode()).isIn(303, 409);
        assertThat(respuestas.get(1).statusCode()).isIn(303, 409);
        assertThat(punto.conexiones).hasSize(2);
        respuestas.forEach(this::sinDetallesInternos);
        assertThat(codigo(id)).isEqualTo(codigo);
        if (respuestas.get(0).statusCode() == 409) {
            // El trigger de alta y la cancelación pueden producir un deadlock real: ambos revierten.
            assertThat(respuestas.get(0).body()).contains("conflicto temporal");
            assertThat(respuestas.get(1).statusCode()).isEqualTo(409);
            assertThat(estado(id)).isEqualTo("PENDIENTE");
            assertThat(activas(mesa)).isEqualTo(1);
        } else {
            assertThat(estado(id)).isEqualTo("CANCELADA");
            assertThat(activas(mesa)).isEqualTo(respuestas.get(1).statusCode() == 303 ? 1 : 0);
        }
        assertThat(secuencia()).isEqualTo(antes + (accion.equals("crear") && respuestas.get(1).statusCode() == 303 ? 1 : 0));
        sinCruces(mesa);
        // El reintento explícito posterior al commit comprueba la liberación real, sin retry automático.
        if (respuestas.get(0).statusCode() == 409) assertThat(cancelar(cliente, id).statusCode()).isEqualTo(303);
        if (respuestas.get(1).statusCode() == 409) {
            assertThat(accion.equals("crear") ? crearEn(otro, mesa).statusCode()
                : accion.equals("modificar") ? modificar(otro, segunda, mesa).statusCode()
                : mover(personal, segunda, mesa, "").statusCode()).isEqualTo(303);
        }
        assertThat(activas(mesa)).isEqualTo(1);
        sinCruces(mesa);
    }

    @ParameterizedTest
    @ValueSource(strings = {"modificar", "cancelar"})
    void falloTecnicoPosteriorAlUpdateB11RevierteLaReservaCompleta(String accion) throws Exception {
        var cliente = login("ana.torres@correo.test", "DEMO_CLIENTE_PASSWORD");
        long id = reservar(cliente, mesa);
        String codigo = codigo(id);
        long titular = titular(id), antes = secuencia();
        int destino = nuevaMesa(), avisos = avisos(id);
        var punto = new PuntoInsercion(null, MomentoFallo.DESPUES, "UPDATE reservas SET");
        PUNTO.set(punto);
        HttpResponse<String> respuesta;
        try { respuesta = accion.equals("modificar") ? modificar(cliente, id, destino) : cancelar(cliente, id); }
        finally { PUNTO.set(null); }
        assertThat(respuesta.statusCode()).isEqualTo(503);
        assertThat(punto.escrituras).isEqualTo(1);
        sinDetallesInternos(respuesta);
        assertThat(mesaDe(id)).isEqualTo(mesa);
        assertThat(estado(id)).isEqualTo("PENDIENTE");
        assertThat(codigo(id)).isEqualTo(codigo);
        assertThat(titular(id)).isEqualTo(titular);
        assertThat(secuencia()).isEqualTo(antes);
        assertThat(avisos(id)).isEqualTo(avisos);
        assertThat(activas(destino)).isZero();
    }

    private long titular(long id) { return jdbc.queryForObject("SELECT id_cliente FROM reservas WHERE id_reserva=?", Long.class, id); }
    private int avisos(long id) { return jdbc.queryForObject("SELECT COUNT(*) FROM notificaciones WHERE id_reserva=?", Integer.class, id); }
    private void sinCruces(int destino) {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM reservas a JOIN reservas b ON a.id_reserva<b.id_reserva AND a.id_mesa=b.id_mesa AND a.fecha=b.fecha AND a.hora_inicio<b.hora_fin AND b.hora_inicio<a.hora_fin WHERE a.id_mesa=? AND a.estado IN ('PENDIENTE','CONFIRMADA') AND b.estado IN ('PENDIENTE','CONFIRMADA')", Integer.class, destino)).isZero();
    }
    private HttpResponse<String> modificar(Cliente cliente, long id, int destino) throws Exception {
        return post(cliente.http, "/cliente/reservas/" + id + "/modificar", datos("13:00", "14:00").replace("idMesa=" + mesa + "&", "idMesa=" + destino + "&") + "&_csrf=" + codificar(cliente.csrf));
    }
    private HttpResponse<String> cancelar(Cliente cliente, long id) throws Exception {
        return post(cliente.http, "/cliente/reservas/" + id + "/cancelar", "_csrf=" + codificar(cliente.csrf));
    }

    private List<HttpResponse<String>> simultaneas(PuntoInsercion punto,
            java.util.concurrent.Callable<HttpResponse<String>> uno, java.util.concurrent.Callable<HttpResponse<String>> dos) throws Exception {
        PUNTO.set(punto);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var a = hilos.submit(uno);
            var b = hilos.submit(dos);
            return List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS));
        } finally { PUNTO.set(null); }
    }
    private int nuevaMesa() {
        int numero = ThreadLocalRandom.current().nextInt(1_000_000_000, 1_400_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,4,'Fixture HTTP B04','LIBRE')", numero);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }
    private int mesaDe(long id) { return jdbc.queryForObject("SELECT id_mesa FROM reservas WHERE id_reserva=?", Integer.class, id); }
    private String estado(long id) { return jdbc.queryForObject("SELECT estado FROM reservas WHERE id_reserva=?", String.class, id); }
    private String codigo(long id) { return jdbc.queryForObject("SELECT codigo_unico FROM reservas WHERE id_reserva=?", String.class, id); }
    private int activas(int idMesa) { return jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=? AND fecha=? AND estado IN ('PENDIENTE','CONFIRMADA')", Integer.class, idMesa, fecha); }
    private HttpResponse<String> crearEn(Cliente cliente, int idMesa) throws Exception {
        return post(cliente.http, "/cliente/reservas", datos("13:00", "14:00").replace("idMesa=" + mesa + "&", "idMesa=" + idMesa + "&") + "&_csrf=" + codificar(cliente.csrf));
    }
    private long reservar(Cliente cliente, int idMesa) throws Exception {
        var respuesta = crearEn(cliente, idMesa);
        assertThat(respuesta.statusCode()).isEqualTo(303);
        return Long.parseLong(URI.create(respuesta.headers().firstValue("location").orElseThrow()).getPath().split("/")[3]);
    }
    private HttpResponse<String> confirmar(Cliente cliente, long id) throws Exception {
        return post(cliente.http, "/recepcion/reservas/" + id + "/confirmar", "_csrf=" + codificar(cliente.csrf));
    }
    private HttpResponse<String> mover(Cliente cliente, long id, int destino, String extras) throws Exception {
        return post(cliente.http, "/recepcion/reservas/" + id + "/reubicar", "idMesa=" + destino + "&_csrf=" + codificar(cliente.csrf) + extras);
    }

    private Cliente loginOtro() throws Exception {
        String sufijo = java.util.UUID.randomUUID().toString();
        int rol = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='CLIENTE'", Integer.class);
        String correo = "b04-" + sufijo + "@test.test";
        String hash = jdbc.queryForObject("SELECT contrasena_hash FROM usuarios WHERE correo='ana.torres@correo.test'", String.class);
        jdbc.update("INSERT INTO usuarios(nombre,correo,telefono,contrasena_hash,id_rol) VALUES('Fixture B04',?,?,?,?)", correo,
            String.format("%015d", Math.floorMod(System.nanoTime(), 1_000_000_000_000_000L)), hash, rol);
        return login(correo, "DEMO_CLIENTE_PASSWORD");
    }

    private long secuencia() { return jdbc.queryForObject("SELECT ultimo FROM secuencias_reserva WHERE id_secuencia=1", Long.class); }
    private int cantidad() { return jdbc.queryForObject("SELECT COUNT(*) FROM reservas WHERE id_mesa=?", Integer.class, mesa); }
    private String datos(String inicio, String fin) {
        return "idMesa=" + mesa + "&fecha=" + fecha + "&horaInicio=" + codificar(inicio) + "&horaFin=" + codificar(fin) + "&personas=2";
    }
    private HttpResponse<String> crear(Cliente c, String inicio, String fin, String extras) throws Exception {
        return post(c.http, "/cliente/reservas", datos(inicio, fin) + "&_csrf=" + codificar(c.csrf) + extras);
    }
    private Cliente login(String correo, String variable) throws Exception {
        var http = nuevoHttp();
        String csrf = token(get(http, "/login").body());
        var respuesta = post(http, "/login", "username=" + codificar(correo) + "&password=" + codificar(System.getenv(variable)) + "&_csrf=" + codificar(csrf));
        assertThat(respuesta.statusCode()).isEqualTo(302);
        assertThat(respuesta.headers().firstValue("location").orElseThrow()).doesNotContain("error");
        String destino = respuesta.headers().firstValue("location").orElseThrow();
        return new Cliente(http, token(get(http, destino).body()));
    }
    private HttpClient nuevoHttp() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private HttpResponse<String> get(Cliente cliente, String ruta) throws Exception { return get(cliente.http, ruta); }
    private HttpResponse<String> get(HttpClient http, String ruta) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(ruta)).timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> post(HttpClient http, String ruta, String cuerpo) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(ruta)).timeout(Duration.ofSeconds(20))
            .header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
    }
    private URI uri(String ruta) { return URI.create("http://127.0.0.1:" + puerto).resolve(ruta); }
    private static String codificar(String valor) { return URLEncoder.encode(valor, StandardCharsets.UTF_8); }
    private static String token(String html) {
        var coincidencia = CSRF.matcher(html);
        assertThat(coincidencia.find()).as("Token CSRF del formulario real").isTrue();
        return coincidencia.group(1);
    }
    private void sinDetallesInternos(HttpResponse<String> respuesta) {
        assertThat(respuesta.body()).doesNotContain("SQLException", "SQLSTATE", "45000", "RN-01", "INSERT INTO", "b04_fallo_tecnico_inexistente", "com.mysql", "jdbc:mysql", "Stacktrace");
    }
    private record Cliente(HttpClient http, String csrf) { }
    private enum MomentoFallo { ANTES, DESPUES, TIMEOUT }
    private static final class PuntoInsercion {
        final CyclicBarrier barrera;
        final MomentoFallo fallo;
        final List<String> prefijos;
        final Set<Long> conexiones = ConcurrentHashMap.newKeySet();
        volatile int escrituras;
        PuntoInsercion(CyclicBarrier barrera, MomentoFallo fallo, String... prefijos) {
            this.barrera = barrera;
            this.fallo = fallo;
            this.prefijos = prefijos.length == 0 ? List.of("INSERT INTO reservas") : List.of(prefijos);
        }
    }

    /** Instrumentación JDBC exclusiva de esta suite: conserva el datasource y toda la ejecución real. */
    @TestConfiguration
    static class Instrumentacion {
        @Bean
        static BeanPostProcessor observarInserciones() {
            return new BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String nombre) {
                    if (!(bean instanceof DataSource fuente)) return bean;
                    return new DelegatingDataSource(fuente) {
                        @Override public Connection getConnection() throws SQLException { return observar(super.getConnection()); }
                        @Override public Connection getConnection(String usuario, String clave) throws SQLException { return observar(super.getConnection(usuario, clave)); }
                    };
                }
            };
        }

        private static Connection observar(Connection real) {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[]{Connection.class}, (proxy, metodo, args) -> {
                var punto = PUNTO.get();
                if (punto != null && metodo.getName().equals("prepareStatement") && args[0] instanceof String sql
                        && punto.prefijos.stream().anyMatch(sql.stripLeading()::startsWith)) {
                    assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
                    assertThat(real.getAutoCommit()).isFalse();
                    try (var s = real.createStatement(); var r = s.executeQuery("SELECT CONNECTION_ID()")) {
                        r.next(); punto.conexiones.add(r.getLong(1));
                    }
                    if (punto.barrera != null) punto.barrera.await(10, TimeUnit.SECONDS);
                    if (punto.fallo == MomentoFallo.ANTES) falloTecnico(real);
                    var sentencia = (PreparedStatement) invocar(metodo, real, args);
                    return Proxy.newProxyInstance(PreparedStatement.class.getClassLoader(), new Class<?>[]{PreparedStatement.class}, (p, m, a) -> {
                        if (m.getName().equals("executeUpdate") && punto.fallo == MomentoFallo.TIMEOUT) {
                            int anterior;
                            try (var s = real.createStatement(); var r = s.executeQuery("SELECT @@SESSION.innodb_lock_wait_timeout")) {
                                r.next(); anterior = r.getInt(1);
                            }
                            try (var s = real.createStatement()) { s.execute("SET SESSION innodb_lock_wait_timeout=1"); }
                            try { return invocar(m, sentencia, a); }
                            finally {
                                try (var s = real.createStatement()) { s.execute("SET SESSION innodb_lock_wait_timeout=" + anterior); }
                            }
                        }
                        Object resultado = invocar(m, sentencia, a);
                        if (m.getName().equals("executeUpdate") && punto.fallo == MomentoFallo.DESPUES) {
                            punto.escrituras++;
                            falloTecnico(real);
                        }
                        return resultado;
                    });
                }
                return invocar(metodo, real, args);
            });
        }
        private static void falloTecnico(Connection real) throws SQLException {
            // Error 1146 real en la misma conexión. Sin parar MySQL ni alterar tablas, permisos o red.
            try (var sentencia = real.createStatement()) { sentencia.executeQuery("SELECT * FROM b04_fallo_tecnico_inexistente"); }
        }
        private static Object invocar(Method metodo, Object objeto, Object[] argumentos) throws Throwable {
            try { return metodo.invoke(objeto, argumentos); }
            catch (InvocationTargetException error) { throw error.getCause(); }
        }
    }
}
