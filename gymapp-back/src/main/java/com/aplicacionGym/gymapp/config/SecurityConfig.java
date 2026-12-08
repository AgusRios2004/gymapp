package com.aplicacionGym.gymapp.config;

import com.aplicacionGym.gymapp.dto.response.WebApiResponseBuilder;
import com.aplicacionGym.gymapp.security.JwtAuthenticationFilter;
import com.aplicacionGym.gymapp.repository.PersonRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import java.nio.charset.StandardCharsets;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PersonRepository personRepository;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(request -> {
                    org.springframework.web.cors.CorsConfiguration configuration = new org.springframework.web.cors.CorsConfiguration();
                    configuration.setAllowedOriginPatterns(java.util.List.of("*"));
                    configuration
                            .setAllowedMethods(java.util.List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
                    configuration.setAllowedHeaders(java.util.List.of("*"));
                    configuration.setAllowCredentials(true);
                    return configuration;
                }))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/administrators/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/professors/**").hasAnyRole("ADMIN", "PROFESSOR")
                        .requestMatchers("/api/professors/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/classes", "/api/spaces", "/api/exercises",
                                "/api/exercises/{id}").authenticated()
                        // Lo propio: staff, o el alumno dueño de los datos.
                        .requestMatchers(HttpMethod.GET,
                                "/api/clients/{clientId}",
                                "/api/clients/{clientId}/routines",
                                "/api/clients/{clientId}/water",
                                "/api/clients/{clientId}/nutrition/plan",
                                "/api/clients/{clientId}/nutrition/meals",
                                "/api/clients/{clientId}/supplements",
                                "/api/clients-info-controller/{clientId}/*",
                                "/api/physical-records/client/{clientId}",
                                "/api/exercise-logs/client/{clientId}/**",
                                "/api/assistance/client/{clientId}").access(this::staffOrOwner)
                        .anyRequest().hasAnyRole("ADMIN", "PROFESSOR"))
                // Sin sesión válida (sin token, token vencido o de una persona borrada) → 401 con
                // WebApiResponse en español. Sin esto Spring responde 403 vacío, y el front no lo
                // distingue de "no tenés permiso".
                .exceptionHandling(e -> e.accessDeniedHandler((request, response, denied) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    objectMapper.writeValue(response.getOutputStream(),
                            WebApiResponseBuilder.failure("No tenés permiso para realizar esta acción."));
                }).authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    objectMapper.writeValue(response.getOutputStream(),
                            WebApiResponseBuilder.failure("Tu sesión no es válida. Iniciá sesión de nuevo."));
                }))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private AuthorizationDecision staffOrOwner(Supplier<Authentication> current, RequestAuthorizationContext context) {
        Authentication authentication = current.get();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return new AuthorizationDecision(false);
        }
        boolean staff = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_PROFESSOR"));
        String clientId = context.getVariables().get("clientId");
        boolean owner = !staff && personRepository.findByEmail(authentication.getName())
                .map(person -> String.valueOf(person.getId()).equals(clientId))
                .orElse(false);
        return new AuthorizationDecision(staff || owner);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
