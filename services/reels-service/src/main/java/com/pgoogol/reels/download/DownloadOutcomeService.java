package com.pgoogol.reels.download;

import com.pgoogol.reels.domain.download.DownloadFailurePolicy;
import com.pgoogol.reels.domain.download.DownloadHistory;
import com.pgoogol.reels.domain.download.DownloadResult;
import com.pgoogol.reels.domain.download.DownloadResult.Blocked;
import com.pgoogol.reels.domain.download.DownloadResult.Downloaded;
import com.pgoogol.reels.domain.download.DownloadResult.EmptyResponse;
import com.pgoogol.reels.domain.download.DownloadResult.Failure;
import com.pgoogol.reels.domain.download.DownloadResult.Misconfigured;
import com.pgoogol.reels.domain.download.DownloadResult.NoVideo;
import com.pgoogol.reels.domain.download.DownloadResult.Transient;
import com.pgoogol.reels.domain.download.DownloadResult.Unavailable;
import com.pgoogol.reels.domain.download.FailureReaction;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.GiveUp;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.RetryAfter;
import com.pgoogol.reels.domain.download.FailureReaction.ReelFate.ReturnToQueue;
import com.pgoogol.reels.domain.download.FailureReaction.WorkerBreak;
import com.pgoogol.reels.domain.ingest.Shortcode;
import com.pgoogol.reels.domain.model.ReelStatus;
import com.pgoogol.reels.domain.model.WorkerStep;
import com.pgoogol.reels.reel.Reel;
import com.pgoogol.reels.reel.ReelRepository;
import com.pgoogol.reels.reel.WorkerPause;
import com.pgoogol.reels.reel.WorkerPauseRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Zapisuje wynik pobrania: stan rolki i ewentualną przerwę workera w jednej transakcji. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DownloadOutcomeService {

    private final ReelRepository reelRepository;
    private final WorkerPauseRepository workerPauseRepository;
    private final DownloadFailurePolicy failurePolicy;
    private final SilentReels silentReels;
    private final Clock clock;

    @Transactional
    public void save(Shortcode shortcode, DownloadResult result) {

        Reel reel = reelRepository.lockByShortcode(shortcode.value()).orElseThrow();
        boolean stillOurs = Objects.equals(reel.getStatus(), ReelStatus.DOWNLOADING);
        if (!stillOurs) {

            log.warn("Rolka {} wróciła do kolejki przed końcem pobierania", shortcode.value());
            return;
        }
        Instant now = clock.instant();
        switch (result) {

            case Downloaded video -> {

                reel.completeDownload(video, now);
                instagramAnswered();
                log.info("Pobrano rolkę {}", shortcode.value());
            }
            case Failure failure -> react(reel, failure, now);
        }
    }

    private void react(Reel reel, Failure failure, Instant now) {

        noteAnswer(reel, failure);
        DownloadHistory history = history(reel);
        FailureReaction reaction = failurePolicy.react(failure, history);
        log.warn("Rolka {}: {} ({})", reel.getShortcode(), failure.reason(), reaction);
        applyFate(reel, reaction.fate(), failure.reason(), now);
        reaction.workerBreak()
            .ifPresent(workerBreak -> pause(workerBreak, failure.reason(), now));
    }

    /** Pozostałe błędy nic nie mówią o tym, czy Instagram odpowiada. */
    private void noteAnswer(Reel reel, Failure failure) {

        switch (failure) {

            case NoVideo ignored -> instagramAnswered();
            case Unavailable ignored -> instagramAnswered();
            case EmptyResponse ignored -> silentReels.add(reel.getShortcode());
            case Blocked ignored -> { }
            case Misconfigured ignored -> { }
            case Transient ignored -> { }
        }
    }

    private DownloadHistory history(Reel reel) {

        int failedAttempts = reel.getAttempts() + 1;
        int previousBlocks = workerPauseRepository.findById(WorkerStep.DOWNLOAD)
            .map(WorkerPause::getBlocksInRow)
            .orElse(0);
        return new DownloadHistory(failedAttempts, silentReels.count(), previousBlocks);
    }

    private static void applyFate(Reel reel, ReelFate fate, String reason, Instant now) {

        switch (fate) {

            case GiveUp ignored -> reel.fail(reason, now);
            case ReturnToQueue ignored -> reel.returnToQueue(WorkerStep.DOWNLOAD, reason, now);
            case RetryAfter(Duration delay) -> {

                Instant attemptAt = now.plus(delay);
                reel.retryLater(WorkerStep.DOWNLOAD, reason, attemptAt, now);
            }
        }
    }

    private void pause(WorkerBreak workerBreak, String reason, Instant now) {

        Instant until = now.plus(workerBreak.duration());
        WorkerPause pause = new WorkerPause(WorkerStep.DOWNLOAD, until, reason,
            workerBreak.blocksInRow());
        workerPauseRepository.save(pause);
        log.warn("Pobieranie wstrzymane do {}: {}", until, reason);
    }

    /** Każda konkretna odpowiedź oznacza, że blokady już nie ma. */
    private void instagramAnswered() {

        silentReels.clear();
        workerPauseRepository.deleteById(WorkerStep.DOWNLOAD);
    }
}
