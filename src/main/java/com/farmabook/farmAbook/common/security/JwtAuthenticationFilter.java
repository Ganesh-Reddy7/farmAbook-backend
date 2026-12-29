package com.farmabook.farmAbook.common.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Request attribute with the id of the login. Missing for logins without one. */
    public static final String LOGIN_ID = "loginId";

    @Autowired
    private JwtUtil jwtUtil;

    // Missing only in tests of a single controller
    @Autowired
    private ObjectProvider<LoginCheck> loginCheck;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);

            try {
                Claims claims = jwtUtil.validateToken(token);

                if (claims != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UUID userId = UUID.fromString(claims.getSubject());

                    UUID loginId = claims.getId() == null ? null : UUID.fromString(claims.getId());

                    @SuppressWarnings("unchecked")
                    List<String> rolesAtLogin = claims.get("roles", List.class);
                    Collection<String> roles = rolesAtLogin;

                    LoginCheck check = loginCheck.getIfAvailable();
                    Optional<Set<String>> rolesNow = check == null ? Optional.empty()
                            : check.currentRoles(userId, loginId, claims.getIssuedAt().toInstant());
                    if (check != null && rolesNow.isEmpty()) {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json");
                        response.getWriter().write("{\"result\":false,\"message\":\"SESSION_ENDED\",\"statusCode\":401}");
                        return;
                    }

                    // A login lasts for weeks, so a role that was taken away must not stay in it
                    if (rolesNow.isPresent()) roles = rolesNow.get();
                    if (loginId != null) request.setAttribute(LOGIN_ID, loginId);

                    List<GrantedAuthority> authorities = (roles != null ? roles : List.<String>of())
                            .stream()
                            .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                            .collect(Collectors.toList());

                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(userId, null, authorities);

                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (Exception e) {
                logger.debug("JWT validation failed: " + e.getMessage());
            }
        }

        chain.doFilter(request, response);
    }
}