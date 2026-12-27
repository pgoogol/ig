package com.pgoogol.reels.download.ytdlp;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.port.VideoDownloader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class YtDlpVideoDownloader implements VideoDownloader {

    private final YtDlpCommandFactory commandFactory;
    private final ProcessRunner processRunner;
    private final YtDlpErrorClassifier errorClassifier;
    private final VideoStorage videoStorage;
    private final VideoProbe videoProbe;
    private final JsonMapper jsonMapper;
    private final YtDlpProperties properties;

    @Override
    public DownloadResult download(Shortcode shortcode) {

        try {

            return runYtDlp(shortcode);
        } catch (IOException ex) {

            log.error("Nie działa yt-dlp albo zapis na dysk", ex);
            return new Misconfigured("Nie działa yt-dlp albo zapis na dysk: " + ex.getMessage());
        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException("Aplikacja się zamyka, pobieranie przerwane", ex);
        } catch (RuntimeException ex) {

            // bez tego rolka, na której coś się wywraca, wracałaby do kolejki bez końca
            log.error("Nieoczekiwany błąd przy pobieraniu {}", shortcode.value(), ex);
            return new Transient("Nieoczekiwany błąd: " + ex.getMessage());
        }
    }

    private DownloadResult runYtDlp(Shortcode shortcode) throws IOException, InterruptedException {

        Path workDirectory = videoStorage.prepareWorkDirectory();
        List<String> command = commandFactory.download(shortcode, workDirectory);
        ProcessOutput output = processRunner.run(command, properties.timeout());
        if (!output.succeeded()) {

            log.warn("yt-dlp nie pobrał {}: {}", shortcode.value(), output.stderr());
            return errorClassifier.classify(output);
        }
        Path video = workDirectory.resolve(YtDlpCommandFactory.VIDEO_FILE);
        return checkAndStore(shortcode, video, output);
    }

    private DownloadResult checkAndStore(Shortcode shortcode, Path video, ProcessOutput output)
        throws IOException, InterruptedException {

        // przy za dużym pliku yt-dlp kończy się kodem 0 i niczego nie zapisuje
        boolean skipped = Files.notExists(video);
        if (skipped) {

            return new Unavailable("Film jest większy niż " + properties.maxFileSize());
        }
        Optional<Duration> duration = videoProbe.durationOf(video);
        if (duration.isEmpty()) {

            return new Transient("Pobrany plik nie jest poprawnym filmem");
        }
        YtDlpMetadata metadata = jsonMapper.readValue(output.stdout(), YtDlpMetadata.class);
        String fileName = videoStorage.store(video, shortcode);
        return new Downloaded(fileName, metadata.author(), metadata.caption(), duration.get());
    }
}
