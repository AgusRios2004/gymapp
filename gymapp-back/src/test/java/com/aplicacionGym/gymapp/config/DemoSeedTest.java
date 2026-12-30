package com.aplicacionGym.gymapp.config;

import com.aplicacionGym.gymapp.GymappApplication;
import com.aplicacionGym.gymapp.dto.request.LoginRequestDTO;
import com.aplicacionGym.gymapp.dto.response.LoginResponseDTO;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.repository.ProfessorRepository;
import com.aplicacionGym.gymapp.repository.WaterLogRepository;
import com.aplicacionGym.gymapp.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spec 0019: los datos de prueba solo se cargan en la demo, a pedido, sobre una base vacía y con la
 * contraseña que llega por entorno.
 *
 * Cada test arranca la app entera contra su propia base H2 en memoria (no la compartida de los demás
 * tests) y con argumentos de línea de comandos, que le ganan al app.seed.enabled=false de
 * src/test/resources/application.properties. ddl-auto=update deja las tablas vivas después de
 * cerrar el contexto, para poder contar filas aunque el arranque haya fallado.
 */
class DemoSeedTest {

    private static final String PASSWORD = "clave-de-la-demo-solo-tests";

    @Test
    @DisplayName("AC-0019-01: sin app.seed.enabled los cargadores de datos de prueba no se crean")
    void ac_0019_01_sinLaPropiedadLosCargadoresNoSeCrean() {
        for (Class<?> cargador : List.of(DataLoader.class, HeavyDataLoader.class)) {
            ConditionalOnProperty condicion = cargador.getAnnotation(ConditionalOnProperty.class);
            assertThat(condicion).as(cargador.getSimpleName() + " tiene que depender de app.seed.enabled").isNotNull();
            assertThat(condicion.name()).containsExactly("app.seed.enabled");
            assertThat(condicion.havingValue()).isEqualTo("true");
            assertThat(condicion.matchIfMissing())
                    .as(cargador.getSimpleName() + " no puede correr si la propiedad falta")
                    .isFalse();
        }
    }

    @Test
    @DisplayName("AC-0019-02: con el seed prendido y la contraseña definida, la base vacía se carga y el admin entra")
    void ac_0019_02_seedPrendidoCargaLaBaseVaciaYElAdminEntra() throws SQLException {
        String url = urlNueva();

        try (ConfigurableApplicationContext ctx = arrancar(url, "--app.seed.enabled=true", "--APP_SEED_PASSWORD=" + PASSWORD)) {
            assertThat(contar(url, "person")).isGreaterThan(0);

            LoginRequestDTO login = new LoginRequestDTO();
            login.setEmail("admin@gymapp.com");
            login.setPassword(PASSWORD);
            LoginResponseDTO respuesta = ctx.getBean(AuthService.class).login(login);

            assertThat(respuesta.getToken()).isNotBlank();
            assertThat(respuesta.getRole()).isEqualTo("ADMIN");
        }
    }

    @Test
    @DisplayName("AC-0019-03: con el seed prendido y una persona ya cargada, no se agrega nada")
    void ac_0019_03_conUnaPersonaCargadaNoSeAgregaNada() throws SQLException {
        String url = urlNueva();

        try (ConfigurableApplicationContext ctx = arrancar(url, "--app.seed.enabled=false")) {
            Professor profe = new Professor();
            profe.setName("Única");
            profe.setLastName("Profesora");
            profe.setDni("70707070");
            profe.setPhone("1100000000");
            profe.setEmail("unica@gimnasio-real.test");
            profe.setPassword("x");
            profe.setActive(true);
            ctx.getBean(ProfessorRepository.class).save(profe);
        }
        long personas = contar(url, "person");
        long alumnos = contar(url, "client");
        long pagos = contar(url, "payment");

        try (ConfigurableApplicationContext ignored = arrancar(url, "--app.seed.enabled=true", "--APP_SEED_PASSWORD=" + PASSWORD)) {
            assertThat(contar(url, "person")).isEqualTo(personas).isEqualTo(1);
            assertThat(contar(url, "client")).isEqualTo(alumnos);
            assertThat(contar(url, "payment")).isEqualTo(pagos);
        }
    }

