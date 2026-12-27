package com.pgoogol.reels.download.ytdlp;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Wersja nie zmienia się w działającym kontenerze, a start Pythona trwa, więc
 * udany odczyt zostaje w pamięci.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class YtDlpVersion {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    private final ProcessRunner processRunner;
    private final YtDlpCommandFactory commandFactory;
    private final AtomicReference<String> known = new AtomicReference<>();

    /** @return pusto, gdy yt-dlp nie da się uruchomić */
    public Optional<String> read() {

        return Optional.ofNullable(known.get())
            .or(this::askAndRemember);
    }

    private Optional<String> askAndRemember() {

        Optional<String> version = ask();
        version.ifPresent(known::set);
        return version;
    }

    private Optional<String> ask() {

        List<String> command = commandFactory.version();
        try {

            ProcessOutput output = processRunner.run(command, TIMEOUT);
            return Optional.of(output)
                .filter(ProcessOutput::succeeded)
                .map(ProcessOutput::stdout)
                .map(String::strip);
        } catch (IOException ex) {

            log.warn("Nie da się uruchomić yt-dlp: {}", ex.getMessage());
            return Optional.empty();
        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }
}
