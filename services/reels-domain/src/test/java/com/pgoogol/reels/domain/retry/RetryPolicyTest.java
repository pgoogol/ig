package com.pgoogol.reels.domain.retry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RetryPolicyTest {

    private final RetryPolicy policy =
        RetryPolicy.of(Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2));

    @ParameterizedTest
    @DisplayName("kolejne porażki wydłużają odstęp")
    @CsvSource({"1, PT5M", "2, PT30M", "3, PT2H"})
    void delayAfter_whenRetriesRemain_returnsNextDelay(int failedAttempts, Duration expected) {

        // when / then
        assertThat(policy.delayAfter(failedAttempts)).contains(expected);
    }

    @Test
    @DisplayName("po wykorzystaniu wszystkich odstępów trzeba się poddać")
    void delayAfter_whenRetriesAreUsedUp_returnsEmpty() {

        // when / then
        assertThat(policy.delayAfter(4)).isEmpty();
    }

    @Test
    @DisplayName("liczba porażek poniżej 1 to błąd wywołania")
    void delayAfter_whenNothingFailedYet_throws() {

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> policy.delayAfter(0));
    }

    @Test
    @DisplayName("zerowy odstęp zapętliłby workera, więc nie przejdzie")
    void constructor_whenDelayIsZero_throws() {

        // when / then
        assertThatIllegalArgumentException().isThrownBy(() -> RetryPolicy.of(Duration.ZERO));
    }
}
