package com.aplicacionGym.gymapp.security;

import com.aplicacionGym.gymapp.entity.Administrator;
import com.aplicacionGym.gymapp.repository.AdministratorRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * La clave JWT estuvo en el código de un repo público. Con ella y el email de un ADMIN se podía
 * fabricar un token válido: ese token tiene que responder 401.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LeakedJwtSecretTest {

    private static final String CLAVE_FILTRADA =
            "GymAppSecuritySecretKey2026WithHS256BitEncodingSecretKeyForJWTAuth!";
    private static final String EMAIL = "admin@clave-filtrada.test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdministratorRepository administratorRepository;

    @Autowired
    private JwtUtil jwtUtil;

    private Administrator admin;

    @BeforeEach
    void crearAdmin() {
        Administrator nuevo = new Administrator();
        nuevo.setName("Ada");
        nuevo.setLastName("Admin");
        nuevo.setDni("90909090");
        nuevo.setPhone("1133445566");
        nuevo.setEmail(EMAIL);
        nuevo.setPassword("x");
        admin = administratorRepository.save(nuevo);
    }

    @AfterEach
    void borrarAdmin() {
        administratorRepository.delete(admin);
    }

    @Test
    void tokenFabricadoConLaClaveFiltrada_respondeNoAutorizado() throws Exception {
        String token = Jwts.builder()
                .setSubject(EMAIL)
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(CLAVE_FILTRADA.getBytes(StandardCharsets.UTF_8)), SignatureAlgorithm.HS256)
                .compact();

        mockMvc.perform(get("/api/clients").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenEmitidoPorLaApp_sigueEntrando() throws Exception {
        mockMvc.perform(get("/api/clients").header("Authorization", "Bearer " + jwtUtil.generateToken(EMAIL)))
                .andExpect(status().isOk());
    }
}
