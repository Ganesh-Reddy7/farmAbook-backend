package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.common.security.JwtUtil;
import com.farmabook.farmAbook.identity.entity.EndedLogin;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.EndedLoginRepository;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Gives out logins. The app renews its login while it is used, so only somebody who stays away for {@link #LASTS}
 * has to log in again. A renewed login keeps its id, so signing out ends all its versions.
 */
@Service
public class LoginService {

    static final Duration LASTS = Duration.ofDays(30);

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;
    private final EndedLoginRepository endedLoginRepository;

    public LoginService(JwtUtil jwtUtil, UserRepository userRepository, EndedLoginRepository endedLoginRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
        this.endedLoginRepository = endedLoginRepository;
    }

    public String start(User user) {
        return token(user, UUID.randomUUID());
    }

    /** @param loginId null for a login from before logins had ids */
    @Transactional(readOnly = true)
    public String renew(UUID userId, UUID loginId) {
        User user = userRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return token(user, loginId != null ? loginId : UUID.randomUUID());
    }

    /** Signs out one phone. The other logins of the user stay. */
    @Transactional
    public void end(UUID loginId) {
        Instant now = Instant.now();
        endedLoginRepository.deleteExpired(now);
        // A version renewed a moment ago is over by then too
        if (loginId != null) endedLoginRepository.save(new EndedLogin(loginId, now.plus(LASTS).plusSeconds(3600)));
    }

    private String token(User user, UUID loginId) {
        return jwtUtil.generateToken(user.getUserId().toString(), user.getRoleNames(), LASTS.toMinutes(), loginId);
    }
}
