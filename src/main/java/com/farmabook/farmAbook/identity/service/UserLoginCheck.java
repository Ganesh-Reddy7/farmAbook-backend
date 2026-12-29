package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.security.LoginCheck;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Logins end by signing out, when the password is reset or changed, and when the account is closed or deleted. */
@Service
public class UserLoginCheck implements LoginCheck {

    private final UserRepository userRepository;

    public UserLoginCheck(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Optional<Set<String>> currentRoles(UUID userId, UUID loginId, Instant loggedInAt) {
        // The time in a login has no parts of a second
        List<String> roles = userRepository.rolesIfLoggedIn(userId, loginId, loggedInAt.plusSeconds(1));
        if (roles.isEmpty()) return Optional.empty();
        return Optional.of(roles.stream().filter(Objects::nonNull).collect(Collectors.toSet()));
    }
}
