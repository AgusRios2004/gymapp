package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.entity.GymSpace;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.repository.GymSpaceRepository;
import com.aplicacionGym.gymapp.repository.ProfessorRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.aplicacionGym.gymapp.entity.GroupClass;
import com.aplicacionGym.gymapp.repository.GroupClassRepository;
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
 * Spec 0006 (T3): choques de espacio y de profesor entre clases. La H2 se comparte entre clases de
 * test: cada test usa su profesor y su espacio (y días propios cuando hace falta) para no chocar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class GroupClassConflictTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private GroupClassRepository groupClassRepository;

    @Autowired
    private GymSpaceRepository gymSpaceRepository;

    private Professor saveProfessor(String dni, String name) {
        Professor professor = new Professor();
        professor.setName(name);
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
        return classPayload(className, professor, spaceId, List.of("MONDAY"), startTime, endTime);
    }

    private Map<String, Object> classPayload(String className, Professor professor, Long spaceId, List<String> days, String startTime, String endTime) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("className", className);
        payload.put("professor", Map.of("id", professor.getId()));
        payload.put("daysOfWeek", days);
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

    private long createOk(Map<String, Object> payload) throws Exception {
        return body(postClass(payload).andExpect(status().isOk())).get("data").get("id").asLong();
    }

    @Test
    @DisplayName("AC-0006-11: mismo espacio, mismo día y horario superpuesto responde 409 con espacio, día, horario y clase; no se crea")
    void ac_0006_11_choqueDeEspacio() throws Exception {
        Professor p1 = saveProfessor("91601101", "Ana");
        Professor p2 = saveProfessor("91601102", "Beto");
        GymSpace space = saveSpace("Sala 0611", true);
        createOk(classPayload("Crossfit 0611", p1, space.getId(), "10:00", "11:00"));

        String message = body(postClass(classPayload("Zumba 0611", p2, space.getId(), "10:30", "11:30"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false))).get("message").asText();

        assertThat(message).isEqualTo("El espacio Sala 0611 ya está ocupado el lunes de 10:00 a 11:00 por la clase Crossfit 0611.");
        assertThat(existsClassNamed("Zumba 0611")).isFalse();
    }

    @Test
    @DisplayName("AC-0006-11: un horario contenido en otro del mismo espacio también choca")
    void ac_0006_11_horarioContenidoChoca() throws Exception {
        Professor p1 = saveProfessor("91601111", "Ana");
        Professor p2 = saveProfessor("91601112", "Beto");
        GymSpace space = saveSpace("Sala 0611b", true);
        createOk(classPayload("Larga 0611b", p1, space.getId(), "10:00", "12:00"));

        postClass(classPayload("Corta 0611b", p2, space.getId(), "10:30", "11:00")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("AC-0006-12: horarios que se tocan (11:00 fin, 11:00 inicio) en el mismo espacio no chocan")
    void ac_0006_12_horariosQueSeTocanNoChocan() throws Exception {
        Professor p1 = saveProfessor("91601201", "Ana");
        Professor p2 = saveProfessor("91601202", "Beto");
        GymSpace space = saveSpace("Sala 0612", true);
        createOk(classPayload("Primera 0612", p1, space.getId(), "10:00", "11:00"));

        postClass(classPayload("Segunda 0612", p2, space.getId(), "11:00", "12:00")).andExpect(status().isOk());
        postClass(classPayload("Anterior 0612", p2, space.getId(), "09:00", "10:00")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0006-13: sin días en común no choca; con un día en común choca y el mensaje nombra ese día")
    void ac_0006_13_diasCompartidosParcialmente() throws Exception {
        Professor p1 = saveProfessor("91601301", "Ana");
        Professor p2 = saveProfessor("91601302", "Beto");
        Professor p3 = saveProfessor("91601303", "Cora");
        GymSpace space = saveSpace("Sala 0613", true);
        createOk(classPayload("A 0613", p1, space.getId(), List.of("MONDAY", "WEDNESDAY"), "10:00", "11:00"));

        postClass(classPayload("B 0613", p2, space.getId(), List.of("TUESDAY"), "10:00", "11:00"))
                .andExpect(status().isOk());
        String message = body(postClass(classPayload("C 0613", p3, space.getId(), List.of("WEDNESDAY", "FRIDAY"), "10:00", "11:00"))
                .andExpect(status().isConflict())).get("message").asText();

        assertThat(message).contains("miércoles").contains("A 0613").doesNotContain("viernes");
        assertThat(existsClassNamed("C 0613")).isFalse();
    }

    @Test
    @DisplayName("AC-0006-14: mismo profesor en otro espacio con horario superpuesto responde 409 y nombra al profesor y a la clase")
    void ac_0006_14_choqueDeProfesor() throws Exception {
        Professor professor = saveProfessor("91601401", "Marcos");
        GymSpace s1 = saveSpace("Sala 0614a", true);
        GymSpace s2 = saveSpace("Sala 0614b", true);
        createOk(classPayload("Crossfit 0614", professor, s1.getId(), "10:00", "11:00"));

        String message = body(postClass(classPayload("Yoga 0614", professor, s2.getId(), "10:30", "11:30"))
                .andExpect(status().isConflict())).get("message").asText();

        assertThat(message).isEqualTo("El profesor Marcos Ibarra ya da la clase Crossfit 0614 el lunes de 10:00 a 11:00.");
        assertThat(existsClassNamed("Yoga 0614")).isFalse();
    }

    @Test
    @DisplayName("AC-0006-14: si chocan espacio y profesor a la vez, se informa el de espacio")
    void ac_0006_14_primeroElChoqueDeEspacio() throws Exception {
        Professor professor = saveProfessor("91601411", "Marcos");
        GymSpace space = saveSpace("Sala 0614c", true);
        createOk(classPayload("Base 0614c", professor, space.getId(), "10:00", "11:00"));

        String message = body(postClass(classPayload("Otra 0614c", professor, space.getId(), "10:00", "11:00"))
                .andExpect(status().isConflict())).get("message").asText();

        assertThat(message).startsWith("El espacio Sala 0614c");
    }

    @Test
    @DisplayName("AC-0006-15: editar una clase sin cambiar nada responde 200 (no choca consigo misma); moverla a un choque responde 409")
    void ac_0006_15_unaClaseNoChocaConsigoMisma() throws Exception {
        Professor p1 = saveProfessor("91601501", "Ana");
        Professor p2 = saveProfessor("91601502", "Beto");
        GymSpace space = saveSpace("Sala 0615", true);
        long a = createOk(classPayload("A 0615", p1, space.getId(), "10:00", "11:00"));
        long b = createOk(classPayload("B 0615", p2, space.getId(), "12:00", "13:00"));

        putClass(a, classPayload("A 0615", p1, space.getId(), "10:00", "11:00")).andExpect(status().isOk());
        putClass(b, classPayload("B 0615", p2, space.getId(), "10:30", "12:30")).andExpect(status().isConflict());
        assertThat(classById(b).get("startTime").asText()).isEqualTo("12:00");
    }

    @Test
    @DisplayName("AC-0006-16: una clase sin espacio no choca por espacio, pero sí por profesor")
    void ac_0006_16_claseSinEspacioSoloChocaPorProfesor() throws Exception {
        Professor legacyProfessor = saveProfessor("91601601", "Ana");
        Professor other = saveProfessor("91601602", "Beto");
        GymSpace space = saveSpace("Sala 0616", true);
        GymSpace otherSpace = saveSpace("Sala 0616b", true);
        GroupClass legacy = new GroupClass();
        legacy.setClassName("Vieja 0616");
        legacy.setProfessor(legacyProfessor);
        legacy.setDaysOfWeek(new java.util.ArrayList<>(List.of("MONDAY")));
        legacy.setStartTime("10:00");
        legacy.setEndTime("11:00");
        legacy.setCapacity(10);
        groupClassRepository.save(legacy);

        postClass(classPayload("Nueva 0616", other, space.getId(), "10:00", "11:00")).andExpect(status().isOk());
        String message = body(postClass(classPayload("Mismo prof 0616", legacyProfessor, otherSpace.getId(), "10:00", "11:00"))
                .andExpect(status().isConflict())).get("message").asText();

        assertThat(message).contains("Ana Ibarra").contains("Vieja 0616");
    }
}
