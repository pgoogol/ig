package com.pgoogol.reels.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.pgoogol.reels.shared.exception.AppException;
import com.pgoogol.reels.shared.exception.ErrorCodes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class LoginServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final String PASSWORD = "dobre hasło";
    private static final String HOME = "192.168.0.10";
    private static final String STRANGER = "203.0.113.7";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final Clock clock = mock(Clock.class);

    private LoginService loginService;

    @BeforeEach
    void createService() {

        when(clock.instant()).thenReturn(NOW);
        WebLoginProperties properties = new WebLoginProperties(encoder.encode(PASSWORD));
        loginService = new LoginService(encoder, properties, clock);
    }

    @Test
    @DisplayName("dobre hasło przechodzi, złe daje 401")
    void verify_whenPasswordIsWrong_throwsUnauthorized() {

        // when / then
        assertThatCode(() -> loginService.verify(PASSWORD, HOME)).doesNotThrowAnyException();
        assertThat(failure("złe", HOME).getErrorCode()).isEqualTo(ErrorCodes.WRONG_PASSWORD);
    }

    @Test
    @DisplayName("po pięciu błędach nie wpuszcza nawet z dobrym hasłem")
    void verify_whenFailedFiveTimes_blocksAddress() {

        // given
        failTimes(5, STRANGER);

        // when
        AppException blocked = failure(PASSWORD, STRANGER);

        // then
        assertThat(blocked.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(blocked).hasMessage("Za dużo błędnych haseł. Spróbuj za 15 minut");
    }

    @Test
    @DisplayName("zgadujący blokuje siebie, a nie właściciela")
    void verify_whenOtherAddressIsBlocked_stillWorks() {

        // given
        failTimes(5, STRANGER);

        // when / then
        assertThatCode(() -> loginService.verify(PASSWORD, HOME)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("po kwadransie blokada mija")
    void verify_whenBlockIsOver_worksAgain() {

        // given
        failTimes(5, HOME);
        Duration quarter = Duration.ofMinutes(15);
        when(clock.instant()).thenReturn(NOW.plus(quarter).plusSeconds(1));

        // when / then
        assertThatCode(() -> loginService.verify(PASSWORD, HOME)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("udane logowanie zeruje licznik")
    void verify_whenSuccessSplitsFailures_countsFromZero() {

        // given
        failTimes(4, HOME);
        loginService.verify(PASSWORD, HOME);
        failTimes(4, HOME);

        // when / then
        assertThatCode(() -> loginService.verify(PASSWORD, HOME)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("bez skrótu w ustawieniach nie przejdzie żadne hasło, także puste")
    void verify_whenLoginIsDisabled_rejectsEverything() {

        // given
        LoginService disabled = new LoginService(encoder, new WebLoginProperties(""), clock);

        // when
        AppException rejected =
            catchThrowableOfType(AppException.class, () -> disabled.verify("", HOME));

        // then
        assertThat(rejected.getErrorCode()).isEqualTo(ErrorCodes.WRONG_PASSWORD);
    }

    private void failTimes(int count, String address) {

        IntStream.range(0, count).forEach(attempt -> failure("złe", address));
    }

    private AppException failure(String password, String address) {

        return catchThrowableOfType(AppException.class,
            () -> loginService.verify(password, address));
    }
}
