package com.farmabook.farmAbook.common.security;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    private static final String SECRET = "a".repeat(40);

    @Test
    void aLoginSurvivesARestart() {
        String token = new JwtUtil(SECRET).generateToken("me", Set.of("FARMER"), 5);

        JwtUtil restarted = new JwtUtil(SECRET);
        assertThat(restarted.validateToken(token).getSubject()).isEqualTo("me");
        assertThat(restarted.extractRoles(token)).containsExactly("FARMER");
    }

    @Test
    void aTokenOfAnotherSecretIsRefused() {
        String token = new JwtUtil("b".repeat(40)).generateToken("me", Set.of("ADMIN"), 5);
        assertThatThrownBy(() -> new JwtUtil(SECRET).validateToken(token)).hasMessageContaining("signature");
    }

    @Test
    void withoutASecretEveryStartHasItsOwnKey() {
        String token = new JwtUtil("").generateToken("me", Set.of(), 5);
        assertThatThrownBy(() -> new JwtUtil(" ").validateToken(token)).hasMessageContaining("signature");
    }

    @Test
    void aShortSecretStopsTheStart() {
        assertThatThrownBy(() -> new JwtUtil("short")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET").hasMessageNotContaining("short");
    }
}
