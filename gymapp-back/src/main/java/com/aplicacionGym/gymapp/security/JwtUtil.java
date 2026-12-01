package com.aplicacionGym.gymapp.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Component
public class JwtUtil {

    // HS256 necesita una clave de al menos 256 bits.
    private static final int LARGO_MINIMO_BYTES = 32;

    // Estuvo en el código de un repo público: nadie puede volver a configurarla.
    private static final String CLAVE_FILTRADA =
            "GymAppSecuritySecretKey2026WithHS256BitEncodingSecretKeyForJWTAuth!";

    private final Key secretKey;

    // Sin valor por defecto a propósito: es preferible que la app no arranque a que firme los tokens
    // con una clave que cualquiera puede leer en el repo.
    public JwtUtil(@Value("${app.jwt.secret:}") String secret) {
        String clave = secret == null ? "" : secret.trim();
        if (clave.getBytes(StandardCharsets.UTF_8).length < LARGO_MINIMO_BYTES) {
            throw new IllegalStateException(
                    "Falta JWT_SECRET o es muy corta (mínimo 32 caracteres). Generala con: openssl rand -hex 32");
        }
        if (clave.equals(CLAVE_FILTRADA)) {
            throw new IllegalStateException(
                    "JWT_SECRET es la clave que se filtró en el repo. Generá otra con: openssl rand -hex 32");
        }
        this.secretKey = Keys.hmacShaKeyFor(clave.getBytes(StandardCharsets.UTF_8));
    }

    // Tiempo de expiración: 30 días para mantener la sesión iniciada
    private static final long EXPIRATION_TIME = 1000L * 60 * 60 * 24 * 30;

    public String extractUsername(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Boolean isTokenExpired(String token) {
        return extractExpiration(token).before(new Date());
    }

    public String generateToken(String username) {
        Map<String, Object> claims = new HashMap<>();
        return createToken(claims, username);
    }

    private String createToken(Map<String, Object> claims, String subject) {
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(subject)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION_TIME))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public Boolean validateToken(String token, UserDetails userDetails) {
        final String username = extractUsername(token);
        return (username.equals(userDetails.getUsername()) && !isTokenExpired(token));
    }
}

