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
        int numero = ThreadLocalRandom.current().nextInt(1_000_000_000, 1_400_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,4,'Fixture HTTP B04','LIBRE')", numero);
        mesa = jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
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
        final Set<Long> conexiones = ConcurrentHashMap.newKeySet();
        volatile int escrituras;
        PuntoInsercion(CyclicBarrier barrera, MomentoFallo fallo) { this.barrera = barrera; this.fallo = fallo; }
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
                        && sql.stripLeading().startsWith("INSERT INTO reservas")) {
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
