package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.entity.GymSpace;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.repository.GymSpaceRepository;
import com.aplicacionGym.gymapp.repository.ProfessorRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 0006 (T2): la clase lleva un espacio obligatorio, existente y activo, y un horario HH:mm con
 * fin posterior al inicio. La H2 se comparte entre clases de test: cada test usa su profesor y su
 * espacio para no chocar con las clases de otro.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class GroupClassSpaceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private GymSpaceRepository gymSpaceRepository;

    private Professor saveProfessor(String dni) {
        Professor professor = new Professor();
        professor.setName("Hugo");
        professor.setLastName("Ibarra");
        professor.setDni(dni);
        professor.setPhone("1188990011");
        professor.setEmail(dni + "@profesores.test");
        professor.setPassword("x");
        professor.setActive(true);
        return professorRepository.save(professor);
    }

    private GymSpace saveSpace(String name, boolean active) {
        GymSpace space = new GymSpace();
        space.setName(name);
        space.setActive(active);
        return gymSpaceRepository.save(space);
    }

    private Map<String, Object> classPayload(String className, Professor professor, Long spaceId, String startTime, String endTime) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("className", className);
        payload.put("professor", Map.of("id", professor.getId()));
        payload.put("daysOfWeek", List.of("MONDAY"));
        payload.put("startTime", startTime);
        payload.put("endTime", endTime);
        payload.put("capacity", 20);
        if (spaceId != null) {
            payload.put("space", Map.of("id", spaceId));
        }
        return payload;
    }

    private ResultActions postClass(Map<String, Object> payload) throws Exception {
        return mockMvc.perform(post("/api/classes")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    private ResultActions putClass(long id, Map<String, Object> payload) throws Exception {
        return mockMvc.perform(put("/api/classes/{id}", id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(payload)));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private JsonNode allClasses() throws Exception {
        return body(mockMvc.perform(get("/api/classes")).andExpect(status().isOk())).get("data");
    }

    private JsonNode classById(long id) throws Exception {
        for (JsonNode groupClass : allClasses()) {
            if (groupClass.get("id").asLong() == id) {
                return groupClass;
            }
        }
        throw new AssertionError("La clase " + id + " no está en GET /api/classes");
    }

    private boolean existsClassNamed(String className) throws Exception {
        for (JsonNode groupClass : allClasses()) {
            if (className.equals(groupClass.path("className").asText())) {
                return true;
            }
        }
        return false;
    }

    @Test
    @DisplayName("AC-0006-07: crear una clase con un espacio activo responde 200 y GET la devuelve con su espacio")
    void ac_0006_07_laClaseSeCreaConUnEspacioActivoYGetLoDevuelve() throws Exception {
        Professor professor = saveProfessor("91600701");
        GymSpace space = saveSpace("Sala 0607", true);

        JsonNode created = body(postClass(classPayload("Funcional 0607", professor, space.getId(), "10:00", "11:00"))
                .andExpect(status().isOk())).get("data");
        assertThat(created.get("space").get("id").asLong()).isEqualTo(space.getId());
        assertThat(created.get("space").get("name").asText()).isEqualTo("Sala 0607");

        JsonNode listed = classById(created.get("id").asLong());
        assertThat(listed.get("space").get("id").asLong()).isEqualTo(space.getId());
        assertThat(listed.get("space").get("name").asText()).isEqualTo("Sala 0607");
        assertThat(listed.get("space").get("active").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("AC-0006-08: sin espacio responde 400, con uno inexistente 404 y con uno inactivo 409; en ningún caso se crea la clase")
    void ac_0006_08_sinEspacio400Inexistente404Inactivo409YNoSeCrea() throws Exception {
        Professor professor = saveProfessor("91600801");
        GymSpace inactive = saveSpace("Depósito 0608", false);
        long missing = 987_600_008L;

        String noSpace = body(postClass(classPayload("Sin espacio 0608", professor, null, "10:00", "11:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.succes").value(false))).get("message").asText();
        assertThat(noSpace).contains("espacio");

        Map<String, Object> spaceWithoutId = classPayload("Sin espacio 0608", professor, null, "10:00", "11:00");
        spaceWithoutId.put("space", new LinkedHashMap<>());
        postClass(spaceWithoutId).andExpect(status().isBadRequest());

        String notFound = body(postClass(classPayload("Inexistente 0608", professor, missing, "10:00", "11:00"))
                .andExpect(status().isNotFound())).get("message").asText();
        assertThat(notFound).contains(String.valueOf(missing));

        String inactiveMessage = body(postClass(classPayload("Inactivo 0608", professor, inactive.getId(), "10:00", "11:00"))
                .andExpect(status().isConflict())).get("message").asText();
        assertThat(inactiveMessage).contains("Depósito 0608");

        assertThat(existsClassNamed("Sin espacio 0608")).isFalse();
        assertThat(existsClassNamed("Inexistente 0608")).isFalse();
        assertThat(existsClassNamed("Inactivo 0608")).isFalse();
    }

    @Test
    @DisplayName("AC-0006-09: una clase cuyo espacio se dio de baja después se puede editar manteniendo ese espacio")
    void ac_0006_09_unaClaseConservaSuEspacioDadoDeBajaAlEditarse() throws Exception {
        Professor professor = saveProfessor("91600901");
        GymSpace space = saveSpace("Sala 0609", true);
        long id = body(postClass(classPayload("Yoga 0609", professor, space.getId(), "10:00", "11:00"))
                .andExpect(status().isOk())).get("data").get("id").asLong();

        space.setActive(false);
        gymSpaceRepository.save(space);

        putClass(id, classPayload("Yoga suave 0609", professor, space.getId(), "10:00", "11:00"))
                .andExpect(status().isOk());

        JsonNode updated = classById(id);
        assertThat(updated.get("className").asText()).isEqualTo("Yoga suave 0609");
        assertThat(updated.get("space").get("id").asLong()).isEqualTo(space.getId());
        assertThat(updated.get("space").get("active").asBoolean()).isFalse();
    }

    @Test
    @DisplayName("AC-0006-09: la excepción vale solo para el espacio que la clase ya tenía; cambiar a otro espacio inactivo responde 409")
    void ac_0006_09_cambiarAOtroEspacioInactivoResponde409() throws Exception {
        Professor professor = saveProfessor("91600902");
        GymSpace own = saveSpace("Sala 0619", true);
        GymSpace otherInactive = saveSpace("Depósito 0619", false);
        long id = body(postClass(classPayload("Pilates 0619", professor, own.getId(), "10:00", "11:00"))
                .andExpect(status().isOk())).get("data").get("id").asLong();

        putClass(id, classPayload("Pilates 0619", professor, otherInactive.getId(), "10:00", "11:00"))
                .andExpect(status().isConflict());
        putClass(id, classPayload("Pilates 0619", professor, null, "10:00", "11:00"))
                .andExpect(status().isBadRequest());

        assertThat(classById(id).get("space").get("id").asLong()).isEqualTo(own.getId());
    }

    @Test
    @DisplayName("AC-0006-10: un fin igual o anterior al inicio, o una hora que no es HH:mm, responde 400 y no crea la clase")
    void ac_0006_10_horarioInvalidoResponde400() throws Exception {
        Professor professor = saveProfessor("91601001");
        GymSpace space = saveSpace("Sala 0610", true);
        String[][] invalid = {
                {"10:00", "10:00"}, {"11:00", "10:00"}, {"25:00", "26:00"}, {"10:00", "25:00"},
                {"10", "11:00"}, {"", "11:00"}, {"10:00", ""}, {"10:60", "11:00"}, {"9:00", "10:00"}
        };

        for (String[] times : invalid) {
            String message = body(postClass(classPayload("Horario 0610", professor, space.getId(), times[0], times[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.succes").value(false))).get("message").asText();
            assertThat(message).as("mensaje para %s–%s", times[0], times[1]).isNotBlank();
        }
        Map<String, Object> withoutTimes = classPayload("Horario 0610", professor, space.getId(), "10:00", "11:00");
        withoutTimes.remove("startTime");
        postClass(withoutTimes).andExpect(status().isBadRequest());

        assertThat(existsClassNamed("Horario 0610")).isFalse();
    }

    @Test
    @DisplayName("AC-0006-10: el horario se valida antes que el espacio (horario inválido y sin espacio responde 400, no 404)")
    void ac_0006_10_elHorarioSeValidaAntesQueElEspacio() throws Exception {
        Professor professor = saveProfessor("91601002");

        String message = body(postClass(classPayload("Orden 0610", professor, 987_600_010L, "11:00", "10:00"))
                .andExpect(status().isBadRequest())).get("message").asText();

        assertThat(message).contains("11:00").contains("10:00");
    }
}
