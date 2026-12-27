package com.pgoogol.reels.download.ytdlp;

import java.nio.file.Path;
import java.time.Duration;

final class YtDlpPropertiesFixtures {

    private YtDlpPropertiesFixtures() {

    }

    static YtDlpProperties inDirectory(Path directory) {

        return properties(directory, "", "");
    }

    static YtDlpProperties withProxyAndCookies(String proxy, String cookiesFile) {

        return properties(Path.of("filmy"), proxy, cookiesFile);
    }

    private static YtDlpProperties properties(Path directory, String proxy, String cookiesFile) {

        return new YtDlpProperties("yt-dlp", "ffprobe", directory, Duration.ofSeconds(180),
            "300M", proxy, cookiesFile);
    }
}
