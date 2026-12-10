package com.lamesa;

import com.lamesa.repository.SincronizacionMesasRepository;
import com.lamesa.service.ComprobacionBaseDatos;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;

/** Opt-in: ejecutar exclusivamente en MySQL aislado; las escrituras de fixtures se revierten. */
@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named = "LA_MESA_MYSQL_IT", matches = "true")
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:mysql://127[.]0[.]0[.]1:3326/reservas_restaurante([?].*)?")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SincronizacionMesasMysqlTest {
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean ComprobacionBaseDatos comprobacion;
    @MockitoSpyBean SincronizacionMesasRepository mesas;

    @Test @Order(1) void arranqueRealInvocaElProcedimientoDespuesDeVerificarLaBase() {
        assertThat(comprobacion.disponible()).isTrue();
        var orden = inOrder(comprobacion, mesas);
        orden.verify(comprobacion).run(any());
        orden.verify(mesas).sincronizar();
        assertThat(jdbc.queryForObject("""
            SELECT COUNT(*) FROM mesas m WHERE m.estado IN ('LIBRE','RESERVADA')
            AND m.estado <> IF(EXISTS (SELECT 1 FROM reservas r WHERE r.id_mesa=m.id_mesa
            AND r.fecha=CURRENT_DATE AND r.estado='CONFIRMADA'),'RESERVADA','LIBRE')
            """, Integer.class)).isZero();
    }

    @Test @Transactional void conservaEstadosManualesYLiberaReservadaSinReservaHoy() {
        var ids = List.of(mesa("LIBRE"), mesa("RESERVADA"), mesa("OCUPADA"), mesa("INACTIVA"), mesa("MANTENIMIENTO"));
        mesas.sincronizar();
        assertThat(ids.stream().map(this::estado).toList())
            .containsExactly("LIBRE", "LIBRE", "OCUPADA", "INACTIVA", "MANTENIMIENTO");
    }

    @Test @Transactional void procedimientoEsIdempotente() {
        int id = mesa("RESERVADA");
        mesas.sincronizar();
        String primera = estado(id);
        mesas.sincronizar();
        assertThat(estado(id)).isEqualTo(primera).isEqualTo("LIBRE");
    }

    @Test @Transactional void reservaConfirmadaHoyNoImpideDisponibilidadEnOtroIntervalo() {
        // Reloj SQL de esta conexión de pruebas, restaurado siempre; no cambia el servidor.
        jdbc.execute("SET timestamp=UNIX_TIMESTAMP('2030-01-15 10:00:00')");
        try {
            int id = mesa("LIBRE");
            int cliente = jdbc.queryForObject("SELECT id_usuario FROM usuarios WHERE correo='ana.torres@correo.test'", Integer.class);
            jdbc.update("INSERT INTO reservas(id_cliente,id_mesa,fecha,hora_inicio,hora_fin,numero_personas) VALUES(?,?,'2030-01-15','13:00','14:00',2)", cliente, id);
            jdbc.update("UPDATE reservas SET estado='CONFIRMADA' WHERE id_mesa=?", id);
            jdbc.update("UPDATE mesas SET estado='LIBRE' WHERE id_mesa=?", id);
            mesas.sincronizar();
            assertThat(estado(id)).isEqualTo("RESERVADA");
            assertThat(jdbc.queryForList("CALL sp_mesas_disponibles('2030-01-15','15:00','16:00',2)"))
                .anySatisfy(fila -> assertThat(((Number) fila.get("id_mesa")).intValue()).isEqualTo(id));
        } finally {
            jdbc.execute("SET timestamp=DEFAULT");
        }
    }

    private int mesa(String estado) {
        int numero = 200_000_000 + ThreadLocalRandom.current().nextInt(500_000_000);
        jdbc.update("INSERT INTO mesas(numero,capacidad,ubicacion,estado) VALUES(?,4,'Prueba B05',?)", numero, estado);
        return jdbc.queryForObject("SELECT id_mesa FROM mesas WHERE numero=?", Integer.class, numero);
    }

    private String estado(int id) {
        return jdbc.queryForObject("SELECT estado FROM mesas WHERE id_mesa=?", String.class, id);
    }
}
