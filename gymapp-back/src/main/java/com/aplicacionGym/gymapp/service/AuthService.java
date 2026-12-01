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

        if (!passwordMatches(person, password)) {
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

    // Spec 0018: un hash guardado solo se compara con BCrypt, nunca como texto. Las contraseñas
    // viejas en texto plano siguen entrando y se guardan hasheadas en el primer login.
    private boolean passwordMatches(Person person, String password) {
        String stored = person.getPassword();
        if (stored == null) {
            return false;
        }
        if (stored.startsWith("$2")) {
            return passwordEncoder.matches(password, stored);
        }
        if (!stored.equals(password)) {
            return false;
        }
        person.setPassword(passwordEncoder.encode(password));
        personRepository.save(person);
        return true;
    }
}
