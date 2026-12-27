package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.download.ytdlp.YtDlpVersion;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

/** Przerwa po blokadzie jest zwykłym stanem. Awarią jest dopiero brak yt-dlp. */
@Component
@RequiredArgsConstructor
public class DownloadHealthIndicator extends AbstractHealthIndicator {

    private final YtDlpVersion ytDlpVersion;
    private final WorkerPauseRepository workerPauseRepository;
    private final Clock clock;

    @Override
    protected void doHealthCheck(Health.Builder builder) {

        Optional<String> version = ytDlpVersion.read();
        if (version.isEmpty()) {

            builder.down().withDetail("ytDlp", "nie działa");
            return;
        }
        builder.up().withDetail("ytDlp", version.get());
        Instant now = clock.instant();
        workerPauseRepository.findById(WorkerStep.DOWNLOAD)
            .filter(pause -> pause.isActiveAt(now))
            .ifPresent(pause -> describe(builder, pause));
    }

    private static void describe(Health.Builder builder, WorkerPause pause) {

        builder.withDetail("pausedUntil", pause.getPausedUntil())
            .withDetail("pauseReason", pause.getReason());
    }
}
