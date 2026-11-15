package com.aplicacionGym.gymapp.service;

import com.aplicacionGym.gymapp.dto.request.LoginRequestDTO;
import com.aplicacionGym.gymapp.dto.response.LoginResponseDTO;
import com.aplicacionGym.gymapp.entity.Administrator;
import com.aplicacionGym.gymapp.entity.Person;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.exception.UnauthenticatedException;
import com.aplicacionGym.gymapp.repository.PersonRepository;
import com.aplicacionGym.gymapp.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String CREDENCIALES_INCORRECTAS = "Email o contraseña incorrectos.";

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    public LoginResponseDTO login(LoginRequestDTO loginRequestDTO) {
        // Spec 0016 (BUG-28): email inexistente, contraseña incorrecta y campos vacíos responden lo
        // mismo (401), para no revelar qué emails están registrados.
        String email = loginRequestDTO.getEmail();
        String password = loginRequestDTO.getPassword();
        if (email == null || password == null) {
            throw new UnauthenticatedException(CREDENCIALES_INCORRECTAS);
        }

        Person person = personRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthenticatedException(CREDENCIALES_INCORRECTAS));

        // Check password (In real world, use passwordEncoder.matches)
        if (!password.equals(person.getPassword()) &&
                !passwordEncoder.matches(password, person.getPassword())) {
            throw new UnauthenticatedException(CREDENCIALES_INCORRECTAS);
        }

        LoginResponseDTO response = new LoginResponseDTO();
        response.setId(person.getId());
        response.setName(person.getName());
        response.setLastName(person.getLastName());
        response.setEmail(person.getEmail());

        if (person instanceof Administrator) {
            response.setRole("ADMIN");
        } else if (person instanceof Professor) {
            response.setRole("PROFESSOR");
        } else {
            response.setRole("USER");
        }

        // Generate JWT token with 30-day expiration
        String token = jwtUtil.generateToken(person.getEmail());
        response.setToken(token);

        return response;
    }
}
