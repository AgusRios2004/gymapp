package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.entity.Client;
import com.aplicacionGym.gymapp.entity.Exercise;
import com.aplicacionGym.gymapp.entity.MonthlyType;
import com.aplicacionGym.gymapp.entity.Payment;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.entity.Routine;
import com.aplicacionGym.gymapp.entity.enums.ExerciseType;
import com.aplicacionGym.gymapp.entity.enums.PaymentType;
import com.aplicacionGym.gymapp.repository.ClientRepository;
import com.aplicacionGym.gymapp.repository.ExerciseRepository;
import com.aplicacionGym.gymapp.repository.MonthlyTypeRepository;
import com.aplicacionGym.gymapp.repository.PaymentRepository;
import com.aplicacionGym.gymapp.repository.ProfessorRepository;
import com.aplicacionGym.gymapp.repository.RoutineRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 0016 (BUG-27): una regla de negocio que impide la operación responde 409, no 404. El 404
 * queda para el recurso que no existe (spec 0001, punto 5).
 */
@SpringBootTest
@AutoConfigureMockMvc
class BusinessRulesConflictStatusTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ExerciseRepository exerciseRepository;

    @Autowired
    private MonthlyTypeRepository monthlyTypeRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private RoutineRepository routineRepository;

    private MockHttpServletRequestBuilder comoAdmin(MockHttpServletRequestBuilder builder) {
        return builder.with(user("admin-0016@admins.test").password("x").roles("ADMIN"));
    }

    private Client saveClient(String dni, boolean active) {
        Client client = new Client();
        client.setName("Julia");
        client.setLastName("Ferreyra");
        client.setDni(dni);
        client.setPhone("1144556677");
        client.setActive(active);
        return clientRepository.save(client);
    }

    private Exercise saveExercise(String name) {
        return exerciseRepository.save(new Exercise(null, name, "Piernas", "desc", ExerciseType.FUERZA_PESAS));
    }

    private long createRoutineWith(String name, Long exerciseId) throws Exception {
        Map<String, Object> exerciseBody = new LinkedHashMap<>();
        exerciseBody.put("idExercise", exerciseId);
        exerciseBody.put("sets", 4);
        exerciseBody.put("repetitions", 10);
        Map<String, Object> dayBody = new LinkedHashMap<>();
        dayBody.put("dayOrder", 1);
        dayBody.put("exercises", List.of(exerciseBody));
        Map<String, Object> routineBody = new LinkedHashMap<>();
        routineBody.put("name", name);
        routineBody.put("goal", "Ganar masa muscular");
        routineBody.put("active", true);
        routineBody.put("days", List.of(dayBody));

        MvcResult created = mockMvc.perform(comoAdmin(post("/api/routines"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(routineBody)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(created.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    @Test
    @DisplayName("AC-0016-01: borrar un ejercicio usado en una rutina responde 409 y el ejercicio sigue existiendo")
    void ac_0016_01_borrarUnEjercicioEnUsoResponde409() throws Exception {
        Exercise exercise = saveExercise("Sentadilla búlgara 0016");
        createRoutineWith("Rutina de piernas 0016", exercise.getId());

        mockMvc.perform(comoAdmin(delete("/api/exercises/{id}", exercise.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message")
                        .value("No se puede eliminar el ejercicio porque está en uso en una o más rutinas."));

        mockMvc.perform(comoAdmin(get("/api/exercises/{id}", exercise.getId())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0016-02: borrar un tipo de plan con pagos responde 409 y el plan sigue existiendo")
    void ac_0016_02_borrarUnTipoDePlanConPagosResponde409() throws Exception {
        Client client = saveClient("61600002", true);

        Professor professor = new Professor();
        professor.setName("Pablo");
        professor.setLastName("Rey");
        professor.setDni("91600002");
        professor.setPhone("1155667711");
        professor.setEmail("91600002@profesores.test");
        professor.setPassword("x");
        professor.setActive(true);
        professor = professorRepository.save(professor);

        MonthlyType plan = monthlyTypeRepository.save(new MonthlyType(null, "Semestral 0016", 90000, 180));
        paymentRepository.save(
                new Payment(null, client, professor, plan, 90000, LocalDate.of(2026, 9, 1), PaymentType.MONTHLY));

        mockMvc.perform(comoAdmin(delete("/api/monthly-type/{id}", plan.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message")
                        .value("No se puede eliminar el tipo de plan porque tiene pagos registrados."));

        mockMvc.perform(comoAdmin(get("/api/monthly-type/{id}", plan.getId())))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0016-03: borrar una rutina asignada a un alumno responde 409 y la rutina sigue existiendo")
    void ac_0016_03_borrarUnaRutinaAsignadaResponde409() throws Exception {
        long routineId = createRoutineWith("Rutina asignada 0016", saveExercise("Hip thrust 0016").getId());
        Routine routine = routineRepository.findById(routineId).orElseThrow();

        Client client = saveClient("61600003", true);
        client.setRoutineActive(routine);
        client.setRoutines(new ArrayList<>(List.of(routine)));
        clientRepository.save(client);

        mockMvc.perform(comoAdmin(delete("/api/routines/{id}", routineId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message")
                        .value("No se puede eliminar la rutina porque está asignada a uno o más alumnos."));

        mockMvc.perform(comoAdmin(get("/api/routines/{id}", routineId)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-0016-04: desactivar un alumno ya desactivado responde 409; uno inexistente sigue en 404")
    void ac_0016_04_desactivarUnAlumnoYaDesactivadoResponde409() throws Exception {
        Client inactivo = saveClient("61600004", false);

        mockMvc.perform(comoAdmin(delete("/api/clients/{id}", inactivo.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message").value("El cliente ya está desactivado"));

        mockMvc.perform(comoAdmin(delete("/api/clients/{id}", 999999L)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cliente no encontrado con id: 999999"));
    }
}
