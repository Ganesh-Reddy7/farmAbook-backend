package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.identity.entity.LoginAttempt;
import com.farmabook.farmAbook.identity.repository.LoginAttemptRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    @Autowired
    private LoginAttemptRepository loginAttemptRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String phone) {
        LoginAttempt attempt = loginAttemptRepository.findByPhone(phone)
                .orElseGet(() -> {
                    LoginAttempt a = new LoginAttempt();
                    a.setPhone(phone);
                    a.setFailedCount(0);
                    return a;
                });

        attempt.setFailedCount(attempt.getFailedCount() + 1);
        attempt.setLastAttemptAt(LocalDateTime.now());

        if (attempt.getFailedCount() >= MAX_ATTEMPTS) {
            attempt.setLockedUntil(LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES));
        }

        loginAttemptRepository.save(attempt);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordSuccess(String phone) {
        loginAttemptRepository.findByPhone(phone).ifPresent(attempt -> {
            attempt.setFailedCount(0);
            attempt.setLockedUntil(null);
            loginAttemptRepository.save(attempt);
        });
    }

    public void checkNotLocked(String phone) {
        loginAttemptRepository.findByPhone(phone).ifPresent(attempt -> {
            if (attempt.getLockedUntil() != null && attempt.getLockedUntil().isAfter(LocalDateTime.now())) {
                throw new com.farmabook.farmAbook.common.exception.AccountLockedException(
                        "Too many failed attempts. Try again after " + attempt.getLockedUntil()
                );
            }
        });
    }
}