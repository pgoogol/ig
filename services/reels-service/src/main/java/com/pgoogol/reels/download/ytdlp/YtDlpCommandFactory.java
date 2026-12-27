package com.pgoogol.reels.download.ytdlp;

import com.pgoogol.reels.domain.ingest.Shortcode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Te same opcje ma {@code deploy/ytdlp/probe.sh}, żeby próba mówiła o aplikacji. */
@Component
@RequiredArgsConstructor
public class YtDlpCommandFactory {

    static final String VIDEO_FILE = "video.mp4";

    /**
     * Najpierw gotowy plik z dźwiękiem, bo Instagram daje w nim H.264, które
     * odtworzy każdy telefon. Osobne ścieżki mają VP9 i wymagają sklejania.
     */
    private static final String FORMAT = "b/bv*+ba";

    private final YtDlpProperties properties;

    public List<String> download(Shortcode shortcode, Path workDirectory) {

        Path output = workDirectory.resolve("video.%(ext)s");
        List<String> command = new ArrayList<>(List.of(
            properties.executable(),
            "--ignore-config",
            "--no-playlist",
            "--playlist-items", "1",
            "--no-progress",
            "--socket-timeout", "30",
            "--retries", "2",
            "--max-filesize", properties.maxFileSize(),
            "--format", FORMAT,
            "--format-sort", "res:720",
            "--merge-output-format", "mp4",
            "--output", output.toString(),
            "--print", "after_move:%(.{channel,description})j"));
        addOption(command, "--proxy", properties.proxy());
        addOption(command, "--cookies", properties.cookiesFile());
        command.addAll(List.of("--", shortcode.url()));
        return List.copyOf(command);
    }

    public List<String> version() {

        return List.of(properties.executable(), "--version");
    }

    public List<String> probeDuration(Path video) {

        return List.of(properties.probeExecutable(), "-v", "error",
            "-show_entries", "format=duration", "-of", "csv=p=0", video.toString());
    }

    private static void addOption(List<String> command, String name, String value) {

        if (value.isBlank()) {

            return;
        }
        command.add(name);
        command.add(value);
    }
}
