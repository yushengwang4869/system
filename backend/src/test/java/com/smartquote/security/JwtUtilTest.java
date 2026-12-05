package com.smartquote.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("smartquote-test-only-jwt-secret-0123456789");
        properties.setExpireHours(1);
        jwtUtil = new JwtUtil(properties);
    }

    @Test
    void shouldGenerateAndParseToken() {
        String token = jwtUtil.generate(2L, "sales01", "SALES");

        JwtUtil.JwtPayload payload = jwtUtil.parse(token);

        assertThat(payload.userId()).isEqualTo(2L);
        assertThat(payload.username()).isEqualTo("sales01");
        assertThat(payload.role()).isEqualTo("SALES");
        assertThat(payload.jti()).isNotBlank();
        assertThat(payload.expiresAt()).isAfter(Instant.now());
    }

    @Test
    void shouldGenerateUniqueJtiPerToken() {
        String first = jwtUtil.generate(1L, "admin", "ADMIN");
        String second = jwtUtil.generate(1L, "admin", "ADMIN");

        assertThat(jwtUtil.parse(first).jti()).isNotEqualTo(jwtUtil.parse(second).jti());
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = jwtUtil.generate(1L, "admin", "ADMIN");

        assertThatThrownBy(() -> jwtUtil.parse(token + "tampered"))
                .isInstanceOf(JwtException.class);
    }
}
