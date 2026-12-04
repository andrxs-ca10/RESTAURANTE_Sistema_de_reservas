package com.lamesa.repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Inspección de solo lectura: nunca crea ni modifica el esquema académico. */
@Repository
@Profile("mysql")
public class EsquemaRepository {
    private final JdbcTemplate jdbc;
    private final Properties contrato = new Properties();
    @org.springframework.beans.factory.annotation.Value("${la-mesa.database.verificar-triggers:false}")
    private boolean verificarTriggers;

    public EsquemaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        try (var input = getClass().getResourceAsStream("/database/contrato-esquema.properties")) {
            if (input == null) throw new IllegalStateException("Falta el contrato del SQL original");
            contrato.load(input);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("No se pudo leer el contrato del esquema");
        }
    }

    public void verificar() {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            verificarMotor(connection);
            if (!"reservas_restaurante".equals(connection.getCatalog())) {
                throw new IllegalStateException("DB_URL debe seleccionar reservas_restaurante");
            }
            exigir(connection, "TABLE", "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'");
            exigir(connection, "VIEW", "SELECT TABLE_NAME FROM information_schema.VIEWS WHERE TABLE_SCHEMA = DATABASE()");
            exigir(connection, "PROCEDURE", "SELECT ROUTINE_NAME FROM information_schema.ROUTINES WHERE ROUTINE_SCHEMA = DATABASE() AND ROUTINE_TYPE = 'PROCEDURE'");
            // Verificar todos los triggers con la cuenta instaladora en scripts/verificar-bd.ps1.
            // El usuario web no recibe TRIGGER (también permitiría modificarlos).
            if (verificarTriggers) exigir(connection, "TRIGGER", "SELECT TRIGGER_NAME FROM information_schema.TRIGGERS WHERE TRIGGER_SCHEMA = DATABASE()");
            exigir(connection, "COLUMN", "SELECT CONCAT(TABLE_NAME, '.', COLUMN_NAME) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE()");
            exigir(connection, "CONSTRAINT", "SELECT CONSTRAINT_NAME FROM information_schema.TABLE_CONSTRAINTS WHERE CONSTRAINT_SCHEMA = DATABASE()");
            exigir(connection, "INDEX", "SELECT DISTINCT INDEX_NAME FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE()");
            comprobarValor(connection, "SELECT @@session.time_zone", "-05:00", "Zona horaria de sesión incorrecta");
            comprobarValor(connection, "SELECT DEFAULT_CHARACTER_SET_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME = DATABASE()", "utf8mb4", "El esquema debe usar utf8mb4");
            comprobarValor(connection, "SELECT COUNT(*) FROM configuraciones_restaurante WHERE id_configuracion = 1", "1", "Falta configuración del restaurante");
            comprobarValor(connection, "SELECT COUNT(*) FROM secuencias_reserva WHERE id_secuencia = 1", "1", "Falta secuencia de reservas");
            comprobarValor(connection, "SELECT COUNT(*) FROM roles WHERE nombre IN ('CLIENTE','RECEPCIONISTA','ADMINISTRADOR')", "3", "Faltan roles oficiales");
            return null;
        });
    }

    static void verificarMotor(Connection connection) throws SQLException {
        var metadata = connection.getMetaData();
        if (!"MySQL".equals(metadata.getDatabaseProductName())) {
            throw new IllegalStateException("Se requiere MySQL; no se sustituye por H2 o MariaDB");
        }
        int major = metadata.getDatabaseMajorVersion();
        int minor = metadata.getDatabaseMinorVersion();
        String version = metadata.getDatabaseProductVersion();
        var matcher = java.util.regex.Pattern.compile("^(\\d+)\\.(\\d+)\\.(\\d+)").matcher(version);
        if (major < 8 || (major == 8 && minor == 0
                && (!matcher.find() || Integer.parseInt(matcher.group(3)) < 16))) {
            throw new IllegalStateException("Se requiere MySQL 8.0.16 o superior por los CHECK del SQL original");
        }
    }

    private void exigir(Connection connection, String clave, String sql) throws SQLException {
        Set<String> faltantes = new HashSet<>(Set.of(contrato.getProperty(clave).split(",")));
        try (var statement = connection.prepareStatement(sql); var rows = statement.executeQuery()) {
            while (rows.next()) faltantes.remove(rows.getString(1));
        }
        if (!faltantes.isEmpty()) {
            throw new IllegalStateException("Faltan objetos o visibilidad de metadatos " + clave + ": " + new java.util.TreeSet<>(faltantes));
        }
    }

    private void comprobarValor(Connection connection, String sql, String esperado, String mensaje) throws SQLException {
        try (var statement = connection.prepareStatement(sql); var rows = statement.executeQuery()) {
            if (!rows.next() || !esperado.equals(rows.getString(1))) throw new IllegalStateException(mensaje);
        }
    }

    public boolean responde() {
        try {
            return Integer.valueOf(1).equals(jdbc.queryForObject("SELECT 1", Integer.class));
        } catch (org.springframework.dao.DataAccessException exception) {
            return false;
        }
    }
}
