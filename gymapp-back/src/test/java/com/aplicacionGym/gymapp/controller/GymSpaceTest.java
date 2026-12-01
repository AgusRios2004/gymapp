package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.entity.Administrator;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.repository.AdministratorRepository;
import com.aplicacionGym.gymapp.repository.ProfessorRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 0006 (T1): espacios del gimnasio administrables por el ADMIN en /api/spaces. El rol sale de
 * la persona autenticada (AuthenticatedStaffService), no de lo que diga el front. La H2 se comparte
 * entre clases de test: cada test usa nombres de espacio propios.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GymSpaceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AdministratorRepository administratorRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    private RequestPostProcessor admin(String dni) {
        Administrator administrator = new Administrator();
        administrator.setName("Carla");
        administrator.setLastName("Pardo");
        administrator.setDni(dni);
        administrator.setPhone("1199001122");
        administrator.setEmail(dni + "@admins.test");
        administrator.setPassword("x");
        administratorRepository.save(administrator);
        return user(administrator.getEmail()).password("x").roles("ADMIN");
    }

    private RequestPostProcessor professor(String dni) {
        Professor professor = new Professor();
        professor.setName("Diego");
        professor.setLastName("Molina");
        professor.setDni(dni);
        professor.setPhone("1166778899");
        professor.setEmail(dni + "@profesores.test");
        professor.setPassword("x");
        professor.setActive(true);
        professorRepository.save(professor);
        return user(professor.getEmail()).password("x").roles("PROFESSOR");
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Map<String, Object> body) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private Map<String, Object> body(String key, Object value) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put(key, value);
        return body;
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("data");
    }

    private String message(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).get("message").asText();
    }

    private long createSpace(RequestPostProcessor admin, String name) throws Exception {
        return data(mockMvc.perform(json(post("/api/spaces"), body("name", name)).with(admin))
                .andExpect(status().isOk())).get("id").asLong();
    }

    private List<JsonNode> listSpaces(RequestPostProcessor as) throws Exception {
        List<JsonNode> spaces = new ArrayList<>();
        data(mockMvc.perform(get("/api/spaces").with(as)).andExpect(status().isOk())).forEach(spaces::add);
        return spaces;
    }

    private JsonNode spaceById(RequestPostProcessor as, long id) throws Exception {
        return listSpaces(as).stream()
                .filter(space -> space.get("id").asLong() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("El espacio " + id + " no está en GET /api/spaces"));
    }

    @Test
    @DisplayName("AC-0006-01: un ADMIN crea un espacio activo con el nombre recortado, y aparece en la lista")
    void ac_0006_01_unAdminCreaUnEspacioActivoConElNombreRecortado() throws Exception {
        RequestPostProcessor admin = admin("70600001");

        JsonNode created = data(mockMvc.perform(json(post("/api/spaces"), body("name", "  Sala 1 ")).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.succes").value(true)));

        assertThat(created.get("name").asText()).isEqualTo("Sala 1");
        assertThat(created.get("active").asBoolean()).isTrue();

        JsonNode listed = spaceById(admin, created.get("id").asLong());
        assertThat(listed.get("name").asText()).isEqualTo("Sala 1");
        assertThat(listed.get("active").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("AC-0006-01: la lista sale ordenada por nombre y la ve cualquier usuario autenticado")
    void ac_0006_01_laListaSaleOrdenadaPorNombreParaCualquierAutenticado() throws Exception {
        RequestPostProcessor admin = admin("70600011");
        createSpace(admin, "Zona orden 0601");
        createSpace(admin, "anexo orden 0601");
        createSpace(admin, "Medio orden 0601");

        List<String> names = listSpaces(professor("91600011")).stream()
                .map(space -> space.get("name").asText())
                .filter(name -> name.endsWith("orden 0601"))
                .toList();

        assertThat(names).containsExactly("anexo orden 0601", "Medio orden 0601", "Zona orden 0601");
    }

    @Test
    @DisplayName("AC-0006-02: un PROFESSOR no puede crear, renombrar ni dar de baja un espacio (403) y la lista no cambia")
    void ac_0006_02_unProfesorNoPuedeCrearRenombrarNiDarDeBaja() throws Exception {
        RequestPostProcessor admin = admin("70600002");
        RequestPostProcessor professor = professor("91600002");
        long id = createSpace(admin, "Salón 0602");
        String before = objectMapper.writeValueAsString(listSpaces(admin));

        String createMessage = message(mockMvc.perform(json(post("/api/spaces"), body("name", "Intruso 0602")).with(professor))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.succes").value(false)));
        String renameMessage = message(mockMvc.perform(json(put("/api/spaces/{id}", id), body("name", "Renombrado 0602")).with(professor))
                .andExpect(status().isForbidden()));
        String statusMessage = message(mockMvc.perform(json(patch("/api/spaces/{id}/status", id), body("active", false)).with(professor))
                .andExpect(status().isForbidden()));

        assertThat(List.of(createMessage, renameMessage, statusMessage))
                .allSatisfy(text -> assertThat(text).contains("No tenés permiso"));
        assertThat(objectMapper.writeValueAsString(listSpaces(admin))).isEqualTo(before);
    }

    @Test
    @DisplayName("AC-0006-03: un nombre repetido sin distinguir mayúsculas responde 409 al crear y al renombrar, y no crea nada")
    void ac_0006_03_unNombreRepetidoResponde409AlCrearYAlRenombrar() throws Exception {
        RequestPostProcessor admin = admin("70600003");
        long existing = createSpace(admin, "Sala 0603");
        long other = createSpace(admin, "Patio 0603");
        int before = listSpaces(admin).size();

        String createMessage = message(mockMvc.perform(json(post("/api/spaces"), body("name", "sala 0603 ")).with(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false)));
        assertThat(createMessage).contains("Sala 0603");

        mockMvc.perform(json(put("/api/spaces/{id}", other), body("name", "SALA 0603")).with(admin))
                .andExpect(status().isConflict());

        assertThat(listSpaces(admin)).hasSize(before);
        assertThat(spaceById(admin, other).get("name").asText()).isEqualTo("Patio 0603");

        // Renombrar un espacio a su propio nombre (aunque cambie mayúsculas) no es error.
        mockMvc.perform(json(put("/api/spaces/{id}", existing), body("name", "SALA 0603")).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("SALA 0603"));
    }

    @Test
    @DisplayName("AC-0006-04: un nombre vacío o de solo espacios responde 400 y no crea nada")
    void ac_0006_04_unNombreVacioODeSoloEspaciosResponde400() throws Exception {
        RequestPostProcessor admin = admin("70600004");
        long id = createSpace(admin, "Sala 0604");
        int before = listSpaces(admin).size();

        for (String name : new String[] {"", "   ", null}) {
            String text = message(mockMvc.perform(json(post("/api/spaces"), body("name", name)).with(admin))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.succes").value(false)));
            assertThat(text).isNotBlank();
        }
        mockMvc.perform(json(put("/api/spaces/{id}", id), body("name", "  ")).with(admin))
                .andExpect(status().isBadRequest());

        assertThat(listSpaces(admin)).hasSize(before);
        assertThat(spaceById(admin, id).get("name").asText()).isEqualTo("Sala 0604");
    }

    @Test
    @DisplayName("AC-0006-05: dar de baja deja el espacio inactivo sin borrarlo, es idempotente y se puede reactivar")
    void ac_0006_05_darDeBajaNoBorraEsIdempotenteYSeReactiva() throws Exception {
        RequestPostProcessor admin = admin("70600005");
        long id = createSpace(admin, "Sala 0605");

        mockMvc.perform(json(patch("/api/spaces/{id}/status", id), body("active", false)).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
        assertThat(spaceById(admin, id).get("active").asBoolean()).isFalse();

        mockMvc.perform(json(patch("/api/spaces/{id}/status", id), body("active", false)).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
        assertThat(spaceById(admin, id).get("active").asBoolean()).isFalse();
        assertThat(spaceById(admin, id).get("name").asText()).isEqualTo("Sala 0605");

        mockMvc.perform(json(patch("/api/spaces/{id}/status", id), body("active", true)).with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
        assertThat(spaceById(admin, id).get("active").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("AC-0006-05: no hay DELETE de espacios")
    void ac_0006_05_noHayDeleteDeEspacios() throws Exception {
        RequestPostProcessor admin = admin("70600015");
        long id = createSpace(admin, "Sala 0605 sin delete");

        mockMvc.perform(delete("/api/spaces/{id}", id).with(admin))
                .andExpect(status().isMethodNotAllowed());

        assertThat(spaceById(admin, id).get("active").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("AC-0006-06: renombrar o cambiar el estado de un espacio inexistente responde 404 con el id en el mensaje")
    void ac_0006_06_unEspacioInexistenteResponde404ConElId() throws Exception {
        RequestPostProcessor admin = admin("70600006");
        long missing = 987_600_006L;

        String renameMessage = message(mockMvc.perform(json(put("/api/spaces/{id}", missing), body("name", "Fantasma 0606")).with(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.succes").value(false)));
        String statusMessage = message(mockMvc.perform(json(patch("/api/spaces/{id}/status", missing), body("active", false)).with(admin))
                .andExpect(status().isNotFound()));

        assertThat(renameMessage).contains(String.valueOf(missing)).contains("espacio");
        assertThat(statusMessage).contains(String.valueOf(missing)).contains("espacio");
    }
}
