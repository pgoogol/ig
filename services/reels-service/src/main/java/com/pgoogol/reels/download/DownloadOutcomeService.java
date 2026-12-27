package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.retry.RetryPolicy;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Zapisuje wynik pobrania i decyduje, czy próbować dalej. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DownloadOutcomeService {

    private static final RetryPolicy RETRIES =
        RetryPolicy.of(Duration.ofMinutes(5), Duration.ofHours(1), Duration.ofDays(1));

    private static final Duration PAUSE = Duration.ofMinutes(30);

    private static final int REELS_MEANING_BLOCK = 3;

    private final ReelRepository reelRepository;
    private final WorkerPauseRepository workerPauseRepository;
    private final Clock clock;

    @Transactional
    public void save(Shortcode shortcode, DownloadResult result) {

        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        Instant now = clock.instant();
        switch (result) {

            case Downloaded video -> reel.completeDownload(video, now);
            case Unavailable(String reason) -> reel.fail(reason, now);
            case Transient(String reason) -> retryLater(reel, reason, now);
            case Misconfigured(String reason) -> {

                reel.returnToQueue(WorkerStep.DOWNLOAD, reason, now);
                pauseWorker(reason, now);
            }
        }
        log.info("Rolka {}: stan {}, nieudane próby: {}", shortcode.value(), reel.getStatus(),
            reel.getAttempts());
    }

    private void retryLater(Reel reel, String reason, Instant now) {

        int failedAttempts = reel.getAttempts() + 1;
        Optional<Duration> delay = RETRIES.delayAfter(failedAttempts);
        if (delay.isEmpty()) {

            reel.fail(reason, now);
            return;
        }
        Instant attemptAt = now.plus(delay.get());
        reel.retryLater(WorkerStep.DOWNLOAD, reason, attemptAt, now);
        if (looksBlocked()) {

            pauseWorker(reason, now);
        }
    }

    /** Jedna rolka mogła zniknąć z Instagrama. Kilka różnych z rzędu to już blokada. */
    private boolean looksBlocked() {

        List<Reel> latest = reelRepository.findLatestDownloads(REELS_MEANING_BLOCK);
        boolean allWaitForRetry = latest.stream()
            .map(Reel::getNextAttemptAt)
            .allMatch(Objects::nonNull);
        return allWaitForRetry && latest.size() == REELS_MEANING_BLOCK;
    }

    private void pauseWorker(String reason, Instant now) {

        Instant until = now.plus(PAUSE);
        workerPauseRepository.save(new WorkerPause(WorkerStep.DOWNLOAD, until, reason));
        log.warn("Pobieranie wstrzymane do {}: {}", until, reason);
    }
}
