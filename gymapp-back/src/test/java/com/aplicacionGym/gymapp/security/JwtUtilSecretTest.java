package com.aplicacionGym.gymapp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** La app no puede arrancar sin una clave JWT propia, larga y distinta de la que se filtró. */
class JwtUtilSecretTest {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "   ", "corta", "treinta-y-un-caracteres-no-van" })
    void claveAusenteOCorta_noArranca(String clave) {
        assertThatThrownBy(() -> new JwtUtil(clave))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "GymAppSecuritySecretKey2026WithHS256BitEncodingSecretKeyForJWTAuth!",
            " GymAppSecuritySecretKey2026WithHS256BitEncodingSecretKeyForJWTAuth!\n" })
    void claveFiltrada_noArranca(String clave) {
        assertThatThrownBy(() -> new JwtUtil(clave))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("filtró");
    }

    @Test
    void clavePropia_firmaYLeeElToken() {
        JwtUtil jwtUtil = new JwtUtil("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");

        assertThat(jwtUtil.extractUsername(jwtUtil.generateToken("ana@gym.test"))).isEqualTo("ana@gym.test");
    }
}
