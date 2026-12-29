package com.farmabook.farmAbook.common.security;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Tells whether a login that has not expired may still be used. */
public interface LoginCheck {

    /**
     * The roles that the user has now, which can differ from those at the login. Empty when the login is over.
     *
     * @param loginId null for a login from before logins had ids
     */
    Optional<Set<String>> currentRoles(UUID userId, UUID loginId, Instant loggedInAt);
}
