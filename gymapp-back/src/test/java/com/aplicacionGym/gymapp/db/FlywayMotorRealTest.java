package com.aplicacionGym.gymapp.db;

import com.aplicacionGym.gymapp.GymappApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Spec 0021 / ADR-0013 contra un motor real (MySQL 8 o TiDB), no H2.
 *
 * <p>Solo corre si está {@code TEST_DB_HOST}: lo hace el job de CI {@code db-motores-test.yml}, con un TiDB y una
 * MySQL 8 de servicio. En la compuerta local se saltea (ADR-0005: sin Docker). En local, con un motor descartable:
 * {@code docker run --rm -p 4000:4000 pingcap/tidb:v8.5.1} y
 * {@code TEST_DB_HOST=127.0.0.1 TEST_DB_PORT=4000 TEST_DB_USER=root ./mvnw test -Dtest=FlywayMotorRealTest}.
 *
 * <p>El deploy del 30/12/2026 falló en el baseline sobre TiDB y los tests de H2 no lo vieron: este test reproduce
 * la demo (tablas creadas por Hibernate con {@code ddl-auto=update}, sin historial de Flyway). Crea y borra bases
 * {@code gymapp_motor_*}: NUNCA apuntarlo a producción.
 */
@EnabledIfEnvironmentVariable(named = "TEST_DB_HOST", matches = ".+")
class FlywayMotorRealTest {

    private static final String HOST = System.getenv("TEST_DB_HOST");
    private static final String PORT = Objects.requireNonNullElse(System.getenv("TEST_DB_PORT"), "3306");
    private static final String USER = Objects.requireNonNullElse(System.getenv("TEST_DB_USER"), "root");
    private static final String PASSWORD = Objects.requireNonNullElse(System.getenv("TEST_DB_PASSWORD"), "");

    private final List<String> basesCreadas = new ArrayList<>();

    @Test
    @DisplayName("AC-0021-01 en motor real: sobre una base vacía Flyway ejecuta V1 y la app arranca validando")
    void baseVaciaEjecutaV1YValida() throws SQLException {
        String base = baseNueva();

        try (ConfigurableApplicationContext ctx = arrancar(base, "--spring.jpa.hibernate.ddl-auto=validate")) {
            assertThat(ctx.getBean(Flyway.class).info().current().getVersion().getVersion()).isEqualTo("1");
        }
        assertThat(historial(base)).containsExactly("1 SQL true");
    }

    @Test
    @DisplayName("AC-0021-03 en motor real: una base creada por Hibernate (como la demo) y sin historial queda con baseline en 1 y valida")
    void baseCreadaPorHibernateHaceBaselineYValida() throws SQLException {
        String base = baseNueva();
        // Como la demo antes de Flyway: el esquema lo armó Hibernate con ddl-auto=update.
        arrancar(base, "--spring.flyway.enabled=false", "--spring.jpa.hibernate.ddl-auto=update").close();
        ejecutar(base, "INSERT INTO person (name, last_name, dni, phone, email, password) "
                + "VALUES ('Ada', 'Admin', '11111111', '1100000000', 'ada@test.com', 'x')");

        arrancar(base, "--spring.jpa.hibernate.ddl-auto=validate").close();

        assertThat(historial(base)).containsExactly("1 BASELINE true");
        assertThat(contar(base, "person")).isEqualTo(1);
    }

    @Test
    @DisplayName("AC-0021-03 en motor real: después del baseline se aplica una migración nueva")
    void despuesDelBaselineAplicaUnaMigracionNueva() throws SQLException {
        String base = baseNueva();
        arrancar(base, "--spring.flyway.enabled=false", "--spring.jpa.hibernate.ddl-auto=update").close();

        arrancar(base, "--spring.jpa.hibernate.ddl-auto=validate",
                "--spring.flyway.locations=classpath:db/migration,classpath:db/migracion-de-prueba").close();

        assertThat(historial(base)).containsExactly("1 BASELINE true", "2 SQL true");
        assertThat(contar(base, "tabla_de_prueba_v2")).isZero();
    }

    @AfterEach
    void borrarBases() throws SQLException {
        for (String base : basesCreadas) {
            ejecutar(null, "DROP DATABASE IF EXISTS `" + base + "`");
        }
    }

    private String baseNueva() throws SQLException {
        String base = "gymapp_motor_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        ejecutar(null, "CREATE DATABASE `" + base + "`");
        basesCreadas.add(base);
        return base;
    }

    private static ConfigurableApplicationContext arrancar(String base, String... extra) {
        List<String> argumentos = new ArrayList<>(List.of(
                "--spring.datasource.url=" + url(base),
                "--spring.datasource.username=" + USER,
                "--spring.datasource.password=" + PASSWORD,
                "--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
                "--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect",
                "--server.port=0"));
        argumentos.addAll(List.of(extra));
        return new SpringApplicationBuilder(GymappApplication.class).run(argumentos.toArray(String[]::new));
    }

    private static String url(String base) {
        return "jdbc:mysql://" + HOST + ":" + PORT + "/" + (base == null ? "" : base)
                + "?sslMode=DISABLED&allowPublicKeyRetrieval=true";
    }

    private static void ejecutar(String base, String sql) throws SQLException {
        try (Connection conexion = DriverManager.getConnection(url(base), USER, PASSWORD)) {
            conexion.createStatement().execute(sql);
        }
    }

    private static int contar(String base, String tabla) throws SQLException {
        try (Connection conexion = DriverManager.getConnection(url(base), USER, PASSWORD);
             ResultSet rs = conexion.createStatement().executeQuery("SELECT COUNT(*) FROM `" + tabla + "`")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static List<String> historial(String base) throws SQLException {
        List<String> filas = new ArrayList<>();
        try (Connection conexion = DriverManager.getConnection(url(base), USER, PASSWORD);
             ResultSet rs = conexion.createStatement().executeQuery(
                     "SELECT version, type, success FROM flyway_schema_history ORDER BY installed_rank")) {
            while (rs.next()) {
                filas.add(rs.getString(1) + " " + rs.getString(2) + " " + rs.getBoolean(3));
            }
        }
        return filas;
    }
}
