package com.lamesa;

import com.lamesa.repository.SincronizacionMesasRepository;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import com.zaxxer.hikari.HikariDataSource;
import static org.assertj.core.api.Assertions.assertThat;

/** Medición opt-in en MySQL IT y servidor HTTP real; no es una prueba contra H2. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"mysql", "dev"})
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
class B16RendimientoMysqlTest {
    private static final long LIMITE_MS = 3_000;
    private static final int CONCURRENCIA = 10;
    private static final Pattern TOKEN_CSRF = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

    @LocalServerPort int puerto;
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired SincronizacionMesasRepository sincronizacion;
    @Autowired Clock reloj;

    @Test
    void disponibilidadHttpYPoolMantienenElLimiteDeTresSegundosConCargaRepresentativa() throws Exception {
        HikariDataSource pool = (HikariDataSource) dataSource;
        assertThat(pool.getMaximumPoolSize()).isEqualTo(5);
        assertThat(pool.getConnectionTimeout()).isEqualTo(5_000);

        ClienteHttp cliente = iniciarSesionAdministrativa();
        URI disponibilidad = uriDisponibilidad();
        HttpResponse<String> listo = cliente.http().send(
            HttpRequest.newBuilder(baseUri().resolve("/estado/listo")).timeout(Duration.ofSeconds(10)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(listo.statusCode()).isEqualTo(200);
        assertThat(listo.body()).contains("LISTO");

        try {
            for (int i = 0; i < 5; i++) {
                medir(cliente.http(), disponibilidad);
            }
            List<Long> secuenciales = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                secuenciales.add(medir(cliente.http(), disponibilidad));
            }
            assertThat(secuenciales).allSatisfy(ms -> assertThat(ms).isLessThan(LIMITE_MS));

            AtomicInteger picoActivas = new AtomicInteger();
            AtomicInteger picoEnEspera = new AtomicInteger();
            var beanPool = pool.getHikariPoolMXBean();
            List<Long> concurrentes;
            try (var monitor = Executors.newSingleThreadScheduledExecutor()) {
                var muestreo = monitor.scheduleAtFixedRate(() -> {
                    if (beanPool != null) {
                        picoActivas.accumulateAndGet(beanPool.getActiveConnections(), Math::max);
                        picoEnEspera.accumulateAndGet(beanPool.getThreadsAwaitingConnection(), Math::max);
                    }
                }, 0, 1, TimeUnit.MILLISECONDS);
                try (var trabajadores = Executors.newFixedThreadPool(CONCURRENCIA)) {
                    var inicio = new CountDownLatch(1);
                    var tareas = java.util.stream.IntStream.range(0, CONCURRENCIA)
                        .mapToObj(i -> trabajadores.submit(() -> {
                            if (!inicio.await(10, TimeUnit.SECONDS)) {
                                throw new IllegalStateException("No inició la barrera de concurrencia.");
                            }
                            return medir(cliente.http(), disponibilidad);
                        })).toList();
                    inicio.countDown();
                    concurrentes = new ArrayList<>();
                    for (var tarea : tareas) {
                        concurrentes.add(tarea.get(15, TimeUnit.SECONDS));
                    }
                } finally {
                    muestreo.cancel(true);
                }
            }
            assertThat(concurrentes).hasSize(CONCURRENCIA)
                .allSatisfy(ms -> assertThat(ms).isLessThan(LIMITE_MS));
            assertThat(picoActivas.get()).isLessThanOrEqualTo(pool.getMaximumPoolSize());

            long p95Secuencial = percentil95(secuenciales);
            long p95Concurrente = percentil95(concurrentes);
            System.out.printf("B16_METRICA ruta=disponibilidad secuencial_n=%d secuencial_p95_ms=%d secuencial_max_ms=%d "
                    + "concurrente_n=%d concurrente_p95_ms=%d concurrente_max_ms=%d hikari_max=%d "
                    + "activos_pico=%d esperando_pico=%d%n",
                secuenciales.size(), p95Secuencial, secuenciales.stream().mapToLong(Long::longValue).max().orElse(0),
                concurrentes.size(), p95Concurrente, concurrentes.stream().mapToLong(Long::longValue).max().orElse(0),
                pool.getMaximumPoolSize(), picoActivas.get(), picoEnEspera.get());
        } finally {
            cerrarSesion(cliente);
        }
    }

    @Test
    void sincronizacionMysqlConservaPersistenciaYFinalizaEnMenosDeTresSegundos() {
        List<java.util.Map<String, Object>> antes = jdbc.queryForList(
            "SELECT id_mesa,estado FROM mesas ORDER BY id_mesa");
        long inicio = System.nanoTime();
        sincronizacion.sincronizar();
        long duracionMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
        List<java.util.Map<String, Object>> despues = jdbc.queryForList(
            "SELECT id_mesa,estado FROM mesas ORDER BY id_mesa");

        assertThat(duracionMs).isLessThan(LIMITE_MS);
        assertThat(despues).isEqualTo(antes);
        System.out.printf("B16_METRICA operacion=sincronizacion_mesas duracion_ms=%d mesas=%d persistencia=estable%n",
            duracionMs, despues.size());
    }

    private ClienteHttp iniciarSesionAdministrativa() throws Exception {
        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        HttpClient http = HttpClient.newBuilder().cookieHandler(cookies)
            .connectTimeout(Duration.ofSeconds(3)).followRedirects(HttpClient.Redirect.NEVER).build();
        HttpResponse<String> formulario = http.send(
            HttpRequest.newBuilder(baseUri().resolve("/login")).timeout(Duration.ofSeconds(10)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(formulario.statusCode()).isEqualTo(200);
        var csrf = TOKEN_CSRF.matcher(formulario.body());
        assertThat(csrf.find()).isTrue();
        String clave = System.getenv("DEMO_ADMIN_PASSWORD");
        assertThat(clave).isNotBlank();
        String cuerpo = "username=" + codificar("admin@restaurante.test")
            + "&password=" + codificar(clave) + "&_csrf=" + codificar(csrf.group(1));
        HttpResponse<String> respuesta = http.send(HttpRequest.newBuilder(baseUri().resolve("/login"))
            .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(respuesta.statusCode()).isEqualTo(302);
        assertThat(respuesta.headers().firstValue("Location")).contains("/admin");
        HttpResponse<String> portal = http.send(
            HttpRequest.newBuilder(baseUri().resolve("/admin")).timeout(Duration.ofSeconds(10)).GET().build(),
            HttpResponse.BodyHandlers.ofString());
        assertThat(portal.statusCode()).isEqualTo(200);
        var csrfSalida = TOKEN_CSRF.matcher(portal.body());
        assertThat(csrfSalida.find()).isTrue();
        return new ClienteHttp(http, csrfSalida.group(1));
    }

    private URI uriDisponibilidad() {
        String ruta = "/disponibilidad/resultados?fecha=" + LocalDate.now(reloj).plusDays(3)
            + "&horaInicio=" + codificar(LocalTime.of(16, 0).toString())
            + "&horaFin=" + codificar(LocalTime.of(17, 0).toString()) + "&personas=2";
        return baseUri().resolve(ruta);
    }

    private long medir(HttpClient http, URI uri) throws Exception {
        long inicio = System.nanoTime();
        HttpResponse<String> respuesta = http.send(
            HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("Accept", "text/html").GET().build(),
            HttpResponse.BodyHandlers.ofString());
        long duracionMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - inicio);
        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.body()).contains("<title>Elegir mesa · La Mesa</title>");
        return duracionMs;
    }

    private void cerrarSesion(ClienteHttp cliente) throws Exception {
        String cuerpo = "_csrf=" + codificar(cliente.csrf());
        HttpResponse<String> salida = cliente.http().send(HttpRequest.newBuilder(baseUri().resolve("/logout"))
            .timeout(Duration.ofSeconds(10)).header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(salida.statusCode()).isEqualTo(302);
    }

    private URI baseUri() {
        return URI.create("http://127.0.0.1:" + puerto);
    }

    private static String codificar(String texto) {
        return URLEncoder.encode(texto, StandardCharsets.UTF_8);
    }

    private static long percentil95(List<Long> muestras) {
        List<Long> ordenadas = muestras.stream().sorted(Comparator.naturalOrder()).toList();
        int indice = Math.max(0, (int) Math.ceil(ordenadas.size() * 0.95) - 1);
        return ordenadas.get(indice);
    }

    private record ClienteHttp(HttpClient http, String csrf) { }

}
