package com.pgoogol.reels.domain.download;

import java.time.Duration;
import java.util.Optional;

/**
 * Osobny typ ma tylko to, po czym dzieje się coś innego. {@code reason} trafia do
 * użytkownika, więc jest zdaniem po polsku.
 */
public sealed interface DownloadOutcome {

    /**
     * @param fileName nazwa pliku w katalogu z filmami, bez ścieżki
     */
    record Downloaded(String fileName, Optional<String> author, Optional<String> caption,
                      Duration duration) implements DownloadOutcome {
    }

    /** Ponowienie nic nie da, np. w poście nie ma filmu. */
    record Unavailable(String reason) implements DownloadOutcome {
    }

    /**
     * Później może się udać. Tak wraca też odmowa Instagrama, bo usunięta rolka i
     * zablokowany adres dają tę samą odpowiedź.
     */
    record Transient(String reason) implements DownloadOutcome {
    }

    /** Zawiniło otoczenie, a nie rolka: sieć, proxy, dysk albo ustawienia. */
    record Outage(String reason) implements DownloadOutcome {
    }
}
