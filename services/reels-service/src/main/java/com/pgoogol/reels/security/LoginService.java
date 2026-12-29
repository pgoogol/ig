package com.pgoogol.reels.security;

import com.pgoogol.reels.shared.exception.AppException;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import com.pgoogol.reels.shared.exception.ExceptionMessageConstants;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Sprawdza hasło do przeglądarki i blokuje adres, z którego ktoś je zgaduje. */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginService {

    private static final int MAX_FAILURES = 5;
    private static final Duration BLOCK = Duration.ofMinutes(15);

    private final Map<String, Failures> failuresByAddress = new HashMap<>();
    private final PasswordEncoder passwordEncoder;
    private final WebLoginProperties properties;
    private final Clock clock;

    /** Po jednym naraz: BCrypt liczy długo, a zgadujący nie może zająć wszystkich procesorów. */
    public synchronized void verify(String password, String address) {

        Instant now = clock.instant();
        forgetOlderThan(now.minus(BLOCK));
        Failures failures = failuresByAddress.getOrDefault(address, new Failures(0, now));
        if (failures.count() == MAX_FAILURES) {

            throw blocked();
        }
        boolean correct = passwordEncoder.matches(password, properties.passwordHash());
        if (!correct) {

            log.warn("Złe hasło do widoku webowego");
            failuresByAddress.put(address, new Failures(failures.count() + 1, now));
            throw wrongPassword();
        }
        failuresByAddress.remove(address);
    }

    private void forgetOlderThan(Instant limit) {

        Collection<Failures> remembered = failuresByAddress.values();
        remembered.removeIf(failures -> failures.lastAt().isBefore(limit));
    }

    private static AppException wrongPassword() {

        return new AppException(HttpStatus.UNAUTHORIZED, ErrorCodes.WRONG_PASSWORD,
            ExceptionMessageConstants.WRONG_PASSWORD);
    }

    private static AppException blocked() {

        String message = ExceptionMessageConstants.LOGIN_BLOCKED.formatted(BLOCK.toMinutes());
        return new AppException(HttpStatus.TOO_MANY_REQUESTS, ErrorCodes.LOGIN_BLOCKED, message);
    }

    private record Failures(int count, Instant lastAt) {
    }
}
