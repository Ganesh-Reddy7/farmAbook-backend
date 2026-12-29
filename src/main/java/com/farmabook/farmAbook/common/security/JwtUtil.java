package com.farmabook.farmAbook.common.security;

import javax.crypto.spec.SecretKeySpec;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.*;

@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);
    private static final int MIN_BYTES = 32; // HS256

    private final Key key;

    /** Without a secret every start makes a new key, which ends all logins but is never guessable. */
    public JwtUtil(@Value("${jwt.secret:}") String secret) {
        if (secret.isBlank()) {
            log.warn("JWT_SECRET is not set. Everybody has to log in again after a restart.");
            key = Keys.secretKeyFor(SignatureAlgorithm.HS256);
            return;
        }
        byte[] bytes = secret.trim().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_BYTES) {
            throw new IllegalStateException("JWT_SECRET must have at least " + MIN_BYTES + " characters");
        }
        key = new SecretKeySpec(bytes, SignatureAlgorithm.HS256.getJcaName());
    }

    public String generateToken(String subject, Set<String> roles, long minutes) {
        return generateToken(subject, roles, minutes, UUID.randomUUID());
    }

    /** @param loginId stays the same when a login is renewed */
    public String generateToken(String subject, Set<String> roles, long minutes, UUID loginId) {
        return Jwts.builder()
                .setId(loginId.toString())
                .setSubject(subject)
                .claim("roles", roles)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + minutes * 60 * 1000))
                .signWith(key)
                .compact();
    }

    // ── Validate and return claims, null if invalid/expired ───
    public Claims validateToken(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (ExpiredJwtException e) {
            throw new RuntimeException("Token has expired");
        } catch (UnsupportedJwtException e) {
            throw new RuntimeException("Unsupported JWT token");
        } catch (MalformedJwtException e) {
            throw new RuntimeException("Malformed JWT token");
        } catch (SignatureException e) {
            throw new RuntimeException("Invalid JWT signature");
        } catch (Exception e) {
            return null;
        }
    }

    public Set<String> extractRoles(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();

        List<String> roles = claims.get("roles", List.class);
        return roles != null ? new HashSet<>(roles) : Collections.emptySet();
    }

    public String extractSubject(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getSubject();
    }
}
