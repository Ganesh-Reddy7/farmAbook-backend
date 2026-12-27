package com.farmabook.farmAbook.identity.service;

import com.farmabook.farmAbook.common.exception.BusinessRuleException;
import com.farmabook.farmAbook.common.exception.ResourceNotFoundException;
import com.farmabook.farmAbook.identity.dto.AdminResetCodeDTO;
import com.farmabook.farmAbook.identity.entity.PasswordReset;
import com.farmabook.farmAbook.identity.entity.User;
import com.farmabook.farmAbook.identity.repository.PasswordResetRepository;
import com.farmabook.farmAbook.identity.repository.UserRepository;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * A new password with a one-time code, by email or read out by an admin.
 * Nobody may learn here whether a phone number has an account, so requests
 * and wrong codes get the same answer for every number, equally fast.
 */
@Service
public class PasswordResetService {

    static final Duration EMAIL_CODE_VALID = Duration.ofMinutes(10);
    static final Duration ADMIN_CODE_VALID = Duration.ofMinutes(30);
    static final int MAX_ATTEMPTS = 5;
    static final int MAX_EMAILS_PER_DAY = 5;
    private static final Duration BETWEEN_EMAILS = Duration.ofSeconds(60);

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    private final UserRepository userRepository;
    private final PasswordResetRepository resetRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttemptService;
    private final ResetMailer mailer;
    private final TransactionTemplate transaction;
    private final SecureRandom random = new SecureRandom();
    /** Compared when there is no code, so that the answer takes as long. */
    private final String noCode;
    /** One after the other: also stops a user from getting two codes at once. */
    private final ThreadPoolExecutor emails =
            new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(100));

    public PasswordResetService(UserRepository userRepository, PasswordResetRepository resetRepository,
                                PasswordEncoder passwordEncoder, LoginAttemptService loginAttemptService,
                                ResetMailer mailer, PlatformTransactionManager transactionManager) {
        this.userRepository = userRepository;
        this.resetRepository = resetRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginAttemptService = loginAttemptService;
        this.mailer = mailer;
        this.transaction = new TransactionTemplate(transactionManager);
        this.noCode = passwordEncoder.encode("no code");
    }

    /** Sends a code in the background, or nothing when the phone number is unknown. */
    public void requestCode(String phone) {
        if (!mailer.isReady()) {
            throw new BusinessRuleException("Codes cannot be sent by email now");
        }
        String language = LocaleContextHolder.getLocale().getLanguage();
        inBackground(() -> sendCode(phone, language));
    }

    private void sendCode(String phone, String language) {
        String code = newCode();
        User user = transaction.execute(status -> {
            User found = activeUser(phone).orElse(null);
            return found != null && saveEmailCode(found.getUserId(), code) ? found : null;
        });
        if (user != null) {
            mailer.sendCode(user.getEmail(), user.getUsername(), code, EMAIL_CODE_VALID.toMinutes(), language);
        }
    }

    private boolean saveEmailCode(UUID userId, String code) {
        Instant now = Instant.now();
        PasswordReset reset = resetOf(userId);
        // The farmer may already have a code from the phone call with an admin
        if (reset.isByAdmin() && isUsable(reset, now)) return false;
        if (reset.getSentAt() != null && reset.getSentAt().plus(BETWEEN_EMAILS).isAfter(now)) return false;
        if (reset.getDayStart() == null || reset.getDayStart().plus(Duration.ofDays(1)).isBefore(now)) {
            reset.setDayStart(now);
            reset.setDayCount(0);
        }
        if (reset.getDayCount() >= MAX_EMAILS_PER_DAY) return false;
        reset.setDayCount(reset.getDayCount() + 1);
        reset.setSentAt(now);
        save(reset, code, false, now.plus(EMAIL_CODE_VALID));
        return true;
    }

    /** For farmers who cannot read their email. The admin has to find out first who is calling. */
    public AdminResetCodeDTO createByAdmin(UUID adminId, String phone) {
        String code = newCode();
        User user = transaction.execute(status -> {
            User found = activeUser(phone)
                    .orElseThrow(() -> new ResourceNotFoundException("No open account with this mobile number"));
            save(resetOf(found.getUserId()), code, true, Instant.now().plus(ADMIN_CODE_VALID));
            return found;
        });
        log.info("Admin {} created a password code for user {}", adminId, user.getUserId());
        return new AdminResetCodeDTO(user.getUsername(), user.getEmail(), user.getCreatedAt().toLocalDate(),
                code, (int) ADMIN_CODE_VALID.toMinutes());
    }

    /** Also ends all logins of the user. */
    public void resetPassword(String phone, String code, String newPassword) {
        // A wrong code is an answer and not an exception here, because the attempt has to be saved
        User user = transaction.execute(status -> {
            User found = activeUser(phone).orElse(null);
            PasswordReset reset = found == null ? null
                    : resetRepository.findByUserId(found.getUserId()).orElse(null);
            if (reset == null || !isUsable(reset, Instant.now())) {
                passwordEncoder.matches(code, noCode);
                return null;
            }
            reset.setAttempts(reset.getAttempts() + 1);
            if (!passwordEncoder.matches(code, reset.getCodeHash())) return null;
            reset.setCodeHash(null);
            found.setPassword(passwordEncoder.encode(newPassword));
            found.setPasswordChangedAt(Instant.now());
            return found;
        });
        if (user == null) {
            throw new BusinessRuleException("The code is wrong or has expired");
        }
        loginAttemptService.recordSuccess(phone);
        String language = LocaleContextHolder.getLocale().getLanguage();
        inBackground(() -> mailer.sendChanged(user.getEmail(), user.getUsername(), language));
    }

    private Optional<User> activeUser(String phone) {
        return userRepository.findByPhone(phone).filter(user -> Boolean.TRUE.equals(user.getIsActive()));
    }

    private PasswordReset resetOf(UUID userId) {
        return resetRepository.findByUserId(userId).orElseGet(() -> {
            PasswordReset reset = new PasswordReset();
            reset.setUserId(userId);
            return reset;
        });
    }

    private void save(PasswordReset reset, String code, boolean byAdmin, Instant expiresAt) {
        reset.setCodeHash(passwordEncoder.encode(code));
        reset.setByAdmin(byAdmin);
        reset.setExpiresAt(expiresAt);
        reset.setAttempts(0);
        resetRepository.save(reset);
    }

    private static boolean isUsable(PasswordReset reset, Instant now) {
        return reset.getCodeHash() != null && reset.getAttempts() < MAX_ATTEMPTS && reset.getExpiresAt().isAfter(now);
    }

    private String newCode() {
        return "%06d".formatted(random.nextInt(1_000_000));
    }

    private void inBackground(Runnable task) {
        try {
            emails.execute(() -> {
                try {
                    task.run();
                } catch (RuntimeException e) {
                    log.warn("A password email failed: {}", e.getClass().getSimpleName());
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("Too many password emails are waiting");
        }
    }

    @PreDestroy
    void stop() {
        emails.shutdown();
    }
}
