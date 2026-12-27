package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.security.LoginCheck;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/** Logins end when the password is reset, and when the account is closed or deleted. */
@Service
public class UserLoginCheck implements LoginCheck {

    private final UserRepository userRepository;

    public UserLoginCheck(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean isStillValid(UUID userId, Instant loggedInAt) {
        // The time in a login has no parts of a second
        return userRepository.canStayLoggedIn(userId, loggedInAt.plusSeconds(1));
    }
}
