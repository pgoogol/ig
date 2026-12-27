package com.pgoogol.reels.download.ytdlp;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/** Pola nazywają się tak, jak w yt-dlp. */
record YtDlpMetadata(@Nullable String channel, @Nullable String description) {

    Optional<String> author() {

        return Optional.ofNullable(channel).filter(StringUtils::hasText);
    }

    Optional<String> caption() {

        return Optional.ofNullable(description).filter(StringUtils::hasText);
    }
}
