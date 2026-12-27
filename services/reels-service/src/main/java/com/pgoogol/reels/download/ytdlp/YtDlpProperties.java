package com.pgoogol.reels.download.ytdlp;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param directory   biblioteka filmów
 * @param timeout     limit na jedno uruchomienie yt-dlp; musi być krótszy niż
 *                    {@code reels.queue.stuck-after}
 * @param proxy       pusty oznacza połączenie wprost
 * @param cookiesFile pusty oznacza pobieranie bez logowania
 */
@ConfigurationProperties(prefix = "reels.ytdlp")
public record YtDlpProperties(
    @DefaultValue("yt-dlp") String executable,
    @DefaultValue("ffprobe") String probeExecutable,
    @DefaultValue("/data/reels") Path directory,
    @DefaultValue("180s") Duration timeout,
    @DefaultValue("300M") String maxFileSize,
    @DefaultValue("") String proxy,
    @DefaultValue("") String cookiesFile) {
}
