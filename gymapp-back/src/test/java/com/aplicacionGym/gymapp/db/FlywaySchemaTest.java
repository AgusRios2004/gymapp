package com.aplicacionGym.gymapp.db;

import com.aplicacionGym.gymapp.GymappApplication;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import validacion.esquema.EjercicioConColumnaDeMas;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spec 0021 / ADR-0013: el esquema lo arma Flyway con db/migration y Hibernate solo lo valida.
 *
 * Cada test arranca la app contra su propia base H2 (no la compartida del resto de los tests).
 */
class FlywaySchemaTest {

    @Test
    @DisplayName("AC-0021-01: sobre una base vacía, Flyway crea todo lo que piden las entidades y la app arranca validando")
    void ac_0021_01_flywayCreaElEsquemaYHibernateLoValida() {
        try (ConfigurableApplicationContext ctx = arrancar(urlNueva())) {
            assertThat(ctx.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
            assertThat(ctx.getBean(Flyway.class).info().current().getVersion().getVersion()).isEqualTo("1");
        }
    }

    @Test
    @DisplayName("AC-0021-02: si una entidad pide una columna que ninguna migración crea, la app no arranca y dice cuál")
    void ac_0021_02_columnaSinMigracionFrenaElArranque() {
        assertThatThrownBy(() -> new SpringApplicationBuilder(GymappApplication.class, ConEntidadDeMas.class)
                .run(argumentos(urlNueva())).close())
                .satisfies(e -> assertThat(cadenaDeMensajes(e))
                        .contains("columna_inexistente")
                        .contains("exercise"));
    }

    @Test
    @DisplayName("AC-0021-03: sobre una base con las tablas ya creadas y sin historial, Flyway hace baseline en la versión 1")
    void ac_0021_03_baseExistenteQuedaConBaselineEnVersionUno() throws SQLException {
        String url = urlNueva();
        try (Connection conexion = DriverManager.getConnection(url, "sa", "")) {
            conexion.createStatement().execute("RUNSCRIPT FROM 'classpath:db/migration/V1__esquema_inicial.sql'");
        }

        try (ConfigurableApplicationContext ignored = arrancar(url);
             Connection conexion = DriverManager.getConnection(url, "sa", "");
             ResultSet rs = conexion.createStatement().executeQuery(
                     "select \"version\", \"type\", \"success\" from \"flyway_schema_history\" order by \"installed_rank\"")) {
            List<String> filas = new ArrayList<>();
            while (rs.next()) {
                filas.add(rs.getString(1) + " " + rs.getString(2) + " " + rs.getBoolean(3));
            }
            assertThat(filas)
                    .as("una fila de baseline en la versión 1 y ninguna ejecución de V1")
                    .contains("1 BASELINE true")
                    .noneMatch(fila -> fila.contains(" SQL "));
        }
    }

    @Test
    @DisplayName("AC-0021-04: la configuración de producción no deja a Hibernate tocar el esquema ni loguear el SQL por defecto")
    void ac_0021_04_produccionSinDdlUpdateNiShowSql() throws IOException {
        String propiedades = Files.readString(Path.of("src/main/resources/application.properties"));

        assertThat(propiedades).doesNotContainPattern("(?m)^\\s*spring\\.jpa\\.hibernate\\.ddl-auto\\s*=\\s*(update|create|create-drop)\\s*$");
        assertThat(propiedades).doesNotContainPattern("(?m)^\\s*spring\\.jpa\\.show-sql\\s*=\\s*true\\s*$");
        assertThat(propiedades).containsPattern("(?m)^\\s*spring\\.jpa\\.hibernate\\.ddl-auto\\s*=\\s*validate\\s*$");
    }

    /** Suma al escaneo de entidades una que pide una columna que V1 no crea. */
    @Configuration
    @EntityScan(basePackages = {"com.aplicacionGym.gymapp.entity"}, basePackageClasses = EjercicioConColumnaDeMas.class)
    static class ConEntidadDeMas {
    }

    private static ConfigurableApplicationContext arrancar(String url) {
        return new SpringApplicationBuilder(GymappApplication.class).run(argumentos(url));
    }

    private static String[] argumentos(String url) {
        return new String[] {"--spring.datasource.url=" + url, "--server.port=0"};
    }

    private static String urlNueva() {
        return "jdbc:h2:mem:flyway_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    }

    private static String cadenaDeMensajes(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = e; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append(" | ");
        }
        return sb.toString();
    }
}