    @Test
    @DisplayName("AC-0019-04: con el seed prendido y sin APP_SEED_PASSWORD, la app no arranca y lo dice")
    void ac_0019_04_sinContraseñaLaAppNoArranca() {
        for (String valor : new String[] {"--APP_SEED_PASSWORD=", "--APP_SEED_PASSWORD=   "}) {
            String url = urlNueva();
            assertThatThrownBy(() -> arrancar(url, "--app.seed.enabled=true", valor).close())
                    .as("con " + valor)
                    .satisfies(e -> assertThat(cadenaDeMensajes(e)).contains("APP_SEED_PASSWORD"));
        }
    }

    @Test
    @DisplayName("AC-0019-05: si el seed falla a mitad de camino, la app no arranca y la base queda sin personas")
    void ac_0019_05_siElSeedFallaNoQuedanDatosAMedias() throws SQLException {
        String url = urlNueva();

        assertThatThrownBy(() -> new SpringApplicationBuilder(GymappApplication.class, RepositorioQueFalla.class)
                .run(argumentos(url, "--app.seed.enabled=true", "--APP_SEED_PASSWORD=" + PASSWORD)).close())
                .satisfies(e -> assertThat(cadenaDeMensajes(e)).contains("falla simulada a mitad del seed"));

        assertThat(contar(url, "person")).isZero();
    }

    @Test
    @DisplayName("AC-0019-06: el código del backend no tiene contraseñas de prueba ni DROP TABLE")
    void ac_0019_06_sinContraseñasFijasNiDropTable() throws IOException {
        List<String> prohibidos = List.of("admin123", "marcos123", "sofia123", "alumno123", "DROP TABLE");
        List<String> hallazgos = new ArrayList<>();

        try (Stream<Path> archivos = Files.walk(Path.of("src/main"))) {
            for (Path archivo : archivos.filter(Files::isRegularFile).toList()) {
                String contenido = Files.readString(archivo);
                for (String prohibido : prohibidos) {
                    if (contenido.contains(prohibido)) {
                        hallazgos.add(archivo + " → " + prohibido);
                    }
                }
            }
        }

        assertThat(hallazgos).isEmpty();
    }

    /** Falla en el último paso del seed pesado, cuando ya se guardaron personas, alumnos y pagos. */
    @Configuration
    static class RepositorioQueFalla {
        @Bean
        static BeanPostProcessor waterLogQueFalla() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String nombre) {
                    if (!(bean instanceof WaterLogRepository)) {
                        return bean;
                    }
                    return Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {WaterLogRepository.class},
                            (proxy, metodo, args) -> {
                                if (metodo.getName().equals("saveAll")) {
                                    throw new IllegalStateException("falla simulada a mitad del seed");
                                }
                                try {
                                    return metodo.invoke(bean, args);
                                } catch (InvocationTargetException e) {
                                    throw e.getCause();
                                }
                            });
                }
            };
        }
    }

    private static ConfigurableApplicationContext arrancar(String url, String... extra) {
        return new SpringApplicationBuilder(GymappApplication.class).run(argumentos(url, extra));
    }

    private static String[] argumentos(String url, String... extra) {
        List<String> args = new ArrayList<>(List.of(
                "--spring.datasource.url=" + url,
                "--spring.jpa.hibernate.ddl-auto=update",
                "--server.port=0"));
        args.addAll(List.of(extra));
        return args.toArray(String[]::new);
    }

    private static String urlNueva() {
        return "jdbc:h2:mem:seed_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    }

    private static long contar(String url, String tabla) throws SQLException {
        try (Connection conexion = DriverManager.getConnection(url, "sa", "");
             ResultSet rs = conexion.createStatement().executeQuery("select count(*) from " + tabla)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static String cadenaDeMensajes(Throwable e) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = e; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append(" | ");
        }
        return sb.toString();
    }
}
