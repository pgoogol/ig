package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.domain.retry.RetryPolicy;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelQueue;
import com.pgoogol.reels.reel.ReelRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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

    private static final int REELS_MEANING_BLOCK = 3;

    private final ReelRepository reelRepository;
    private final ReelQueue reelQueue;
    private final Clock clock;

    @Transactional
    public void save(Shortcode shortcode, DownloadResult result) {

        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        Instant now = clock.instant();
        switch (result) {

            case Downloaded video -> {

                reel.completeDownload(video, now);
                reelQueue.endOutage(WorkerStep.DOWNLOAD);
            }
            case Unavailable(String reason) -> reel.fail(reason, now);
            case Transient(String reason) -> retryLater(reel, reason);
            case Misconfigured(String reason) -> {

                reel.returnToQueue(WorkerStep.DOWNLOAD, reason, now);
                reelQueue.pause(WorkerStep.DOWNLOAD, reason);
            }
        }
        log.info("Rolka {}: stan {}, nieudane próby: {}", shortcode.value(), reel.getStatus(),
            reel.getAttempts());
    }

    private void retryLater(Reel reel, String reason) {

        reelQueue.retryLater(reel, WorkerStep.DOWNLOAD, RETRIES, reason);
        if (looksBlocked()) {

            reelQueue.pause(WorkerStep.DOWNLOAD, reason);
        }
    }

    /** Jedna rolka mogła zniknąć z Instagrama. Kilka różnych z rzędu to już blokada. */
    private boolean looksBlocked() {

        List<Reel> latest = reelRepository.findLatestDownloads(REELS_MEANING_BLOCK);
        long stillNew = latest.stream()
            .map(Reel::getStatus)
            .filter(ReelStatus.NEW::equals)
            .count();
        return stillNew == REELS_MEANING_BLOCK;
    }
}
