package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.entity.Administrator;
import com.aplicacionGym.gymapp.repository.PersonRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Spec 0016 (BUG-28): un login fallido responde 401 con un mensaje en español, no 500 ni 404. El
 * mensaje es el mismo para un email inexistente y para una contraseña incorrecta.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthLoginTest {

    private static final String MENSAJE = "Email o contraseña incorrectos.";
    private static final String PASSWORD = "clave-correcta-0016";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Administrator saveAdministrator(String dni) {
        Administrator admin = new Administrator();
        admin.setName("Marta");
        admin.setLastName("Quiroga");
        admin.setDni(dni);
        admin.setPhone("1166778899");
        admin.setEmail(dni + "@admins.test");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        return personRepository.save(admin);
    }

    private ResultActions login(String email, String password) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        if (email != null) {
            body.put("email", email);
        }
        if (password != null) {
            body.put("password", password);
        }
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    @Test
    @DisplayName("AC-0016-05: una contraseña incorrecta responde 401 con el mensaje en español")
    void ac_0016_05_contrasenaIncorrectaResponde401() throws Exception {
        Administrator admin = saveAdministrator("71600005");

        login(admin.getEmail(), "otra-clave")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message").value(MENSAJE));
    }

    @Test
    @DisplayName("AC-0016-06: un email inexistente responde 401 con el mismo mensaje y sin repetir el email")
    void ac_0016_06_emailInexistenteResponde401SinRevelarElEmail() throws Exception {
        String email = "nadie-0016@admins.test";

        login(email, PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.succes").value(false))
                .andExpect(jsonPath("$.message").value(MENSAJE))
                .andExpect(content().string(not(containsString(email))));
    }

    @Test
    @DisplayName("AC-0016-07: un login sin email o sin contraseña responde 401, no 500")
    void ac_0016_07_loginSinEmailOSinContrasenaResponde401() throws Exception {
        Administrator admin = saveAdministrator("71600007");

        login(null, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MENSAJE));

        login(admin.getEmail(), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(MENSAJE));
    }

    @Test
    @DisplayName("AC-0016-08: con el email y la contraseña correctos responde 200 con token y rol")
    void ac_0016_08_loginCorrectoResponde200ConTokenYRol() throws Exception {
        Administrator admin = saveAdministrator("71600008");

        login(admin.getEmail(), PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").value(not(emptyOrNullString())))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));
    }
}
