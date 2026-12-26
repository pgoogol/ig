package com.pgoogol.reels.domain.retry;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Odstępy kolejnych ponowień. Tyle ponowień, ile odstępów: polityka
 * {@code 5 min, 30 min, 2 h} daje pierwszą próbę i trzy następne.
 */
public record RetryPolicy(List<Duration> delays) {

    public RetryPolicy {

        Objects.requireNonNull(delays, "delays");
        delays = List.copyOf(delays);
        boolean allPositive = delays.stream().allMatch(Duration::isPositive);
        if (!allPositive) {

            throw new IllegalArgumentException("Odstęp ponowienia musi być dodatni: " + delays);
        }
    }

    public static RetryPolicy of(Duration... delays) {

        return new RetryPolicy(List.of(delays));
    }

    /**
     * @param failedAttempts ile prób już się nie udało, licząc bieżącą
     * @return odstęp do kolejnej próby albo pusto, gdy trzeba się poddać
     */
    public Optional<Duration> delayAfter(int failedAttempts) {

        if (failedAttempts < 1) {

            throw new IllegalArgumentException("Liczba nieudanych prób zaczyna się od 1");
        }
        boolean exhausted = failedAttempts > delays.size();
        if (exhausted) {

            return Optional.empty();
        }
        return Optional.of(delays.get(failedAttempts - 1));
    }
}
