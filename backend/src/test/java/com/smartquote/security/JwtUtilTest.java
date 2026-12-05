package com.smartquote.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = jwtUtil.generate(1L, "admin", "ADMIN");

        assertThatThrownBy(() -> jwtUtil.parse(token + "tampered"))
                .isInstanceOf(JwtException.class);
    }
}
