package com.farmabook.farmAbook.common.security;

import java.time.Instant;
import java.util.UUID;

/** Tells whether a login that has not expired may still be used. */
public interface LoginCheck {

    boolean isStillValid(UUID userId, Instant loggedInAt);
}
