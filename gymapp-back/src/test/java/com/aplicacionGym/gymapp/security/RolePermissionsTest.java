package com.aplicacionGym.gymapp.security;

import com.aplicacionGym.gymapp.entity.Administrator;
import com.aplicacionGym.gymapp.entity.Client;
import com.aplicacionGym.gymapp.entity.Person;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.repository.PersonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Spec 0018. Con JWT reales: los roles salen de la base, como en producción. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RolePermissionsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PersonRepository people;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtUtil jwt;

    private Person admin;
    private Person professor;
    private Client student;
    private Client other;

    @BeforeEach
    void setUp() {
        Professor p = new Professor();
        p.setActive(true);
        admin = save(new Administrator(), "91800001");
        professor = save(p, "91800002");
        student = save(client(), "91800003");
        other = save(client(), "91800004");
    }

    private Client client() {
        Client client = new Client();
        client.setActive(true);
        client.setRoutines(new java.util.ArrayList<>());
        return client;
    }

    private <T extends Person> T save(T person, String dni) {
        person.setName("Test");
        person.setLastName("Roles");
        person.setDni(dni);
        person.setPhone("1133445566");
        person.setEmail(dni + "@roles.test");
        person.setPassword(encoder.encode("secreta-" + dni));
        return people.saveAndFlush(person);
    }

    private ResultActions call(Person as, HttpMethod method, String path, String body) throws Exception {
        return mockMvc.perform(request(method, path)
                .header("Authorization", "Bearer " + jwt.generateToken(as.getEmail()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions get(Person as, String path) throws Exception {
        return call(as, HttpMethod.GET, path, "");
    }

    private void forbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.succes").value(false));
    }

    private ResultActions login(Person person, String password) throws Exception {
        return mockMvc.perform(request(HttpMethod.POST, "/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + person.getEmail() + "\",\"password\":\"" + password + "\"}"));
    }

    private static final String PERSON = "{\"name\":\"Eva\",\"lastName\":\"X\",\"dni\":\"91800009\","
            + "\"phone\":\"1133445566\",\"email\":\"eva@roles.test\",\"password\":\"clave-eva\"}";

    @Test
    @DisplayName("AC-0018-01: solo ADMIN maneja administradores")
    void administrators() throws Exception {
        for (Person as : new Person[] { professor, student }) {
            forbidden(get(as, "/api/administrators"));
            forbidden(call(as, HttpMethod.POST, "/api/administrators", PERSON));
            forbidden(call(as, HttpMethod.PUT, "/api/administrators/" + admin.getId(), PERSON));
            forbidden(call(as, HttpMethod.DELETE, "/api/administrators/" + admin.getId(), ""));
        }
        get(admin, "/api/administrators").andExpect(status().isOk());
        call(admin, HttpMethod.POST, "/api/administrators", PERSON).andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0018-02: el staff lee profesores y solo ADMIN los maneja")
    void professors() throws Exception {
        String path = "/api/professors/" + professor.getId();
        for (Person as : new Person[] { professor, student }) {
            forbidden(call(as, HttpMethod.POST, "/api/professors", PERSON));
            forbidden(call(as, HttpMethod.PUT, path, PERSON));
            forbidden(call(as, HttpMethod.DELETE, path, ""));
        }
        forbidden(get(student, "/api/professors"));
        get(professor, "/api/professors").andExpect(status().isOk());
        call(admin, HttpMethod.POST, "/api/professors", PERSON).andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0018-03: un alumno ve lo suyo y no lo de otro")
    void ownData() throws Exception {
        String[] paths = { "/api/clients/%d", "/api/clients/%d/routines", "/api/clients/%d/water",
                "/api/clients/%d/nutrition/meals", "/api/clients/%d/supplements",
                "/api/physical-records/client/%d", "/api/exercise-logs/client/%d",
                "/api/assistance/client/%d", "/api/clients-info-controller/%d/payments",
                "/api/clients-info-controller/%d/products" };
        for (String path : paths) {
            get(student, path.formatted(student.getId())).andExpect(status().isOk());
            forbidden(get(student, path.formatted(other.getId())));
            get(professor, path.formatted(other.getId())).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("AC-0018-04: un alumno no lista datos del gimnasio ni escribe")
    void studentLimits() throws Exception {
        for (String path : new String[] { "/api/clients", "/api/payments", "/api/reports/monthly",
                "/api/dashboard/stats", "/api/assistance/date", "/api/routines", "/api/classes/1/students" }) {
            forbidden(get(student, path));
        }
        String own = "/api/clients/" + student.getId();
        forbidden(call(student, HttpMethod.PUT, own, PERSON));
        forbidden(call(student, HttpMethod.DELETE, own, ""));
        forbidden(call(student, HttpMethod.POST, own + "/water/add?amountMl=100", ""));
        forbidden(call(student, HttpMethod.POST, "/api/exercise-logs", "{}"));
        forbidden(call(student, HttpMethod.POST, "/api/products", "{}"));
        for (String path : new String[] { "/api/classes", "/api/spaces", "/api/exercises" }) {
            get(student, path).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("AC-0018-05: la API no devuelve contraseñas")
    void noPasswords() throws Exception {
        for (ResultActions result : new ResultActions[] { get(admin, "/api/professors"),
                get(admin, "/api/professors/" + professor.getId()),
                call(admin, HttpMethod.POST, "/api/professors", PERSON) }) {
            String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            assertThat(body).doesNotContain("password").doesNotContain("$2a$");
        }
        Person created = people.findByEmail("eva@roles.test").orElseThrow();
        assertThat(encoder.matches("clave-eva", created.getPassword())).isTrue();
    }

    @Test
    @DisplayName("AC-0018-06: el hash guardado no sirve para entrar")
    void hashIsNotAPassword() throws Exception {
        login(professor, professor.getPassword()).andExpect(status().isUnauthorized());
        login(professor, "secreta-91800002").andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0018-07: una contraseña vieja en texto plano entra y queda hasheada")
    void legacyPassword() throws Exception {
        student.setPassword("vieja123");
        people.saveAndFlush(student);
        login(student, "otra").andExpect(status().isUnauthorized());
        login(student, "vieja123").andExpect(status().isOk());
        String stored = people.findByEmail(student.getEmail()).orElseThrow().getPassword();
        assertThat(encoder.matches("vieja123", stored)).isTrue();
        login(student, stored).andExpect(status().isUnauthorized());

        other.setPassword(null);
        people.saveAndFlush(other);
        login(other, "x").andExpect(status().isUnauthorized());
    }
}
