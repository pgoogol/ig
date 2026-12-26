package com.pgoogol.reels.domain.download;

import java.time.Duration;
import java.util.Optional;

public sealed interface DownloadResult {

    /**
     * @param fileName nazwa pliku w katalogu z filmami, bez ścieżki
     */
    record Downloaded(String fileName, Optional<String> author, Optional<String> caption,
                      Duration duration) implements DownloadResult {
    }

    /** {@code reason} trafia do użytkownika, więc jest zdaniem po polsku. */
    sealed interface Failure extends DownloadResult {

        String reason();
    }

    record NoVideo(String reason) implements Failure {
    }

    record Unavailable(String reason) implements Failure {
    }

    /**
     * Instagram nie odesłał danych. Tak samo wygląda usunięta rolka i zablokowany
     * adres, więc po jednej rolce nie da się tego rozstrzygnąć.
     */
    record EmptyResponse(String reason) implements Failure {
    }

    record Blocked(String reason) implements Failure {
    }

    /** Zawiniło otoczenie, a nie rolka: sieć, proxy, dysk albo ustawienia. */
    record Misconfigured(String reason) implements Failure {
    }

    record Transient(String reason) implements Failure {
    }
}
