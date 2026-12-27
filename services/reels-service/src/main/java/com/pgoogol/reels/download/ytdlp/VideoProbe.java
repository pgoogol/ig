package com.pgoogol.reels.download.ytdlp;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Czyta plik ffprobe'em. Brak długości oznacza, że to nie jest poprawny film. */
@Component
@RequiredArgsConstructor
public class VideoProbe {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final Pattern SECONDS = Pattern.compile("\\d+(?:\\.\\d+)?");

    private final ProcessRunner processRunner;
    private final YtDlpCommandFactory commandFactory;

    public Optional<Duration> durationOf(Path video) throws IOException, InterruptedException {

        List<String> command = commandFactory.probeDuration(video);
        ProcessOutput output = processRunner.run(command, TIMEOUT);
        return Optional.of(output)
            .filter(ProcessOutput::succeeded)
            .map(ProcessOutput::stdout)
            .map(String::strip)
            .filter(seconds -> SECONDS.matcher(seconds).matches())
            .map(VideoProbe::toDuration);
    }

    private static Duration toDuration(String seconds) {

        double value = Double.parseDouble(seconds);
        long millis = Math.round(value * 1000);
        return Duration.ofMillis(millis);
    }
}
